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
import kotlinx.coroutines.flow.Flow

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
)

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

    @Query("DELETE FROM sessions")
    suspend fun clearSessions()

    @Query("DELETE FROM messages")
    suspend fun clearMessages()

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int
}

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

@Database(entities = [SessionEntity::class, MessageEntity::class], version = 4, exportSchema = true)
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
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4).build().also { instance = it }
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

    /** Live view of all sessions with their messages, grouped by tool. */
    fun sessionsByTool(): Flow<Map<Tool, List<Session>>> =
        kotlinx.coroutines.flow.combine(dao.sessions(), dao.messages()) { sessionRows, messageRows ->
            combineSessions(sessionRows, messageRows)
        }

    suspend fun saveSessions(sessions: List<Session>) {
        dao.upsertSessions(sessions.map { it.toEntity() })
        dao.upsertMessages(sessions.flatMap { s ->
            s.messages.mapIndexed { i, m ->
                MessageEntity(s.id, i, if (m.role == MessageRole.USER) "user" else "ai", m.text, m.image?.name, m.image?.uri, m.status.ordinal)
            }
        })
    }

    suspend fun deleteSession(id: String) {
        dao.deleteSession(id)
        dao.deleteMessages(id)
    }

    /** True when a v1→v2-style reseed is needed (task 5.8): empty db. */
    suspend fun isEmpty(): Boolean = dao.count() == 0

    suspend fun clearAll() {
        dao.clearSessions()
        dao.clearMessages()
    }
}
