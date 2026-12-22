package com.penguiniq.ai.ui.state

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageRole
import com.penguiniq.ai.data.MessageStatus
import com.penguiniq.ai.data.Session
import com.penguiniq.ai.data.Tool
import com.penguiniq.ai.net.Citation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.room.withTransaction
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/*
 * SessionRepository — Room persistence for sessions/messages (roadmap 5.6).
 * Images are stored as FILE PATHS (AttachImage.uri), never dataUrl blobs (§8).
 * Message rows are flattened with a sessionId foreign key + order index.
 */

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey val id: String,
    val tool: String,          // Tool.id
    val title: String,
    val ts: Long,
    val subject: String,
    val chapter: String?,      // null = All chapters
    val exercise: String,
    /** Phase 10: Buddy topic snapshot JSON (nullable; history rebuilds from messages). */
    val buddyState: String? = null,
    /** Phase 11R: MessageStatus ordinal for the exercise content (default COMPLETE). */
    val exerciseStatus: Int = 0,
    /** Waterfall model that produced this exercise set (nullable, v7). */
    val exerciseModelId: String? = null,
)

@Entity(tableName = "messages", primaryKeys = ["sessionId", "idx"])
data class MessageEntity(
    val sessionId: String,
    val idx: Int,              // order within the session
    val role: String,          // "user" | "ai"
    val text: String,
    val imageName: String?,    // AttachImage.name — nullable
    val imageUri: String?,     // AttachImage.uri — FILE PATH, not a blob
    /**
     * Phase 11R: MessageStatus ordinal (0=COMPLETE default, 1=INTERRUPTED,
     * 2=ERROR). STREAMING is never persisted — abrupt ends write
     * INTERRUPTED. Legacy rows (pre-v3) read as COMPLETE via the default.
     */
    val status: Int = 0,
    /**
     * Batch 1 / P0-fix (#1): persisted generation error text. Previously
     * `Message.error` was transient (in-memory), so the error and its
     * Retry affordance vanished after process death. Nullable; null means
     * no error.
     */
    val error: String? = null,
    /**
     * Batch 4B (#17): JSON-serialized `List<Citation>` so clickable citations
     * survive process death. Null for user messages, error messages, or AI
     * replies that carried no retrieval. See `decodeCitations` for the
     * corrupt-JSON guard.
     */
    val citationsJson: String? = null,
    /** Waterfall model that produced this AI reply (nullable, v7). */
    val modelId: String? = null,
)

/** Batch 4B (#17): round-trip JSON for the citations column. Lenient on read. */
private val citationJson = Json {
    ignoreUnknownKeys = true
    isLenient = false
    explicitNulls = true
    encodeDefaults = true
}

/** Encodes citations to JSON, or null when the list is null/empty. Never throws. */
internal fun encodeCitations(citations: List<Citation>?): String? {
    if (citations.isNullOrEmpty()) return null
    return try {
        citationJson.encodeToString(ListSerializer(Citation.serializer()), citations)
    } catch (e: Exception) {
        null
    }
}

/** Decodes citations from JSON. Corrupt JSON yields null (defensive). */
internal fun decodeCitations(raw: String?): List<Citation>? {
    if (raw.isNullOrBlank()) return null
    return try {
        citationJson.decodeFromString(ListSerializer(Citation.serializer()), raw)
            .takeIf { it.isNotEmpty() }
    } catch (e: Exception) {
        null
    }
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY ts DESC")
    fun sessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM messages ORDER BY sessionId, idx")
    fun messages(): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSessions(sessions: List<SessionEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<MessageEntity>)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteSession(id: String)

    @Query("DELETE FROM messages WHERE sessionId = :id")
    suspend fun deleteMessages(id: String)

    // Phase 25: delete rows at and beyond an index. Used by saveSessions to
    // prune trailing messages that were dropped from state (newChat's
    // pending-row drop, Undo re-materialisation, etc).
    @Query("DELETE FROM messages WHERE sessionId = :id AND idx >= :fromIdx")
    suspend fun deleteMessagesFromIndex(id: String, fromIdx: Int)

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM messages")
    suspend fun clearMessages()

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int
}

