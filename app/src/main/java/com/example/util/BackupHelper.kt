package com.example.util

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import com.example.data.local.ObraSeguraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class BackupVerificationSummary(
    val workerCount: Int,
    val sessionCount: Int,
    val participantCount: Int,
    val signatureCount: Int,
)

data class BackupInspection(
    val stageDir: File,
    val dbVersion: Int,
    val workerCount: Int,
    val sessionCount: Int,
    val participantCount: Int,
    val signatureCount: Int,
) {
    fun dispose() {
        runCatching { stageDir.deleteRecursively() }
    }
}

object BackupHelper {
    private const val DB_ENTRY = "db/obra_segura.db"
    private const val SIG_PREFIX = "signatures/"
    private const val SQLITE_MAGIC = "SQLite format 3"
    private const val MIN_DB_VERSION = 1
    private const val MAX_DB_VERSION = 2

    suspend fun createEncryptedBackup(
        context: Context,
        destUri: Uri,
        password: String,
    ): Result<BackupVerificationSummary> = withContext(Dispatchers.IO) {
        val tempSnapshot = File(context.cacheDir, "backup_snapshot_${UUID.randomUUID()}.db")
        var wroteToDest = false
        try {
            require(password.length >= 6) { "Password must be at least 6 characters" }
            val db = ObraSeguraDatabase.getInstance(context)
            val dbFile = context.getDatabasePath(ObraSeguraDatabase.DATABASE_NAME)
            val sigDir = File(context.filesDir, "signatures")

            // Snapshot live DB reliably (handles active WAL mode cleanly)
            snapshotDatabaseSafely(db, dbFile, tempSnapshot)
            val expectedCounts = readDatabaseAndSigCounts(tempSnapshot, sigDir)

            val zipBytes = buildBackupZip(tempSnapshot, sigDir)
            val encrypted = SecurityCrypto.encryptBackupBytes(zipBytes, password)

            context.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                out.write(encrypted)
                out.flush()
            } ?: error("Cannot open output stream")
            wroteToDest = true

            // Post-write verification: re-open, decrypt, integrity_check, compare counts
            val reopenedBytes = context.contentResolver.openInputStream(destUri)?.use { it.readBytes() }
                ?: error("Cannot reopen backup for verification")
            val inspection = inspectBackupBytes(context, reopenedBytes, password)
            try {
                check(inspection.workerCount == expectedCounts.workerCount) {
                    "Worker count mismatch after backup verification"
                }
                check(inspection.sessionCount == expectedCounts.sessionCount) {
                    "Session count mismatch after backup verification"
                }
                check(inspection.participantCount == expectedCounts.participantCount) {
                    "Participant count mismatch after backup verification"
                }
                check(inspection.signatureCount == expectedCounts.signatureCount) {
                    "Signature count mismatch after backup verification"
                }
                Result.success(
                    BackupVerificationSummary(
                        workerCount = inspection.workerCount,
                        sessionCount = inspection.sessionCount,
                        participantCount = inspection.participantCount,
                        signatureCount = inspection.signatureCount,
                    ),
                )
            } finally {
                inspection.dispose()
            }
        } catch (err: Throwable) {
            if (wroteToDest) {
                deleteUriSafely(context, destUri)
            }
            Result.failure(err)
        } finally {
            runCatching { tempSnapshot.delete() }
        }
    }

    /**
     * Internal test-friendly overload accepting an arbitrary RoomDatabase, DB file, sigDir, and dest File.
     */
    internal fun createEncryptedBackupToFile(
        context: Context,
        roomDb: ObraSeguraDatabase,
        dbFile: File,
        sigDir: File,
        destFile: File,
        password: String,
    ): Result<BackupVerificationSummary> {
        val tempSnapshot = File(context.cacheDir, "backup_snapshot_${UUID.randomUUID()}.db")
        return try {
            require(password.length >= 6) { "Password must be at least 6 characters" }
            snapshotDatabaseSafely(roomDb, dbFile, tempSnapshot)
            val expectedCounts = readDatabaseAndSigCounts(tempSnapshot, sigDir)
            val zipBytes = buildBackupZip(tempSnapshot, sigDir)
            val encrypted = SecurityCrypto.encryptBackupBytes(zipBytes, password)
            destFile.parentFile?.mkdirs()
            destFile.writeBytes(encrypted)

            val inspection = inspectBackupBytes(context, destFile.readBytes(), password)
            try {
                check(inspection.workerCount == expectedCounts.workerCount) { "Worker count mismatch" }
                check(inspection.sessionCount == expectedCounts.sessionCount) { "Session count mismatch" }
                check(inspection.participantCount == expectedCounts.participantCount) { "Participant count mismatch" }
                check(inspection.signatureCount == expectedCounts.signatureCount) { "Signature count mismatch" }
                Result.success(
                    BackupVerificationSummary(
                        workerCount = inspection.workerCount,
                        sessionCount = inspection.sessionCount,
                        participantCount = inspection.participantCount,
                        signatureCount = inspection.signatureCount,
                    ),
                )
            } finally {
                inspection.dispose()
            }
        } catch (err: Throwable) {
            runCatching { destFile.delete() }
            Result.failure(err)
        } finally {
            runCatching { tempSnapshot.delete() }
        }
    }

    /**
     * Reads PRAGMA wal_checkpoint(FULL) cursor and checks busy == 0, or uses VACUUM INTO when available.
     */
    private fun snapshotDatabaseSafely(
        roomDb: ObraSeguraDatabase,
        dbFile: File,
        tempSnapshot: File,
    ) {
        tempSnapshot.parentFile?.mkdirs()
        if (tempSnapshot.exists()) tempSnapshot.delete()

        val supportDb = roomDb.openHelper.writableDatabase
        // First try VACUUM INTO (atomic snapshot even with active WAL, SQLite 3.27+)
        val vacuumSucceeded = runCatching {
            val escaped = tempSnapshot.absolutePath.replace("'", "''")
            supportDb.execSQL("VACUUM INTO '$escaped'")
            tempSnapshot.exists() && tempSnapshot.length() > 100L
        }.getOrDefault(false)

        if (vacuumSucceeded) return

        // Fallback: run WAL checkpoint and actually read the returned row!
        var checkpointOk = false
        for (attempt in 0 until 3) {
            val cursor = supportDb.query("PRAGMA wal_checkpoint(FULL)")
            cursor.use { c ->
                if (c.moveToFirst()) {
                    val busy = c.getInt(0)
                    val logPages = c.getInt(1)
                    val checkpointed = c.getInt(2)
                    if (busy == 0 && (logPages <= 0 || checkpointed >= logPages)) {
                        checkpointOk = true
                    }
                }
            }
            if (checkpointOk) break
            Thread.sleep(60L)
        }
        check(checkpointOk) { "Database WAL checkpoint remained busy; please try again" }
        require(dbFile.exists()) { "Database file not found" }
        dbFile.copyTo(tempSnapshot, overwrite = true)
    }

    private fun buildBackupZip(dbSnapshot: File, sigDir: File): ByteArray =
        ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry(DB_ENTRY))
                FileInputStream(dbSnapshot).use { it.copyTo(zos) }
                zos.closeEntry()

                if (sigDir.exists()) {
                    sigDir.listFiles()
                        ?.filter { it.isFile && it.name.endsWith(".png") }
                        ?.sortedBy { it.name }
                        ?.forEach { sig ->
                            zos.putNextEntry(ZipEntry("$SIG_PREFIX${sig.name}"))
                            FileInputStream(sig).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                }
            }
            baos.toByteArray()
        }

    suspend fun inspectBackupFromUri(
        context: Context,
        srcUri: Uri,
        password: String,
    ): Result<BackupInspection> = withContext(Dispatchers.IO) {
        runCatching {
            val encrypted = context.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
                ?: error("Cannot read backup file")
            inspectBackupBytes(context, encrypted, password)
        }
    }

    internal fun inspectBackupBytes(
        context: Context,
        encrypted: ByteArray,
        password: String,
    ): BackupInspection {
        val plainZip = SecurityCrypto.decryptBackupBytes(encrypted, password)
        val stageDir = File(context.cacheDir, "restore_stage_${UUID.randomUUID()}").apply { mkdirs() }
        val stagedDb = File(stageDir, "obra_segura.db")
        val stagedSigDir = File(stageDir, "signatures").apply { mkdirs() }
        val canonicalStage = stageDir.canonicalPath
        var extractedDb = false
        var sigCount = 0

        try {
            ZipInputStream(ByteArrayInputStream(plainZip)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    val name = entry.name
                    if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                        error("Unsafe archive entry: $name")
                    }
                    when {
                        name == DB_ENTRY -> {
                            FileOutputStream(stagedDb).use { out -> zis.copyTo(out) }
                            val canonicalDb = stagedDb.canonicalPath
                            check(canonicalDb.startsWith(canonicalStage + File.separator)) { "Unsafe DB entry" }
                            extractedDb = true
                        }
                        name.startsWith(SIG_PREFIX) && !entry.isDirectory -> {
                            val fileName = name.removePrefix(SIG_PREFIX)
                            if (fileName.contains("/") || fileName.contains("\\") || fileName.isBlank()) {
                                error("Unsafe signature entry: $name")
                            }
                            val target = File(stagedSigDir, fileName)
                            check(target.canonicalPath.startsWith(canonicalStage + File.separator)) {
                                "Unsafe signature path"
                            }
                            FileOutputStream(target).use { out -> zis.copyTo(out) }
                            if (fileName.endsWith(".png")) sigCount++
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            require(extractedDb && stagedDb.exists() && stagedDb.length() >= 100L) {
                "Backup does not contain a database"
            }

            // Check SQLite magic header
            val header = ByteArray(15)
            FileInputStream(stagedDb).use { it.read(header) }
            require(String(header, Charsets.US_ASCII) == SQLITE_MAGIC) {
                "Invalid SQLite database header"
            }

            // Open read-only to check PRAGMA integrity_check, version, and required tables
            val checkDb = SQLiteDatabase.openDatabase(
                stagedDb.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            try {
                val integrityOk = checkDb.rawQuery("PRAGMA integrity_check", null).use { c ->
                    c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
                }
                check(integrityOk) { "Backup database failed PRAGMA integrity_check" }

                val dbVersion = checkDb.version
                check(dbVersion in MIN_DB_VERSION..MAX_DB_VERSION) {
                    "Unsupported database version: $dbVersion"
                }

                val tables = mutableSetOf<String>()
                checkDb.rawQuery(
                    "SELECT name FROM sqlite_master WHERE type='table'",
                    null,
                ).use { c ->
                    while (c.moveToNext()) tables.add(c.getString(0))
                }
                check("workers" in tables) { "Missing workers table" }
                if (dbVersion >= 2) {
                    check("training_sessions" in tables && "session_participants" in tables) {
                        "Missing v2 training tables"
                    }
                } else {
                    check("training_records" in tables) { "Missing v1 training_records table" }
                }

                val workersCount = queryCount(checkDb, "SELECT COUNT(*) FROM workers")
                val sessionsCount = if (dbVersion >= 2) {
                    queryCount(checkDb, "SELECT COUNT(*) FROM training_sessions")
                } else {
                    queryCount(checkDb, "SELECT COUNT(*) FROM training_records")
                }
                val participantsCount = if (dbVersion >= 2) {
                    queryCount(checkDb, "SELECT COUNT(*) FROM session_participants")
                } else {
                    sessionsCount
                }

                return BackupInspection(
                    stageDir = stageDir,
                    dbVersion = dbVersion,
                    workerCount = workersCount,
                    sessionCount = sessionsCount,
                    participantCount = participantsCount,
                    signatureCount = sigCount,
                )
            } finally {
                checkDb.close()
            }
        } catch (err: Throwable) {
            runCatching { stageDir.deleteRecursively() }
            throw err
        }
    }

    /**
     * Atomically replaces live DB and signatures from a staged BackupInspection, keeping a rollback copy
     * until replacement & signaturePath rewrite finish cleanly.
     */
    suspend fun commitStagedRestore(
        context: Context,
        inspection: BackupInspection,
        databaseName: String = ObraSeguraDatabase.DATABASE_NAME,
        targetSigDir: File = File(context.filesDir, "signatures"),
        closeRoom: () -> Unit = { ObraSeguraDatabase.closeInstance() },
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val rollbackDir = File(context.filesDir, "rollback_${UUID.randomUUID()}").apply { mkdirs() }
        val dbFile = context.getDatabasePath(databaseName)
        val walFile = File("${dbFile.absolutePath}-wal")
        val shmFile = File("${dbFile.absolutePath}-shm")

        val stagedDb = File(inspection.stageDir, "obra_segura.db")
        val stagedSigDir = File(inspection.stageDir, "signatures")
        var closedLiveDb = false

        try {
            check(stagedDb.exists()) { "Staged backup database no longer exists" }

            // 1. Close live Room instance and snapshot current files for rollback
            closeRoom()
            closedLiveDb = true

            val rollbackDb = File(rollbackDir, "obra_segura.db")
            val rollbackWal = File(rollbackDir, "obra_segura.db-wal")
            val rollbackShm = File(rollbackDir, "obra_segura.db-shm")
            val rollbackSig = File(rollbackDir, "signatures")

            if (dbFile.exists()) dbFile.copyTo(rollbackDb, overwrite = true)
            if (walFile.exists()) walFile.copyTo(rollbackWal, overwrite = true)
            if (shmFile.exists()) shmFile.copyTo(rollbackShm, overwrite = true)
            if (targetSigDir.exists()) targetSigDir.copyRecursively(rollbackSig, overwrite = true)

            // 2. Replace DB and signatures from stageDir
            walFile.delete()
            shmFile.delete()
            dbFile.parentFile?.mkdirs()
            stagedDb.copyTo(dbFile, overwrite = true)

            targetSigDir.deleteRecursively()
            targetSigDir.mkdirs()
            if (stagedSigDir.exists()) {
                stagedSigDir.listFiles()?.forEach { sig ->
                    if (sig.isFile) {
                        sig.copyTo(File(targetSigDir, sig.name), overwrite = true)
                    }
                }
            }

            // 3. Rewrite signaturePath values to point to THIS phone's signatures directory
            rewriteSignaturePaths(dbFile, targetSigDir)

            // 4. Verify integrity after rewriting paths
            val verifyDb = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            try {
                val ok = verifyDb.rawQuery("PRAGMA integrity_check", null).use { c ->
                    c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
                }
                check(ok) { "Restored database failed integrity check" }
            } finally {
                verifyDb.close()
            }

            Result.success(Unit)
        } catch (err: Throwable) {
            // Rollback current data cleanly if anything failed after closing live DB
            if (closedLiveDb) {
                runCatching {
                    val rollbackDb = File(rollbackDir, "obra_segura.db")
                    val rollbackWal = File(rollbackDir, "obra_segura.db-wal")
                    val rollbackShm = File(rollbackDir, "obra_segura.db-shm")
                    val rollbackSig = File(rollbackDir, "signatures")
                    if (rollbackDb.exists()) rollbackDb.copyTo(dbFile, overwrite = true)
                    if (rollbackWal.exists()) rollbackWal.copyTo(walFile, overwrite = true) else walFile.delete()
                    if (rollbackShm.exists()) rollbackShm.copyTo(shmFile, overwrite = true) else shmFile.delete()
                    if (rollbackSig.exists()) {
                        targetSigDir.deleteRecursively()
                        rollbackSig.copyRecursively(targetSigDir, overwrite = true)
                    }
                }
            }
            Result.failure(err)
        } finally {
            runCatching { rollbackDir.deleteRecursively() }
            inspection.dispose()
        }
    }

    private fun rewriteSignaturePaths(dbFile: File, targetSigDir: File) {
        val db = SQLiteDatabase.openDatabase(
            dbFile.absolutePath,
            null,
            SQLiteDatabase.OPEN_READWRITE,
        )
        try {
            val tables = mutableSetOf<String>()
            db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                while (c.moveToNext()) tables.add(c.getString(0))
            }
            if ("session_participants" in tables) {
                rewriteTableSignatureColumn(db, "session_participants", targetSigDir)
            }
            if ("training_records" in tables) {
                rewriteTableSignatureColumn(db, "training_records", targetSigDir)
            }
        } finally {
            db.close()
        }
    }

    private fun rewriteTableSignatureColumn(
        db: SQLiteDatabase,
        tableName: String,
        targetSigDir: File,
    ) {
        val updates = mutableListOf<Pair<Long, String>>()
        db.rawQuery("SELECT id, signaturePath FROM $tableName WHERE signaturePath != ''", null).use { c ->
            while (c.moveToNext()) {
                val rowId = c.getLong(0)
                val oldPath = c.getString(1) ?: ""
                val baseName = oldPath.substringAfterLast('/').substringAfterLast('\\')
                if (baseName.isNotBlank()) {
                    val remapped = File(targetSigDir, baseName).absolutePath
                    if (remapped != oldPath) updates.add(rowId to remapped)
                }
            }
        }
        if (updates.isNotEmpty()) {
            db.beginTransaction()
            try {
                updates.forEach { (id, newPath) ->
                    db.execSQL(
                        "UPDATE $tableName SET signaturePath = ? WHERE id = ?",
                        arrayOf<Any>(newPath, id),
                    )
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    private fun readDatabaseAndSigCounts(dbSnapshot: File, sigDir: File): BackupVerificationSummary {
        val db = SQLiteDatabase.openDatabase(
            dbSnapshot.absolutePath,
            null,
            SQLiteDatabase.OPEN_READONLY,
        )
        try {
            val workers = queryCount(db, "SELECT COUNT(*) FROM workers")
            val sessions = queryCount(db, "SELECT COUNT(*) FROM training_sessions")
            val participants = queryCount(db, "SELECT COUNT(*) FROM session_participants")
            val sigs = sigDir.listFiles()?.count { it.isFile && it.name.endsWith(".png") } ?: 0
            return BackupVerificationSummary(workers, sessions, participants, sigs)
        } finally {
            db.close()
        }
    }

    private fun queryCount(db: SQLiteDatabase, sql: String): Int =
        db.rawQuery(sql, null).use { c ->
            if (c.moveToFirst()) c.getInt(0) else 0
        }

    private fun deleteUriSafely(context: Context, uri: Uri) {
        runCatching {
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
    }
}
