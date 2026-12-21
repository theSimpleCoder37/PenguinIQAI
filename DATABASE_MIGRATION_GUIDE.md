# DATABASE_MIGRATION_GUIDE.md — PenguinIQ AI

**Purpose:** This file is the SINGLE SOURCE OF TRUTH for how database
schema changes must be made in this project. Every future schema change
(adding a column, adding a table, changing types, etc.) MUST follow this
guide. The goal is **zero data loss for existing users** on every app
update.

**Read this file before touching `SessionRepository.kt`, `Models.kt`, or
any Room entity.**

Last updated: 2026-12-21 (Gemini waterfall — added `messages.modelId` + `sessions.exerciseModelId`, v6→v7).

---

## 1. The One Rule That Cannot Be Broken

> **NEVER add `fallbackToDestructiveMigration()` to the Room builder.**

That single method call makes Room **drop every table and rebuild from
scratch** whenever the schema version changes. Users who update the app
lose **every session, message, image reference, and preference** silently.

The current `AppDatabase.get()` in `SessionRepository.kt` correctly uses
`.addMigrations(...)` only. **Keep it that way.** If a code review ever
sees `fallbackToDestructiveMigration()` in a diff, reject it.

---

## 2. What Room Does By Itself (Why We Are Safe)

Room has a **compile-time schema verifier** built into KSP:

- Every entity change must be matched by a bump of
  `@Database(version = N)`.
- Every version bump must be matched by a `Migration(N-1, N)` object
  registered in `addMigrations(...)`.
- The migration's SQL is checked against the exported schema JSON
  (`app/schemas/.../N.json`) at build time.
- **If the SQL is wrong, the build FAILS.** The app cannot ship with a
  broken migration.

This means: as long as the project builds green, migrations are
**structurally** correct. Runtime behavior (does the data actually
survive?) is verified by the runtime migration test (Section 5).

---

## 3. Mandatory Checklist For Every Schema Change

When you need to change the database schema (add a column, add a table,
etc.), follow this exact sequence. **No step is optional.**

### Step 1 — Bump the version

In `app/src/main/java/com/penguiniq/ai/ui/state/SessionRepository.kt`:

```kotlin
// BEFORE
@Database(entities = [...], version = 5, exportSchema = true)

// AFTER
@Database(entities = [...], version = 6, exportSchema = true)
```

### Step 2 — Write the migration

Add a `Migration` object next to the existing ones (same file):

```kotlin
/**
 * Short description of what this migration does and why.
 * Note whether it is NON-destructive.
 */
val MIGRATION_5_6: Migration = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE messages ADD COLUMN language TEXT")
    }
}
```

Rules for the SQL:
- `ALTER TABLE ... ADD COLUMN` is safe as long as the new column is
  nullable, or has a `NOT NULL DEFAULT <value>`.
- **Never** `DROP TABLE`, `DROP COLUMN`, or `DELETE FROM` in a migration
  unless the user has explicitly approved a data-loss operation.
- If you must rename a column, SQLite 3.25+ supports
  `ALTER TABLE ... RENAME COLUMN`. Room's SQLite version supports it.
- If you must change a type, use the pattern: create new column →
  copy data → drop old column → rename new column (SQLite doesn't have
  `ALTER COLUMN`).

### Step 3 — Register the migration

In the same file, inside `AppDatabase.companion.get()`:

```kotlin
.addMigrations(
    MIGRATION_1_2,
    MIGRATION_2_3,
    MIGRATION_3_4,
    MIGRATION_4_5,
    MIGRATION_5_6,   // ← add the new one
)
```

### Step 4 — Update the entity + mapper

Update the `@Entity` data class and, if needed, the mapping functions
`mapSession(...)`, `Session.toEntity()`, `combineSessions(...)` so that
the in-memory model and the on-disk shape stay in sync.

Update `saveSessions(...)` if the new field must be written on every
save. Nullable fields with sensible defaults often need nothing here.

### Step 5 — Write the runtime migration test

Add a test in `app/src/androidTest/java/com/penguiniq/ai/` modeled on
`Migration4To5Test.kt`:

1. `helper.createDatabase(dbName, 5)` — seed a DB at the OLD version.
2. Insert representative rows using the OLD columns.
3. `helper.runMigrationsAndValidate(dbName, 6, true, MIGRATION_5_6)`
   — this both runs the migration AND validates against `6.json`.
4. Assert that the old rows survived.
5. Assert that the new column is present and writable.

Naming convention: `Migration5To6Test.kt`.

### Step 6 — Run the tests

```bash
# Unit tests (must stay green — no regressions in the mapper)
./gradlew :app:testDebugUnitTest

# Migration runtime test — build and run in separate steps
./gradlew :app:assembleDebugAndroidTest
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.penguiniq.ai.Migration5To6Test

# Final build gate
./gradlew :app:assembleDebug
```

**All three must pass before committing.** Note: `connectedDebugAndroidTest`
sometimes exits with code 1 due to a device-cleanup race even when the
test passed (this happened on Batch 1). Always cross-check the XML result
at `app/build/outputs/androidTest-results/connected/debug/TEST-*.xml` —
the `failures="0"` attribute there is the real test result.

### Step 7 — Verify the exported schema

After the build, `app/schemas/com.penguiniq.ai.ui.state.AppDatabase/6.json`
must exist and must be **committed to git**. This file is what future
migration tests will use to validate against. If it's missing, the KSP
`room.schemaLocation` config is broken (check `app/build.gradle.kts`).

