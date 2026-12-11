package com.penguiniq.ai

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.penguiniq.ai.ui.state.AppDatabase
import com.penguiniq.ai.ui.state.MIGRATION_4_5
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Batch 1 / P0-fix (#1) — runtime verification of the v4→v5 Room migration.
 *
 * The migration adds a nullable `error TEXT` column to `messages` so a
 * generation failure survives process death. Compile-time this is checked
 * by Room's KSP verifier; this test additionally exercises the migration
 * end-to-end:
 *
 *   1. create v4 DB + insert a session + a message row (v4 columns only)
 *   2. run MIGRATION_4_5 + validate the resulting schema matches 5.json
 *   3. assert the pre-existing row is preserved and `error` is null for it
 *   4. write a value into `error` and read it back — proves the column is
 *      writable, not merely present
 *
 * Runs with: ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class Migration4To5Test {

    private val dbName = "migration-4-5-test.db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrates_v4_to_v5_addsErrorColumn_and_preservesRows() {
        // 1. Seed a v4 database with representative rows (v4 columns only).
        helper.createDatabase(dbName, 4).use { db ->
            db.execSQL(
                "INSERT INTO sessions " +
                    "(id, tool, title, ts, subject, chapter, exercise, buddyState, exerciseStatus) " +
                    "VALUES ('s1', 'answer', 'Existing session', 1000, 'Physics', NULL, '', NULL, 0)",
            )
            db.execSQL(
                "INSERT INTO messages " +
                    "(sessionId, idx, role, text, imageName, imageUri, status) " +
                    "VALUES ('s1', 0, 'user', 'hello there', NULL, NULL, 0)",
            )
        }

        // 2. Run the migration and validate against 5.json.
        helper.runMigrationsAndValidate(dbName, 5, true, MIGRATION_4_5).use { db ->
            // 3a. Existing session row is intact.
            db.query("SELECT id, title FROM sessions WHERE id = 's1'").use { c ->
                c.moveToFirst()
                assertEquals("s1", c.getString(0))
                assertEquals("Existing session", c.getString(1))
            }
            // 3b. Existing message row is intact and its error column is null.
            db.query("SELECT sessionId, text, error FROM messages WHERE sessionId = 's1'").use { c ->
                c.moveToFirst()
                assertEquals("s1", c.getString(0))
                assertEquals("hello there", c.getString(1))
                assertNull(c.getString(2))
            }
            // 4. The new column is writable — proves it's a real TEXT column.
            db.execSQL("UPDATE messages SET error = 'network error' WHERE sessionId = 's1' AND idx = 0")
            db.query("SELECT error FROM messages WHERE sessionId = 's1' AND idx = 0").use { c ->
                c.moveToFirst()
                assertEquals("network error", c.getString(0))
            }
        }
    }
}