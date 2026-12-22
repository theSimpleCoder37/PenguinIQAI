package com.penguiniq.ai

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.penguiniq.ai.ui.state.AppDatabase
import com.penguiniq.ai.ui.state.MIGRATION_6_7
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * v6->v7 runtime verification: persists which waterfall model answered each
 * AI reply (`messages.modelId`) and each exercise set
 * (`sessions.exerciseModelId`). Existing rows keep null (no tiny label);
 * history must survive intact. Run: connectedDebugAndroidTest (device
 * verification is owner-run; compile-gated here).
 */
@RunWith(AndroidJUnit4::class)
class Migration6To7Test {

    private val dbName = "migration-6-7-test.db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrates_v6_to_v7_addsModelIds_and_preservesRows() {
        helper.createDatabase(dbName, 6).use { db ->
            db.execSQL(
                "INSERT INTO sessions " +
                    "(id, tool, title, ts, subject, chapter, exercise, buddyState, exerciseStatus) " +
                    "VALUES ('s1', 'exercise', 'Exercise - Laws', 1000, 'Physics', 'Laws of Motion', 'Q1...', NULL, 0)",
            )
            db.execSQL(
                "INSERT INTO messages " +
                    "(sessionId, idx, role, text, imageName, imageUri, status, error, citationsJson) " +
                    "VALUES ('s1', 0, 'ai', 'answer text', NULL, NULL, 0, NULL, NULL)",
            )
        }

        helper.runMigrationsAndValidate(dbName, 7, true, MIGRATION_6_7).use { db ->
            db.query("SELECT text, modelId FROM messages WHERE sessionId = 's1'").use { c ->
                c.moveToFirst()
                assertEquals("answer text", c.getString(0))
                assertNull(c.getString(1))
            }
            db.query("SELECT exercise, exerciseModelId FROM sessions WHERE id = 's1'").use { c ->
                c.moveToFirst()
                assertEquals("Q1...", c.getString(0))
                assertNull(c.getString(1))
            }
            db.execSQL("UPDATE messages SET modelId = 'gemini-helium' WHERE sessionId = 's1'")
            db.execSQL("UPDATE sessions SET exerciseModelId = 'gemini-3.5-flash-lite' WHERE id = 's1'")
            db.query("SELECT modelId FROM messages WHERE sessionId = 's1'").use { c ->
                c.moveToFirst()
                assertEquals("gemini-helium", c.getString(0))
            }
            db.query("SELECT exerciseModelId FROM sessions WHERE id = 's1'").use { c ->
                c.moveToFirst()
                assertEquals("gemini-3.5-flash-lite", c.getString(0))
            }
        }
    }
}