### Step 8 — Update this guide

Add a one-line entry to Section 7 (Change Log) below.

---

## 4. Common Mistakes To Avoid

| Mistake | Why it's dangerous |
|---|---|
| Adding `fallbackToDestructiveMigration()` | **Wipes all user data** on schema change. Forbidden. |
| Bumping the version without writing a `Migration` object | Room throws `IllegalStateException` on upgrade → app crashes on launch for existing users. Not silent data loss, but terrible UX. |
| Forgetting to register a new `Migration` in `addMigrations(...)` | Same crash as above. |
| Writing a migration that `DROP TABLE`s | Direct data loss. Never do this without explicit user approval. |
| Changing an entity field's type without a migration | Room's runtime schema validator fails → crash. |
| Making a column `NOT NULL` without a default | Existing rows can't fill the new column → migration fails. Use `NOT NULL DEFAULT <value>`. |
| Not committing the exported `N.json` schema | Future migration tests can't validate against it. |

---

## 5. Why A Runtime Migration Test Matters

KSP validates that the migration **transforms the v(N-1) schema into the
v(N) schema**. But it does not verify that existing rows survive with
their data intact, or that the new column behaves as expected on real
SQLite.

The runtime test (`MigrationNToN+1Test.kt`) does that:

- Creates a real v(N-1) DB with real rows.
- Runs the migration.
- Asserts rows are preserved.
- Asserts the new column works.

Without this test, a broken migration could ship and only be discovered
when real users update and their data corrupts or their app crashes.
**Write the test.**

---

## 6. Current Schema History

| Version | Change | Migration object | Schema JSON | Runtime test |
|---|---|---|---|---|
| 1 | Initial schema (sessions + messages tables) | — | `1.json` — **missing from git history** | — |
| 2 | Added `sessions.buddyState` | `MIGRATION_1_2` | `2.json` ✅ | none |
| 3 | Added `messages.status` | `MIGRATION_2_3` | `3.json` — **missing from git history** | none |
| 4 | Added `sessions.exerciseStatus` | `MIGRATION_3_4` | `4.json` ✅ | none |
| 5 | Added `messages.error` (Batch 1, 2026-11-13) | `MIGRATION_4_5` | `5.json` ✅ | `Migration4To5Test` ✅ |
| 6 | Added `messages.citationsJson` (Batch 4B, 2026-11-14) | `MIGRATION_5_6` | `6.json` (auto-generated) | `Migration5To6Test` |
| 7 | Added `messages.modelId` + `sessions.exerciseModelId` (waterfall label, 2026-12-21) | `MIGRATION_6_7` | `7.json` (auto-generated) | `Migration6To7Test` |

**Note about `1.json` and `3.json`:** These were not committed to git in
the early phases of the project (before the schema-export convention was
established). They cannot be reconstructed retroactively without checking
out the historical source. The migration chain still works (KSP verifies
v1→v5 SQL is consistent with the final `5.json`), but a full runtime test
of `v1 → v5` is not possible until these schemas are recovered. Low
priority because very old installs are rare, but keep this in mind if a
user reports an upgrade issue from a pre-v5 build.

---

## 7. Change Log (add a row for every schema change)

| Date | Version | Change | Author |
|---|---|---|---|
| 2026-11-13 | v5 | Added `messages.error` (nullable TEXT) so generation failure survives process death. Migration `MIGRATION_4_5`. Test `Migration4To5Test`. | Batch 1 |
| 2026-11-14 | v6 | Added `messages.citationsJson` (nullable TEXT, JSON-encoded `List<Citation>`) so clickable citations survive process death. Migration `MIGRATION_5_6`. Test `Migration5To6Test`. | Batch 4B |
| 2026-12-21 | v7 | Added `messages.modelId` + `sessions.exerciseModelId` (nullable TEXT) so each answer can show a tiny answering-model label after process death. Migration `MIGRATION_6_7`. Test `Migration6To7Test`. | Gemini waterfall |

---

## 8. Quick Reference — Where Things Live

- **Entities + DAO + migrations + Room builder:**
  `app/src/main/java/com/penguiniq/ai/ui/state/SessionRepository.kt`
- **In-memory models (`Message`, `Session`):**
  `app/src/main/java/com/penguiniq/ai/data/Models.kt`
- **Exported schema JSONs (committed):**
  `app/schemas/com.penguiniq.ai.ui.state.AppDatabase/N.json`
- **Migration runtime tests:**
  `app/src/androidTest/java/com/penguiniq/ai/MigrationNToN+1Test.kt`
- **KSP schema location config:**
  `app/build.gradle.kts` → `ksp { arg("room.schemaLocation", ...) }`

---

## 9. TL;DR For The Impatient

1. Change the entity.
2. Bump `@Database(version = N)`.
3. Write `MIGRATION_(N-1)_N`.
4. Register it in `addMigrations()`.
5. Update mapper functions.
6. Write `Migration(N-1)ToNTest`.
7. Run: `testDebugUnitTest` + `assembleDebugAndroidTest` + `connectedDebugAndroidTest` + `assembleDebug`.
8. Commit the new `N.json` schema.
9. **Never** add `fallbackToDestructiveMigration()`.
10. Update this file's Section 6 and Section 7.

Done. Users' data is safe.