/*
 * Room schema-history note
 * ------------------------
 * The `schemas/` directory ships only the schemas that were committed while
 * migrations landed:
 *   - 2.json — buddyState column (MIGRATION_1_2)
 *   - 4.json — exerciseStatus + message.status columns (MIGRATION_2_3, 3_4)
 *
 * 1.json and 3.json were not captured in repo history (pre-commit
 * convention). They are deliberately NOT reconstructed here: fabricating a
 * schema JSON would corrupt Room's migration verification on upgrade, which
 * is worse than the gap itself. Room regenerates schemas from current
 * entities on every KSP run, so future migrations will export 5.json,
 * 6.json, … normally. If a full history is ever needed, the missing versions
 * must be produced from the historical entity definitions at their
 * respective commits — never guessed.
 */

/**
 * Phase 10 migration (NON-destructive): adds the nullable Buddy snapshot
 * column. Existing rows read back with buddyState = null (fresh topic
 * memory; history still rebuilds from messages). Never use
 * fallbackToDestructiveMigration — it would wipe history.
 */
val MIGRATION_1_2: Migration = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN buddyState TEXT")
    }
}

/**
 * Phase 11R migration (NON-destructive): adds the persisted completion-status
 * column. Existing rows read back with status = 0 (COMPLETE). Never use
 * fallbackToDestructiveMigration — it would wipe history.
 */
val MIGRATION_2_3: Migration = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN status INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Phase 11R migration (NON-destructive): adds the persisted exercise-status
 * column. Existing rows read back with exerciseStatus = 0 (COMPLETE).
 */
val MIGRATION_3_4: Migration = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE sessions ADD COLUMN exerciseStatus INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Batch 1 / P0-fix migration (NON-destructive): persists the AI message
 * error text so generation failure survives process death and the
 * Retry affordance is available after a restart. Existing rows read
 * back with error = NULL (no error).
 */
val MIGRATION_4_5: Migration = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN error TEXT")
    }
}

/**
 * Batch 4B (#17) migration (NON-destructive): adds `messages.citationsJson`
 * so the structured citation payload (id, title, unit type, source path,
 * pages, full source text) survives process death. Existing rows read back
 * with citationsJson = NULL (no clickable citations available, [S1] stays
 * as plain text in the stored body — no regression for old messages).
 */
val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN citationsJson TEXT")
    }
}

/**
 * Waterfall migration (NON-destructive): persists which generation model
 * answered each AI reply (`messages.modelId`) and each exercise set
 * (`sessions.exerciseModelId`). Existing rows read back with null model
 * (no label shown) - history stays exactly as it was.
 */
val MIGRATION_6_7: Migration = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN modelId TEXT")
        db.execSQL("ALTER TABLE sessions ADD COLUMN exerciseModelId TEXT")
    }
}

@Database(entities = [SessionEntity::class, MessageEntity::class], version = 7, exportSchema = true)
abstract class AppDatabase : RoomDatabase() {
    abstract fun sessionDao(): SessionDao

    companion object {
        @Volatile private var instance: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "penguiniq.db",
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7).build().also { instance = it }
            }
    }
}

/** Maps one session row + its messages (pure; JVM-testable). Guards corrupt rows. */
internal fun mapSession(row: SessionEntity, msgs: List<MessageEntity>): Session? {
    val tool = Tool.fromId(row.tool) ?: return null // unknown tool: skip row
    val ordered = msgs.sortedBy { it.idx }.map { m ->
        Message(
            role = if (m.role == "user") MessageRole.USER else MessageRole.AI,
            text = m.text,
            image = if (m.imageUri != null) AttachImage(m.imageName ?: "", m.imageUri) else null,
            // Phase 11R: unknown ordinals (future versions) read as COMPLETE.
            status = MessageStatus.entries.getOrNull(m.status) ?: MessageStatus.COMPLETE,
            // Batch 1 / P0-fix (#1): restore the error string so the AI
            // error UI and Retry button survive process death.
            error = m.error,
            // Batch 4B (#17): restore the citation payload so [S1] chips
            // are tappable even after a restart. Corrupt JSON yields null.
            citations = decodeCitations(m.citationsJson),
            modelId = m.modelId,
        )
    }
    return Session(
        id = row.id,
        tool = tool,
        title = row.title.ifBlank { "Chat" },
        ts = if (row.ts > 0) row.ts else System.currentTimeMillis(),
        subject = row.subject,
        chapter = row.chapter,
        messages = ordered,
        exercise = row.exercise,
        buddyStateJson = row.buddyState,
        exerciseStatus = MessageStatus.entries.getOrNull(row.exerciseStatus) ?: MessageStatus.COMPLETE,
        exerciseModelId = row.exerciseModelId,
    )
}

