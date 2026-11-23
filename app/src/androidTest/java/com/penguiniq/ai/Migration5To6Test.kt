package com.penguiniq.ai

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.penguiniq.ai.net.Citation
import com.penguiniq.ai.ui.state.AppDatabase
import com.penguiniq.ai.ui.state.MIGRATION_5_6
import com.penguiniq.ai.ui.state.decodeCitations
import com.penguiniq.ai.ui.state.encodeCitations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Batch 4B (#17) — runtime verification of the v5→v6 Room migration.
 *
 * Adds `messages.citationsJson` so clickable citations survive process death.
 * Compile-time this is checked by Room's KSP verifier; this test additionally
 * exercises the migration end-to-end:
 *
 *   1. create v5 DB + insert a session + a message (v5 columns only)
 *   2. run MIGRATION_5_6 + validate the resulting schema matches 6.json
 *   3. assert the pre-existing row is preserved with citationsJson = null
 *   4. write a JSON citation list and read it back via decodeCitations —
 *      proves the new column is writable and the encode/decode helpers work
 *
 * Runs with: ./gradlew :app:connectedDebugAndroidTest
 */
@RunWith(AndroidJUnit4::class)
class Migration5To6Test {

    private val dbName = "migration-5-6-test.db"

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
    )

    @Test
    fun migrates_v5_to_v6_addsCitationsJson_and_preservesRows() {
        // 1. Seed a v5 database with representative rows.
        helper.createDatabase(dbName, 5).use { db ->
            db.execSQL(
                "INSERT INTO sessions " +
                    "(id, tool, title, ts, subject, chapter, exercise, buddyState, exerciseStatus) " +
                    "VALUES ('s1', 'answer', 'Existing', 1000, 'Physics', NULL, '', NULL, 0)",
            )
            db.execSQL(
                "INSERT INTO messages " +
                    "(sessionId, idx, role, text, imageName, imageUri, status, error) " +
                    "VALUES ('s1', 0, 'ai', 'answer text [S1]', NULL, NULL, 0, NULL)",
            )
        }

        // 2. Run migration and validate against 6.json.
        helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_5_6).use { db ->
            // 3. Existing row preserved; citationsJson = null (no citations).
            db.query(
                "SELECT sessionId, text, citationsJson FROM messages WHERE sessionId = 's1'",
            ).use { c ->
                c.moveToFirst()
                assertEquals("s1", c.getString(0))
                assertEquals("answer text [S1]", c.getString(1))
                assertNull(c.getString(2))
            }
            // 4. New column is writable, and encode/decode round-trip works.
            val citations = listOf(
                Citation(
                    citationId = "S1",
                    unitId = "CLS11_PHY_CH07_S10_U051",
                    chapter = "Chapter 7",
                    section = "Physics > Ch7 > 7.5.3",
                    pageStart = 114,
                    pageEnd = 114,
                    title = "Drift Speed",
                    unitType = "concept",
                    text = "The drift speed of electrons is...",
                ),
            )
            val json = encodeCitations(citations)
            db.execSQL("UPDATE messages SET citationsJson = ? WHERE sessionId = 's1'", arrayOf(json))
            db.query("SELECT citationsJson FROM messages WHERE sessionId = 's1'").use { c ->
                c.moveToFirst()
                val raw = c.getString(0)
                val back = decodeCitations(raw)
                assertEquals(1, back?.size)
                assertEquals("S1", back!![0].citationId)
                assertEquals("Drift Speed", back[0].title)
                assertEquals("The drift speed of electrons is...", back[0].text)
            }
        }
    }
}