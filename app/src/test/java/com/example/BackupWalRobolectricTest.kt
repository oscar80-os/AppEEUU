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
import com.example.data.model.ParticipantStatus
import com.example.util.BackupHelper
import com.example.util.SecurityCrypto
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
            assertEquals(2, inspection.dbVersion)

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