/** Session → row (pure; JVM-testable). */
internal fun Session.toEntity(): SessionEntity = SessionEntity(
    id = id,
    tool = tool.id,
    title = title,
    ts = ts,
    subject = subject,
    chapter = chapter,
    exercise = exercise,
    buddyState = buddyStateJson,
    exerciseStatus = exerciseStatus.ordinal,
    exerciseModelId = exerciseModelId,
)

/** Joins rows into tool-grouped sessions; orphan messages (no session row) drop silently. */
internal fun combineSessions(
    sessionRows: List<SessionEntity>,
    messageRows: List<MessageEntity>,
): Map<Tool, List<Session>> {
    val bySession = messageRows.groupBy { it.sessionId }
    return sessionRows.mapNotNull { s -> mapSession(s, bySession[s.id] ?: emptyList()) }
        .groupBy { it.tool }
}

class SessionRepository(private val db: AppDatabase) {

    private val dao = db.sessionDao()

    /** F-02: one writer for multi-step snapshots and deletes. */
    private val writeMutex = Mutex()

    /** Live view of all sessions with their messages, grouped by tool. */
    fun sessionsByTool(): Flow<Map<Tool, List<Session>>> =
        kotlinx.coroutines.flow.combine(dao.sessions(), dao.messages()) { sessionRows, messageRows ->
            combineSessions(sessionRows, messageRows)
        }

    suspend fun saveSessions(sessions: List<Session>) = writeMutex.withLock {
        // F-02: the prune-delete + upserts must be atomic and serialised.
        // Without this, a slower snapshot could interleave with a newer one
        // and leave deleted rows visible after the newer write.
        db.withTransaction {
        // Batch 1 / P0-fix (#2): drop any trailing "pending + empty" AI
        // bubble before persisting. Those exist only while a stream is
        // in-flight (the TTFT window). Persisting them would show a stuck
        // "waiting" bubble after a kill. newChat() already drops them from
        // state; this also covers the harder case where the app dies
        // before the user taps anything.
        val cleaned = sessions.map { s ->
            val trimmed = s.messages.dropLastWhile { it.pending && it.text.isEmpty() }
            if (trimmed.size == s.messages.size) s else s.copy(messages = trimmed)
        }
        // Phase 25 (resurrection fix): prune trailing messages first. Without
        // this, when newChat drops trailing empty-pending rows (or Undo trims
        // a session), those rows remained in Room because upsert can only add
        // or overwrite — it cannot delete. On reload, combineSessions read
        // them back and the "cleared" content resurrected.
        for (s in cleaned) {
            dao.deleteMessagesFromIndex(s.id, s.messages.size)
        }
        dao.upsertSessions(cleaned.map { it.toEntity() })
        dao.upsertMessages(cleaned.flatMap { s ->
            s.messages.mapIndexed { i, m ->
                MessageEntity(
                    sessionId = s.id,
                    idx = i,
                    role = if (m.role == MessageRole.USER) "user" else "ai",
                    text = m.text,
                    imageName = m.image?.name,
                    imageUri = m.image?.uri,
                    status = m.status.ordinal,
                    error = m.error,
                    // Batch 4B (#17): persist the citation payload as JSON
                    // so [S1] chips survive restart. Null when no citations.
                    citationsJson = encodeCitations(m.citations),
                    modelId = m.modelId,
                )
            }
        })
        }
    }

    suspend fun deleteSession(id: String) = writeMutex.withLock {
        db.withTransaction {
            dao.deleteSession(id)
            dao.deleteMessages(id)
        }
    }

    /** True when a v1→v2-style reseed is needed (task 5.8): empty db. */
    suspend fun isEmpty(): Boolean = dao.count() == 0

    suspend fun clearAll() = writeMutex.withLock {
        db.withTransaction {
            dao.clearSessions()
            dao.clearMessages()
        }
    }
}
