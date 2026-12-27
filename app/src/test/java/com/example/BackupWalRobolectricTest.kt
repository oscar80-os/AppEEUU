package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.ObraSeguraDatabase
import com.example.data.local.SessionParticipantEntity
import com.example.data.local.TrainingSessionEntity
import com.example.data.local.WorkerEntity
import com.example.data.model.AppSettings
import com.example.data.model.FontSizeOption
import com.example.data.model.ParticipantStatus
import com.example.ObraSeguraApp
import com.example.ui.BackupStatus
import com.example.ui.ObraSeguraViewModel
import com.example.util.BackupHelper
import com.example.util.BackupLimitExceededException
import com.example.util.InsufficientStorageException
import com.example.util.RestorePreWriteException
import com.example.util.RestoreRollbackException
import com.example.util.SecurityCrypto
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.os.Looper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupWalRobolectricTest {

    @Test
    fun walBackupRestore_restoresAllWorkersSessionsParticipantsAndRewritesSignaturePaths() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_wal_backup_restore.db"
        val oldSigDir = File(context.cacheDir, "old_sigs_test").apply {
            deleteRecursively()
            mkdirs()
        }
        val newSigDir = File(context.cacheDir, "new_phone_sigs_test").apply {
            deleteRecursively()
            mkdirs()
        }
        val backupFile = File(context.cacheDir, "wal_test_backup.obraseg").apply { delete() }
        context.deleteDatabase(dbName)

        val db1 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()

        try {
            // Create 3 workers
            val w1 = db1.workerDao().insert(WorkerEntity(fullName = "Carlos Morales", trade = "Construcción"))
            val w2 = db1.workerDao().insert(WorkerEntity(fullName = "Rosa Jiménez", trade = "Limpieza"))
            val w3 = db1.workerDao().insert(WorkerEntity(fullName = "Luis Herrera", trade = "Jardinería"))

            // Create 2 signature PNG files in oldSigDir
            val sig1 = writeTestSignature(File(oldSigDir, "sig_carlos.png"))
            val sig2 = writeTestSignature(File(oldSigDir, "sig_rosa.png"))

            // Create 2 sessions (3 participants total)
            val s1 = db1.trainingSessionDao().insertSession(
                TrainingSessionEntity(
                    sessionUuid = "wal-session-1",
                    courseId = "falls",
                    courseTitleEs = "Prevención de caídas",
                    courseTitleEn = "Fall Prevention",
                    courseVersion = "",
                    courseWasDraft = true,
                    companyName = "Morales LLC",
                    supervisorName = "Carlos",
                    jobSite = "Obra Norte",
                    talkLanguage = "es",
                    isLegacyGroup = false,
                    createdAtMillis = 1710000000000L,
                ),
            )
            db1.trainingSessionDao().insertParticipants(
                listOf(
                    SessionParticipantEntity(
                        sessionId = s1,
                        workerId = w1,
                        workerName = "Carlos Morales",
                        workerTrade = "Construcción",
                        correctAnswers = 5,
                        totalQuestions = 5,
                        scorePercent = 100,
                        status = ParticipantStatus.PASSED.dbValue,
                        signaturePath = sig1.absolutePath,
                        signedAtMillis = 1710000005000L,
                    ),
                    SessionParticipantEntity(
                        sessionId = s1,
                        workerId = w2,
                        workerName = "Rosa Jiménez",
                        workerTrade = "Limpieza",
                        correctAnswers = 4,
                        totalQuestions = 5,
                        scorePercent = 80,
                        status = ParticipantStatus.PASSED.dbValue,
                        signaturePath = sig2.absolutePath,
                        signedAtMillis = 1710000010000L,
                    ),
                ),
            )

            val s2 = db1.trainingSessionDao().insertSession(
                TrainingSessionEntity(
                    sessionUuid = "wal-session-2",
                    courseId = "chemical_safety",
                    courseTitleEs = "Productos químicos y etiquetas",
                    courseTitleEn = "Chemicals and Labels",
                    courseVersion = "",
                    courseWasDraft = true,
                    companyName = "Morales LLC",
                    supervisorName = "Carlos",
                    jobSite = "Obra Sur",
                    talkLanguage = "es",
                    isLegacyGroup = false,
                    createdAtMillis = 1710005000000L,
                ),
            )
            db1.trainingSessionDao().insertParticipants(
                listOf(
                    SessionParticipantEntity(
                        sessionId = s2,
                        workerId = w3,
                        workerName = "Luis Herrera",
                        workerTrade = "Jardinería",
                        correctAnswers = 0,
                        totalQuestions = 0,
                        scorePercent = 0,
                        status = ParticipantStatus.ATTENDED_ONLY.dbValue,
                        signaturePath = "",
                        signedAtMillis = 1710005005000L,
                    ),
                ),
            )

            // Create and verify encrypted backup while WAL DB is still open
            val summary = BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db1,
                dbFile = context.getDatabasePath(dbName),
                sigDir = oldSigDir,
                destFile = backupFile,
                password = "ClaveWAL2026!",
            ).getOrThrow()

            assertEquals(3, summary.workerCount)
            assertEquals(2, summary.sessionCount)
            assertEquals(3, summary.participantCount)
            assertEquals(2, summary.signatureCount)
            assertTrue(backupFile.exists() && backupFile.length() > 100L)

            // Simulate erasing all data and removing original signatures folder
            db1.trainingSessionDao().deleteAllParticipants()
            db1.trainingSessionDao().deleteAllSessions()
            db1.workerDao().deleteAll()
            oldSigDir.deleteRecursively()
            assertEquals(0, db1.workerDao().observeAll().first().size)
            assertEquals(0, db1.trainingSessionDao().observeAllWithParticipants().first().size)

            // Inspect backup before committing restore
            val inspection = BackupHelper.inspectBackupBytes(
                context = context,
                encrypted = backupFile.readBytes(),
                password = "ClaveWAL2026!",
            )
            assertEquals(3, inspection.workerCount)
            assertEquals(2, inspection.sessionCount)
            assertEquals(3, inspection.participantCount)
            assertEquals(2, inspection.signatureCount)
            assertEquals(3, inspection.dbVersion)

            // Restore into a DIFFERENT signatures directory (simulating another phone)
            val restoreResult = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = dbName,
                targetSigDir = newSigDir,
                closeRoom = { db1.close() },
            )
            assertTrue("Restore must succeed: ${restoreResult.exceptionOrNull()}", restoreResult.isSuccess)

            // Reopen Room DB and verify all data + rewritten signaturePath values
            val db2 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .allowMainThreadQueries()
                .build()
            try {
                val restoredWorkers = db2.workerDao().observeAll().first()
                assertEquals(3, restoredWorkers.size)
                assertEquals(
                    setOf("Carlos Morales", "Rosa Jiménez", "Luis Herrera"),
                    restoredWorkers.map { it.fullName }.toSet(),
                )

                val restoredSessions = db2.trainingSessionDao().observeAllWithParticipants().first()
                assertEquals(2, restoredSessions.size)

                val allParticipants = restoredSessions.flatMap { it.participants }
                assertEquals(3, allParticipants.size)

                val sigParticipants = allParticipants.filter { it.signaturePath.isNotBlank() }
                assertEquals(2, sigParticipants.size)
                sigParticipants.forEach { p ->
                    assertTrue(
                        "signaturePath must point to newSigDir, got ${p.signaturePath}",
                        p.signaturePath.startsWith(newSigDir.absolutePath),
                    )
                    assertTrue(
                        "Rewritten signature file must exist: ${p.signaturePath}",
                        File(p.signaturePath).exists(),
                    )
                }
            } finally {
                db2.close()
            }
        } finally {
            runCatching { db1.close() }
            context.deleteDatabase(dbName)
            oldSigDir.deleteRecursively()
            newSigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun corruptedBackup_rejectsInspectionAndLeavesCurrentLiveDataIntact() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_wal_corrupt_backup.db"
        val sigDir = File(context.cacheDir, "corrupt_sigs_test").apply {
            deleteRecursively()
            mkdirs()
        }
        val backupFile = File(context.cacheDir, "wal_corrupt_backup.obraseg").apply { delete() }
        context.deleteDatabase(dbName)

        val db = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()

        try {
            db.workerDao().insert(WorkerEntity(fullName = "Ana", trade = "Limpieza"))
            db.workerDao().insert(WorkerEntity(fullName = "Beto", trade = "Pintura"))
            db.workerDao().insert(WorkerEntity(fullName = "Clara", trade = "Jardinería"))

            BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "Password123!",
            ).getOrThrow()

            // Add a live worker that must remain intact after failed corrupt backup attempts
            db.workerDao().insert(WorkerEntity(fullName = "Intacto", trade = "Construcción"))

            // 1. Corrupt encrypted bytes directly
            val corruptedBytes = backupFile.readBytes().copyOf()
            corruptedBytes[corruptedBytes.lastIndex - 3] =
                (corruptedBytes[corruptedBytes.lastIndex - 3].toInt() xor 0x5A).toByte()
            var tamperedFailed = false
            try {
                BackupHelper.inspectBackupBytes(context, corruptedBytes, "Password123!")
            } catch (_: Throwable) {
                tamperedFailed = true
            }
            assertTrue("Tampered ciphertext must fail inspection", tamperedFailed)

            // 2. Validly encrypted ZIP containing corrupt non-SQLite DB bytes
            val badZip = ByteArrayOutputStream().use { baos ->
                ZipOutputStream(baos).use { zos ->
                    zos.putNextEntry(ZipEntry("db/obra_segura.db"))
                    zos.write("NOT A VALID SQLITE DATABASE AT ALL 1234567890".repeat(5).toByteArray())
                    zos.closeEntry()
                }
                baos.toByteArray()
            }
            val encryptedBadZip = SecurityCrypto.encryptBackupBytes(badZip, "Password123!")
            var badSqlFailed = false
            try {
                BackupHelper.inspectBackupBytes(context, encryptedBadZip, "Password123!")
            } catch (_: Throwable) {
                badSqlFailed = true
            }
            assertTrue("Corrupt SQLite payload must fail inspection", badSqlFailed)

            // Live DB must still contain all 4 workers including "Intacto"
            val liveWorkers = db.workerDao().observeAll().first()
            assertEquals(4, liveWorkers.size)
            assertTrue(liveWorkers.any { it.fullName == "Intacto" })
        } finally {
            db.close()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun backupReminder_usesFirstSetupAtWhenNoRealBackupExists() {
        val now = 1_800_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val fresh = AppSettings(
            onboardingCompleted = true,
            lastBackupAtMillis = 0L,
            firstSetupAtMillis = System.currentTimeMillis() - dayMs,
        )
        assertFalse("Fresh setup without backup must not remind yet", fresh.needsBackupReminder)

        val overdueNoBackup = AppSettings(
            onboardingCompleted = true,
            lastBackupAtMillis = 0L,
            firstSetupAtMillis = System.currentTimeMillis() - (31L * dayMs),
        )
        assertTrue("31 days after first setup without backup must remind", overdueNoBackup.needsBackupReminder)

        val recentlyBackedUp = AppSettings(
            onboardingCompleted = true,
            lastBackupAtMillis = System.currentTimeMillis() - (2L * dayMs),
            firstSetupAtMillis = System.currentTimeMillis() - (60L * dayMs),
        )
        assertFalse("Recent real backup resets 30-day reminder", recentlyBackedUp.needsBackupReminder)
        assertTrue(now > 0L)
    }

    @Test
    fun backupSettings_includesNonSensitivePreferencesAndExcludesPinAndRecovery() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_wal_settings_backup.db"
        val sigDir = File(context.cacheDir, "settings_sigs_test").apply {
            deleteRecursively(); mkdirs()
        }
        val backupFile = File(context.cacheDir, "settings_backup.obraseg").apply { delete() }
        context.deleteDatabase(dbName)

        val db = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        try {
            db.workerDao().insert(WorkerEntity(fullName = "Diego", trade = "Pintura"))
            val settings = AppSettings(
                onboardingCompleted = true,
                companyName = "Pinturas Sur LLC",
                supervisorName = "Marta Ruiz",
                languageCode = "en",
                fontSize = FontSizeOption.LARGE,
                reminderDays = 60,
                autoReadEnabled = true,
                supervisorPinHash = "SECRET_PIN_HASH_NEVER_EXPORT",
                supervisorPinSalt = "SECRET_PIN_SALT_NEVER_EXPORT",
                recoveryCodeHash = "SECRET_REC_HASH_NEVER_EXPORT",
                recoveryCodeSalt = "SECRET_REC_SALT_NEVER_EXPORT",
            )
            val summary = BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "StrongPassword99",
                settings = settings,
            ).getOrThrow()
            assertTrue(summary.hasSettings)

            // Inspect raw decrypted ZIP to guarantee zero PIN/recovery keys leaked
            val plainZip = SecurityCrypto.decryptBackupBytes(backupFile.readBytes(), "StrongPassword99")
            val zipText = String(plainZip, Charsets.UTF_8)
            assertFalse("PIN hash must never be in backup", zipText.contains("SECRET_PIN_HASH"))
            assertFalse("PIN salt must never be in backup", zipText.contains("SECRET_PIN_SALT"))
            assertFalse("Recovery hash must never be in backup", zipText.contains("SECRET_REC_HASH"))
            assertFalse("Recovery salt must never be in backup", zipText.contains("SECRET_REC_SALT"))

            val inspection = BackupHelper.inspectBackupBytes(context, backupFile.readBytes(), "StrongPassword99")
            try {
                val s = inspection.restoredSettings!!
                assertEquals("Pinturas Sur LLC", s.companyName)
                assertEquals("Marta Ruiz", s.supervisorName)
                assertEquals("en", s.languageCode)
                assertEquals("large", s.fontSizeKey)
                assertEquals(60, s.reminderDays)
                assertEquals(true, s.autoReadEnabled)
            } finally {
                inspection.dispose()
            }
        } finally {
            db.close()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun legacyV2BackupWithoutSettingsAnd6CharPassword_restoresCleanly() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val legacyDbName = "test_legacy_v2_src.db"
        val targetDbName = "test_legacy_v2_target.db"
        val sigDir = File(context.cacheDir, "legacy_v2_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        context.deleteDatabase(legacyDbName)
        context.deleteDatabase(targetDbName)

        // Manually build a genuine v2 SQLite DB (no participantLanguage column)
        val legacyDbFile = context.getDatabasePath(legacyDbName)
        legacyDbFile.parentFile?.mkdirs()
        val raw = SQLiteDatabase.openOrCreateDatabase(legacyDbFile, null)
        raw.execSQL(
            """
            CREATE TABLE `workers` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `fullName` TEXT NOT NULL,
                `trade` TEXT NOT NULL,
                `isArchived` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        raw.execSQL(
            """
            CREATE TABLE `training_sessions` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionUuid` TEXT NOT NULL,
                `courseId` TEXT NOT NULL,
                `courseTitleEs` TEXT NOT NULL,
                `courseTitleEn` TEXT NOT NULL,
                `courseVersion` TEXT NOT NULL,
                `courseWasDraft` INTEGER NOT NULL,
                `companyName` TEXT NOT NULL,
                `supervisorName` TEXT NOT NULL,
                `jobSite` TEXT NOT NULL,
                `talkLanguage` TEXT NOT NULL,
                `isLegacyGroup` INTEGER NOT NULL,
                `createdAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        raw.execSQL(
            """
            CREATE TABLE `session_participants` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `sessionId` INTEGER NOT NULL,
                `workerId` INTEGER NOT NULL,
                `workerName` TEXT NOT NULL,
                `workerTrade` TEXT NOT NULL,
                `correctAnswers` INTEGER NOT NULL,
                `totalQuestions` INTEGER NOT NULL,
                `scorePercent` INTEGER NOT NULL,
                `status` TEXT NOT NULL,
                `signaturePath` TEXT NOT NULL,
                `signedAtMillis` INTEGER NOT NULL,
                `isLegacyGroup` INTEGER NOT NULL,
                FOREIGN KEY(`sessionId`) REFERENCES `training_sessions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        raw.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_training_sessions_sessionUuid` ON `training_sessions` (`sessionUuid`)",
        )
        raw.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_session_participants_sessionId` ON `session_participants` (`sessionId`)",
        )
        raw.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_session_participants_workerId` ON `session_participants` (`workerId`)",
        )
        raw.execSQL(
            """
            CREATE TABLE `training_records` (
                `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                `courseId` TEXT NOT NULL,
                `courseTitleEs` TEXT NOT NULL,
                `courseTitleEn` TEXT NOT NULL,
                `companyName` TEXT NOT NULL,
                `workerIdsCsv` TEXT NOT NULL,
                `workerNamesCsv` TEXT NOT NULL,
                `correctAnswers` INTEGER NOT NULL,
                `totalQuestions` INTEGER NOT NULL,
                `scorePercent` INTEGER NOT NULL,
                `passed` INTEGER NOT NULL,
                `signaturePath` TEXT NOT NULL,
                `completedAtMillis` INTEGER NOT NULL
            )
            """.trimIndent(),
        )
        raw.execSQL("INSERT INTO workers VALUES (1, 'Elena Cruz', 'Limpieza', 0, 1700000000000)")
        raw.execSQL(
            """
            INSERT INTO training_sessions VALUES (
                1, 'legacy-v2-uuid', 'falls', 'Caídas', 'Falls', '', 1,
                'Empresa Antigua', 'Sup', 'Obra', 'es', 0, 1700000000000
            )
            """.trimIndent(),
        )
        raw.execSQL(
            """
            INSERT INTO session_participants VALUES (
                1, 1, 1, 'Elena Cruz', 'Limpieza', 5, 5, 100, 'PASSED', '', 1700000005000, 0
            )
            """.trimIndent(),
        )
        raw.version = 2
        raw.close()

        // Package ZIP with NO settings JSON, encrypt with legacy 6-char password
        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("db/obra_segura.db"))
                zos.write(legacyDbFile.readBytes())
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val encryptedLegacy = SecurityCrypto.encryptBackupBytes(zipBytes, "123456")

        try {
            val inspection = BackupHelper.inspectBackupBytes(context, encryptedLegacy, "123456")
            assertEquals(2, inspection.dbVersion)
            assertEquals(1, inspection.workerCount)
            assertEquals(1, inspection.sessionCount)
            assertEquals(null, inspection.restoredSettings)

            val commitRes = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = targetDbName,
                targetSigDir = sigDir,
                closeRoom = {},
            )
            assertTrue("Legacy v2 restore must succeed: ${commitRes.exceptionOrNull()}", commitRes.isSuccess)

            // Opening with Room v3 must run MIGRATION_2_3 seamlessly
            val opened = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, targetDbName)
                .addMigrations(ObraSeguraDatabase.MIGRATION_1_2, ObraSeguraDatabase.MIGRATION_2_3)
                .allowMainThreadQueries()
                .build()
            try {
                val workers = opened.workerDao().observeAll().first()
                assertEquals(1, workers.size)
                assertEquals("Elena Cruz", workers[0].fullName)
                val sessions = opened.trainingSessionDao().observeAllWithParticipants().first()
                assertEquals(1, sessions.size)
                assertEquals("es", sessions[0].participants[0].participantLanguage)
            } finally {
                opened.close()
            }
        } finally {
            context.deleteDatabase(legacyDbName)
            context.deleteDatabase(targetDbName)
            sigDir.deleteRecursively()
        }
    }

    @Test
    fun inducedRestoreFailure_recoversOriginalDataAndAllowsAddingWorker() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_restore_rollback.db"
        val sigDir = File(context.cacheDir, "rollback_sigs_test").apply {
            deleteRecursively(); mkdirs()
        }
        val backupFile = File(context.cacheDir, "rollback_backup.obraseg").apply { delete() }
        context.deleteDatabase(dbName)

        val db1 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        try {
            db1.workerDao().insert(WorkerEntity(fullName = "Original Uno", trade = "Albañil"))
            // Create a backup with 1 worker
            BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db1,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "BackupPassword1",
            ).getOrThrow()

            // Add a second worker to LIVE DB (must survive rollback!)
            db1.workerDao().insert(WorkerEntity(fullName = "Original Dos Vivo", trade = "Limpieza"))
            assertEquals(2, db1.workerDao().observeAll().first().size)

            val inspection = BackupHelper.inspectBackupBytes(context, backupFile.readBytes(), "BackupPassword1")
            val result = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = dbName,
                targetSigDir = sigDir,
                closeRoom = { db1.close() },
                onBeforeVerifyHook = { throw IllegalStateException("Simulated disk failure mid-restore") },
            )
            assertTrue("Restore with injected error must return failure", result.isFailure)

            // Marker must be cleaned up because rollback passed integrity check
            val marker = File(context.filesDir, "pending_restore_rollback.txt")
            assertFalse("Rollback marker must be cleared after verified recovery", marker.exists())

            // Reopen DB, verify original 2 workers returned, and insert a 3rd worker
            val db2 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .allowMainThreadQueries()
                .build()
            try {
                val names = db2.workerDao().observeAll().first().map { it.fullName }.toSet()
                assertEquals(setOf("Original Uno", "Original Dos Vivo"), names)
                db2.workerDao().insert(WorkerEntity(fullName = "Nuevo Tras Rollback", trade = "Pintura"))
                assertEquals(3, db2.workerDao().observeAll().first().size)
            } finally {
                db2.close()
            }
        } finally {
            runCatching { db1.close() }
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun restoringWithPendingDraft_deletesActiveSessionDraftFile() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_restore_draft_cleanup.db"
        val sigDir = File(context.cacheDir, "draft_cleanup_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        val backupFile = File(context.cacheDir, "draft_cleanup_backup.obraseg").apply { delete() }
        val draftFile = File(context.filesDir, "active_session_draft.json")
        context.deleteDatabase(dbName)

        val db = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        try {
            db.workerDao().insert(WorkerEntity(fullName = "Mario", trade = "Jardinería"))
            BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "DraftPassword88",
            ).getOrThrow()

            // Write an unfinished session draft before restoring
            draftFile.writeText("""{"sessionUuid":"pending-123","courseId":"falls","participants":[]}""")
            assertTrue(draftFile.exists())

            val inspection = BackupHelper.inspectBackupBytes(context, backupFile.readBytes(), "DraftPassword88")
            val result = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = dbName,
                targetSigDir = sigDir,
                closeRoom = { db.close() },
            )
            assertTrue(result.isSuccess)
            assertFalse("Pending draft must be deleted after restore", draftFile.exists())
        } finally {
            runCatching { db.close() }
            draftFile.delete()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun backupCancelOrShortPassword_leavesNoEmptyDestinationFile() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_empty_dest.db"
        val sigDir = File(context.cacheDir, "empty_dest_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        val destFile = File(context.cacheDir, "should_be_deleted.obraseg")
        context.deleteDatabase(dbName)

        val db = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            // Simulate empty file created by SAF picker before password confirmation
            destFile.writeBytes(ByteArray(0))
            assertTrue(destFile.exists())

            // Short password (<8) fails createEncryptedBackupToFile and removes destFile
            val failed = BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = destFile,
                password = "short",
            )
            assertTrue(failed.isFailure)
            assertFalse("Failed backup must delete destination file", destFile.exists())

            // Simulate user cancelling dialog after SAF returned a file URI
            val cancelledDest = File(context.cacheDir, "cancelled_dest.obraseg").apply {
                writeBytes(ByteArray(0))
            }
            assertTrue(cancelledDest.exists())
            BackupHelper.deleteUriSafely(context, Uri.fromFile(cancelledDest))
            assertFalse("Cancelled backup destination URI must be deleted", cancelledDest.exists())
        } finally {
            db.close()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            destFile.delete()
        }
    }

    @Test
    fun zipLimits_rejectExcessiveEntriesAndOversizedPayload() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manyEntriesZip = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                repeat(12) { idx ->
                    zos.putNextEntry(ZipEntry("signatures/sig_$idx.png"))
                    zos.write(ByteArray(16))
                    zos.closeEntry()
                }
            }
            baos.toByteArray()
        }
        val encryptedMany = SecurityCrypto.encryptBackupBytes(manyEntriesZip, "ZipLimitPass1")
        var limitThrown = false
        try {
            BackupHelper.inspectBackupBytes(
                context = context,
                encrypted = encryptedMany,
                password = "ZipLimitPass1",
                maxEntries = 5,
            )
        } catch (_: BackupLimitExceededException) {
            limitThrown = true
        }
        assertTrue("ZIP exceeding maxEntries must throw BackupLimitExceededException", limitThrown)

        val largeEntryZip = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("db/obra_segura.db"))
                zos.write(ByteArray(4096))
                zos.closeEntry()
            }
            baos.toByteArray()
        }
        val encryptedLarge = SecurityCrypto.encryptBackupBytes(largeEntryZip, "ZipLimitPass1")
        var sizeLimitThrown = false
        try {
            BackupHelper.inspectBackupBytes(
                context = context,
                encrypted = encryptedLarge,
                password = "ZipLimitPass1",
                maxEntryBytes = 512L,
            )
        } catch (_: BackupLimitExceededException) {
            sizeLimitThrown = true
        }
        assertTrue("ZIP exceeding maxEntryBytes must throw BackupLimitExceededException", sizeLimitThrown)
    }

    @Test
    fun insufficientStorage_abortsRestoreBeforeTouchingLiveDataAndSignatures() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_no_space_restore.db"
        val sigDir = File(context.cacheDir, "no_space_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        val backupFile = File(context.cacheDir, "no_space_backup.obraseg").apply { delete() }
        val marker = File(context.filesDir, "pending_restore_rollback.txt").apply { delete() }
        context.deleteDatabase(dbName)

        val db = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        try {
            val w1 = db.workerDao().insert(WorkerEntity(fullName = "Backup Worker", trade = "Construcción"))
            val sigBackup = writeTestSignature(File(sigDir, "sig_backup.png"))
            val backupBytesOriginal = sigBackup.readBytes()
            val s1 = db.trainingSessionDao().insertSession(
                TrainingSessionEntity(
                    sessionUuid = "no-space-s1",
                    courseId = "falls",
                    courseTitleEs = "Caídas",
                    courseTitleEn = "Falls",
                    courseVersion = "",
                    courseWasDraft = true,
                    companyName = "Obra Test",
                    supervisorName = "Sup",
                    jobSite = "Site A",
                    talkLanguage = "es",
                    isLegacyGroup = false,
                    createdAtMillis = 1710000000000L,
                ),
            )
            db.trainingSessionDao().insertParticipants(
                listOf(
                    SessionParticipantEntity(
                        sessionId = s1,
                        workerId = w1,
                        workerName = "Backup Worker",
                        workerTrade = "Construcción",
                        correctAnswers = 5,
                        totalQuestions = 5,
                        scorePercent = 100,
                        status = ParticipantStatus.PASSED.dbValue,
                        signaturePath = sigBackup.absolutePath,
                        signedAtMillis = 1710000001000L,
                    ),
                ),
            )
            BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "SpacePassword1",
            ).getOrThrow()

            // Modify live data and add a distinct live signature
            db.workerDao().insert(WorkerEntity(fullName = "Live Extra Worker", trade = "Pintura"))
            val sigLive = writeTestSignature(File(sigDir, "sig_live_only.png"))
            val liveSigBytes = sigLive.readBytes()

            val inspection = BackupHelper.inspectBackupBytes(context, backupFile.readBytes(), "SpacePassword1")
            val result = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = dbName,
                targetSigDir = sigDir,
                closeRoom = { db.close() },
                availableBytesProvider = { 1024L },
            )
            assertTrue(result.isFailure)
            assertTrue(
                "Expected InsufficientStorageException, got ${result.exceptionOrNull()}",
                result.exceptionOrNull() is InsufficientStorageException,
            )
            assertFalse("No rollback marker should be written when space is insufficient", marker.exists())
            assertEquals(2, db.workerDao().observeAll().first().size)
            assertTrue(sigBackup.exists() && sigBackup.readBytes().contentEquals(backupBytesOriginal))
            assertTrue(sigLive.exists() && sigLive.readBytes().contentEquals(liveSigBytes))
        } finally {
            runCatching { db.close() }
            marker.delete()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun failureBeforeReplaceHook_doesNotOverwriteLiveDataFromRollback() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_pre_replace_fail.db"
        val sigDir = File(context.cacheDir, "pre_replace_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        val backupFile = File(context.cacheDir, "pre_replace_backup.obraseg").apply { delete() }
        val marker = File(context.filesDir, "pending_restore_rollback.txt").apply { delete() }
        context.deleteDatabase(dbName)

        val db1 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        try {
            db1.workerDao().insert(WorkerEntity(fullName = "Old Backup Worker", trade = "Limpieza"))
            BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db1,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "PreReplacePass1",
            ).getOrThrow()

            // Live data differs from backup
            db1.workerDao().insert(WorkerEntity(fullName = "Current Live Worker", trade = "Jardinería"))
            val liveSig = writeTestSignature(File(sigDir, "sig_current_live.png"))
            val liveSigBytes = liveSig.readBytes()

            val inspection = BackupHelper.inspectBackupBytes(context, backupFile.readBytes(), "PreReplacePass1")
            val result = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = dbName,
                targetSigDir = sigDir,
                closeRoom = { db1.close() },
                onBeforeReplaceHook = { throw IllegalStateException("Failure before touching live files") },
            )
            assertTrue(result.isFailure)
            assertFalse(
                "Pre-replace failure must not wrap as RestoreRollbackException",
                result.exceptionOrNull() is RestoreRollbackException,
            )
            val preWriteErr = result.exceptionOrNull() as? RestorePreWriteException
            assertTrue(
                "Expected RestorePreWriteException with roomClosed=true, got ${result.exceptionOrNull()}",
                preWriteErr != null && preWriteErr.roomClosed,
            )
            assertFalse("Rollback marker must be deleted on pre-replace failure", marker.exists())

            val db2 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
                .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
                .allowMainThreadQueries()
                .build()
            try {
                val names = db2.workerDao().observeAll().first().map { it.fullName }.toSet()
                assertEquals(setOf("Old Backup Worker", "Current Live Worker"), names)
                assertTrue(liveSig.exists() && liveSig.readBytes().contentEquals(liveSigBytes))
            } finally {
                db2.close()
            }
        } finally {
            runCatching { db1.close() }
            marker.delete()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun failureDuringRestore_withCorruptedRollbackSignature_keepsMarkerAndReportsUnverified() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_corrupt_rollback_sig.db"
        val sigDir = File(context.cacheDir, "corrupt_rb_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        val backupFile = File(context.cacheDir, "corrupt_rb_backup.obraseg").apply { delete() }
        val marker = File(context.filesDir, "pending_restore_rollback.txt").apply { delete() }
        context.filesDir.listFiles { f -> f.isDirectory && f.name.startsWith("rollback_") }
            ?.forEach { it.deleteRecursively() }
        context.deleteDatabase(dbName)

        val db1 = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .allowMainThreadQueries()
            .build()
        var corruptedRollbackDir: File? = null
        try {
            db1.workerDao().insert(WorkerEntity(fullName = "Backup Alpha", trade = "Construcción"))
            val sigA = writeTestSignature(File(sigDir, "sig_alpha.png"))
            BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db1,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = backupFile,
                password = "RollbackSigPass1",
            ).getOrThrow()

            // Add live signature before restore so rollback directory contains it
            writeTestSignature(File(sigDir, "sig_live_rb.png"))
            db1.workerDao().insert(WorkerEntity(fullName = "Live Beta", trade = "Pintura"))

            val inspection = BackupHelper.inspectBackupBytes(context, backupFile.readBytes(), "RollbackSigPass1")
            val result = BackupHelper.commitStagedRestore(
                context = context,
                inspection = inspection,
                databaseName = dbName,
                targetSigDir = sigDir,
                closeRoom = { db1.close() },
                onBeforeVerifyHook = {
                    // Simulate corruption of a signature file inside rollbackDir while liveFilesModified == true
                    val rbDir = context.filesDir.listFiles { f -> f.isDirectory && f.name.startsWith("rollback_") }
                        ?.maxByOrNull { it.lastModified() }
                    corruptedRollbackDir = rbDir
                    val rbSig = File(rbDir, "signatures/sig_live_rb.png")
                    rbSig.writeBytes(ByteArray(3) { 0x11 })
                    throw IllegalStateException("Simulated failure during live replacement")
                },
            )
            assertTrue(result.isFailure)
            val rbErr = result.exceptionOrNull() as? RestoreRollbackException
            assertTrue("Expected RestoreRollbackException, got ${result.exceptionOrNull()}", rbErr != null)
            assertTrue("liveFilesModified must be true", rbErr!!.liveFilesModified)
            assertFalse("verified must be false when rollback signature is corrupted", rbErr.verified)
            assertTrue("Rollback marker must remain when recovery is unverified", marker.exists())
            assertTrue("Rollback directory must remain when recovery is unverified", corruptedRollbackDir?.exists() == true)
            assertTrue("Signature in live dir must still be intact checkable", sigA.exists())
        } finally {
            runCatching { db1.close() }
            marker.delete()
            corruptedRollbackDir?.deleteRecursively()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    @Test
    fun cancelOrFailureOnExistingNonEmptyBackupFile_preservesOriginalBytes() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "test_preserve_existing_backup.db"
        val sigDir = File(context.cacheDir, "preserve_backup_sigs").apply {
            deleteRecursively(); mkdirs()
        }
        val existingFile = File(context.cacheDir, "existing_real_backup.obraseg")
        val sentinelBytes = "EXISTING-ENCRYPTED-BACKUP-CONTENT-DO-NOT-DELETE".toByteArray(Charsets.UTF_8)
        existingFile.writeBytes(sentinelBytes)
        context.deleteDatabase(dbName)

        val db = Room.databaseBuilder(context, ObraSeguraDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        try {
            assertTrue(
                "uriHasExistingContent must detect non-empty file",
                BackupHelper.uriHasExistingContent(context, Uri.fromFile(existingFile)),
            )

            // Fail via short password (before write starts) -> original file MUST stay untouched
            val failedFile = BackupHelper.createEncryptedBackupToFile(
                context = context,
                roomDb = db,
                dbFile = context.getDatabasePath(dbName),
                sigDir = sigDir,
                destFile = existingFile,
                password = "short",
            )
            assertTrue(failedFile.isFailure)
            assertTrue("Existing non-empty file must NOT be deleted on failure", existingFile.exists())
            assertTrue(
                "Existing non-empty file bytes must remain unchanged",
                existingFile.readBytes().contentEquals(sentinelBytes),
            )

            // Simulate createEncryptedBackup failing before write with deleteDestOnFailure = false
            // (matches ViewModel setting pendingCreateCanDelete = !uriHasExistingContent)
            val canDelete = !BackupHelper.uriHasExistingContent(context, Uri.fromFile(existingFile))
            assertFalse("ViewModel must mark existing non-empty file as non-deletable", canDelete)
            val failedUri = BackupHelper.createEncryptedBackup(
                context = context,
                destUri = Uri.fromFile(existingFile),
                password = "short",
                deleteDestOnFailure = canDelete,
            )
            assertTrue(failedUri.isFailure)
            assertTrue(existingFile.exists())
            assertTrue(existingFile.readBytes().contentEquals(sentinelBytes))
        } finally {
            db.close()
            context.deleteDatabase(dbName)
            sigDir.deleteRecursively()
            existingFile.delete()
        }
    }

    @Test
    fun preWriteRestoreFailureAfterCloseRoom_rebuildsContainerAndAllowsAddingWorkerWithoutManualRestart() = runTest {
        val app = ApplicationProvider.getApplicationContext<ObraSeguraApp>()
        ObraSeguraDatabase.closeInstance()
        app.deleteDatabase(ObraSeguraDatabase.DATABASE_NAME)
        val sigDir = File(app.filesDir, "signatures").apply { deleteRecursively(); mkdirs() }
        val backupFile = File(app.cacheDir, "vm_pre_write_backup.obraseg").apply { delete() }
        app.rebuildContainer()

        val initialRepo = app.container.repository
        val viewModel = ObraSeguraViewModel(app, initialRepo)
        try {
            initialRepo.addWorker("Original Intacto", "Albañil")
            val dbLive = ObraSeguraDatabase.getInstance(app)
            BackupHelper.createEncryptedBackupToFile(
                context = app,
                roomDb = dbLive,
                dbFile = app.getDatabasePath(ObraSeguraDatabase.DATABASE_NAME),
                sigDir = sigDir,
                destFile = backupFile,
                password = "VmPreWritePass1",
            ).getOrThrow()

            val inspection = BackupHelper.inspectBackupBytes(app, backupFile.readBytes(), "VmPreWritePass1")
            viewModel.setPendingInspectionForTest(inspection)

            var restartTriggered = false
            viewModel.confirmStagedRestore(
                onRestartReady = { restartTriggered = true },
                commitRestore = { ctx, insp ->
                    BackupHelper.commitStagedRestore(
                        context = ctx,
                        inspection = insp,
                        databaseName = ObraSeguraDatabase.DATABASE_NAME,
                        targetSigDir = sigDir,
                        closeRoom = { ObraSeguraDatabase.closeInstance() },
                        onBeforeReplaceHook = { throw IllegalStateException("Injected pre-replace error") },
                    )
                },
            )

            // Wait for viewModelScope coroutine (runs on Dispatchers.Main + Dispatchers.IO)
            val deadline = System.currentTimeMillis() + 5_000L
            while (!restartTriggered && System.currentTimeMillis() < deadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20L)
            }
            assertTrue("Controlled restart callback must run after pre-write failure following closeRoom()", restartTriggered)
            assertEquals(BackupStatus.RestoreAbortedNoChanges, viewModel.backupUiState.value.status)
            assertEquals(BackupStatus.RestoreAbortedNoChanges, viewModel.pendingRestoreNotice.value)
            assertEquals(
                ObraSeguraViewModel.NOTICE_ABORTED_NO_CHANGES,
                app.pendingRestoreNoticeName,
            )

            // Add a worker RIGHT AFTER without manually restarting the app!
            var addedId = -1L
            viewModel.addWorker("Nuevo Sin Reiniciar", "Pintura") { id -> addedId = id }
            val addDeadline = System.currentTimeMillis() + 5_000L
            while (addedId <= 0L && System.currentTimeMillis() < addDeadline) {
                shadowOf(Looper.getMainLooper()).idle()
                Thread.sleep(20L)
            }
            assertTrue("Must be able to add worker right after pre-write failure without manual restart", addedId > 0L)

            val names = app.container.repository.allWorkersFlow.first().map { it.fullName }.toSet()
            assertEquals(setOf("Original Intacto", "Nuevo Sin Reiniciar"), names)
        } finally {
            app.consumePendingRestoreNoticeName()
            ObraSeguraDatabase.closeInstance()
            app.deleteDatabase(ObraSeguraDatabase.DATABASE_NAME)
            sigDir.deleteRecursively()
            backupFile.delete()
        }
    }

    private fun writeTestSignature(file: File): File {
        val bmp = Bitmap.createBitmap(200, 80, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            color = Color.BLACK
            strokeWidth = 4f
            style = Paint.Style.STROKE
        }
        canvas.drawLine(15f, 60f, 185f, 20f, paint)
        FileOutputStream(file).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        return file
    }
}
