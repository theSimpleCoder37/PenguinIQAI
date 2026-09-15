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
import com.penguiniq.ai.data.AttachImage
import com.penguiniq.ai.data.Message
import com.penguiniq.ai.data.MessageRole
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
)

@Entity(tableName = "messages", primaryKeys = ["sessionId", "idx"])
data class MessageEntity(
    val sessionId: String,
    val idx: Int,              // order within the session
    val role: String,          // "user" | "ai"
    val text: String,
    val imageName: String?,    // AttachImage.name — nullable
    val imageUri: String?,     // AttachImage.uri — FILE PATH, not a blob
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

@Database(entities = [SessionEntity::class, MessageEntity::class], version = 1, exportSchema = false)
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
                ).build().also { instance = it }
            }
    }
}

class SessionRepository(private val db: AppDatabase) {

    private val dao = db.sessionDao()

    /** Live view of all sessions with their messages, grouped by tool. */
    fun sessionsByTool(): Flow<Map<Tool, List<Session>>> =
        kotlinx.coroutines.flow.combine(dao.sessions(), dao.messages()) { sessionRows, messageRows ->
            val bySession = messageRows.groupBy { it.sessionId }
            sessionRows.mapNotNull { s ->
                val tool = Tool.fromId(s.tool) ?: return@mapNotNull null
                val msgs = (bySession[s.id] ?: emptyList()).sortedBy { it.idx }.map { m ->
                    Message(
                        role = if (m.role == "user") MessageRole.USER else MessageRole.AI,
                        text = m.text,
                        image = if (m.imageUri != null) AttachImage(m.imageName ?: "", m.imageUri) else null,
                    )
                }
                Session(
                    id = s.id,
                    tool = tool,
                    title = s.title,
                    ts = s.ts,
                    subject = s.subject,
                    chapter = s.chapter,
                    messages = msgs,
                    exercise = s.exercise,
                )
            }.groupBy { it.tool }
        }

    suspend fun saveSessions(sessions: List<Session>) {
        dao.upsertSessions(sessions.map {
            SessionEntity(it.id, it.tool.id, it.title, it.ts, it.subject, it.chapter, it.exercise)
        })
        dao.upsertMessages(sessions.flatMap { s ->
            s.messages.mapIndexed { i, m ->
                MessageEntity(s.id, i, if (m.role == MessageRole.USER) "user" else "ai", m.text, m.image?.name, m.image?.uri)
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
