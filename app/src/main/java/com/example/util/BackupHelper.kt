package com.example.util

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import com.example.data.local.ObraSeguraDatabase
import com.example.data.model.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class BackupLimitExceededException(message: String) : IllegalStateException(message)

class InsufficientStorageException(message: String) : IllegalStateException(message)

class RestoreRollbackException(
    val verified: Boolean,
    val liveFilesModified: Boolean,
    cause: Throwable,
) : IllegalStateException(cause.message ?: "Restore failed", cause)

class RestorePreWriteException(
    val roomClosed: Boolean,
    cause: Throwable,
) : IllegalStateException(cause.message ?: "Restore failed before modifying files", cause)

data class RestoredAppSettings(
    val companyName: String?,
    val supervisorName: String?,
    val languageCode: String?,
    val fontSizeKey: String?,
    val reminderDays: Int?,
    val autoReadEnabled: Boolean?,
)

data class BackupVerificationSummary(
    val workerCount: Int,
    val sessionCount: Int,
    val participantCount: Int,
    val signatureCount: Int,
    val hasSettings: Boolean = false,
)

data class BackupInspection(
    val stageDir: File,
    val dbVersion: Int,
    val workerCount: Int,
    val sessionCount: Int,
    val participantCount: Int,
    val signatureCount: Int,
    val restoredSettings: RestoredAppSettings? = null,
) {
    fun dispose() {
        runCatching { stageDir.deleteRecursively() }
    }
}

data class RestoreCommitResult(
    val restoredSettings: RestoredAppSettings?,
)

private data class RollbackManifest(
    val hasDb: Boolean,
    val dbSize: Long,
    val walSize: Long,
    val shmSize: Long,
    val signatures: Map<String, Long>,
) {
    fun toJson(): String = JSONObject().apply {
        put("hasDb", hasDb)
        put("dbSize", dbSize)
        put("walSize", walSize)
        put("shmSize", shmSize)
        put(
            "signatures",
            JSONObject().apply {
                signatures.forEach { (name, size) -> put(name, size) }
            },
        )
    }.toString()

    companion object {
        fun fromJson(json: String): RollbackManifest {
            val obj = JSONObject(json)
            val sigObj = obj.optJSONObject("signatures") ?: JSONObject()
            val sigs = mutableMapOf<String, Long>()
            val keys = sigObj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                sigs[k] = sigObj.getLong(k)
            }
            return RollbackManifest(
                hasDb = obj.optBoolean("hasDb", false),
                dbSize = obj.optLong("dbSize", -1L),
                walSize = obj.optLong("walSize", -1L),
                shmSize = obj.optLong("shmSize", -1L),
                signatures = sigs,
            )
        }
    }
}

object BackupHelper {
    private const val DB_ENTRY = "db/obra_segura.db"
    private const val SETTINGS_ENTRY = "settings/app_settings.json"
    private const val SIG_PREFIX = "signatures/"
    private const val SQLITE_MAGIC = "SQLite format 3"
    private const val MIN_DB_VERSION = 1
    private const val MAX_DB_VERSION = 3
    private const val ROLLBACK_MARKER_FILE = "pending_restore_rollback.txt"
    private const val ROLLBACK_MANIFEST_FILE = "rollback_manifest.json"
    private const val SAFETY_MARGIN_BYTES = 10L * 1024L * 1024L // 10 MB

    const val MIN_CREATE_PASSWORD_LENGTH = 8
    const val MIN_RESTORE_PASSWORD_LENGTH = 6

    // Generous limits allowing thousands of PNG signatures while blocking zip bombs
    const val MAX_ZIP_ENTRIES = 10_000
    const val MAX_ENTRY_UNCOMPRESSED_BYTES = 100L * 1024L * 1024L // 100 MB
    const val MAX_TOTAL_UNCOMPRESSED_BYTES = 500L * 1024L * 1024L // 500 MB

    /**
     * Checks whether a destination URI already contains non-empty data.
     * Pre-existing non-empty files must NEVER be deleted on cancel or failure before writing.
     */
    fun uriHasExistingContent(context: Context, uri: Uri): Boolean {
        return runCatching {
            if (uri.scheme == "file") {
                val f = uri.path?.let { File(it) } ?: return false
                return f.exists() && f.length() > 0L
            }
            // Try OpenableColumns.SIZE first
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val idx = c.getColumnIndex(OpenableColumns.SIZE)
                    if (idx >= 0 && !c.isNull(idx)) {
                        return c.getLong(idx) > 0L
                    }
                }
            }
            // Fallback to AssetFileDescriptor statLength
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length >= 0L) return afd.length > 0L
            }
            // Last resort: peek 1 byte
            context.contentResolver.openInputStream(uri)?.use { input ->
                input.read() >= 0
            } ?: false
        }.getOrDefault(false)
    }

    /**
     * Builds and verifies the encrypted backup completely in cacheDir FIRST.
     * Only AFTER decryption, integrity_check, and count comparison succeed is the file
     * copied to destUri. Never deletes a pre-existing non-empty destUri on failure.
     */
    suspend fun createEncryptedBackup(
        context: Context,
        destUri: Uri,
        password: String,
        settings: AppSettings? = null,
        deleteDestOnFailure: Boolean = false,
    ): Result<BackupVerificationSummary> = withContext(Dispatchers.IO) {
        val tempSnapshot = File(context.cacheDir, "backup_snapshot_${UUID.randomUUID()}.db")
        val tempEncrypted = File(context.cacheDir, "backup_verified_${UUID.randomUUID()}.obraseg")
        try {
            require(password.length >= MIN_CREATE_PASSWORD_LENGTH) {
                "Password must be at least $MIN_CREATE_PASSWORD_LENGTH characters"
            }
            val db = ObraSeguraDatabase.getInstance(context)
            val dbFile = context.getDatabasePath(ObraSeguraDatabase.DATABASE_NAME)
            val sigDir = File(context.filesDir, "signatures")

            // 1. Snapshot live DB reliably (handles active WAL mode cleanly)
            snapshotDatabaseSafely(db, dbFile, tempSnapshot)
            val expectedCounts = readDatabaseAndSigCounts(tempSnapshot, sigDir)

            // 2. Build encrypted archive in cacheDir first
            val settingsJson = settings?.let { buildNonSensitiveSettingsJson(it) }
            val zipBytes = buildBackupZip(tempSnapshot, sigDir, settingsJson)
            val encrypted = SecurityCrypto.encryptBackupBytes(zipBytes, password)
            tempEncrypted.writeBytes(encrypted)

            // 3. Verify the cacheDir archive BEFORE touching destUri
            val inspection = inspectBackupBytes(context, tempEncrypted.readBytes(), password)
            val summary = try {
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
                BackupVerificationSummary(
                    workerCount = inspection.workerCount,
                    sessionCount = inspection.sessionCount,
                    participantCount = inspection.participantCount,
                    signatureCount = inspection.signatureCount,
                    hasSettings = inspection.restoredSettings != null,
                )
            } finally {
                inspection.dispose()
            }

            // 4. Only after verification passes, copy verified file to destUri
            context.contentResolver.openOutputStream(destUri, "wt")?.use { out ->
                FileInputStream(tempEncrypted).use { input ->
                    input.copyTo(out)
                }
                out.flush()
            } ?: error("Cannot open output stream")

            // Confirm copied bytes match exact expected length
            val copiedLength = context.contentResolver.openInputStream(destUri)?.use { input ->
                var total = 0L
                val buf = ByteArray(8192)
                while (true) {
                    val r = input.read(buf)
                    if (r <= 0) break
                    total += r
                }
                total
            } ?: error("Cannot verify copied backup destination")
            check(copiedLength == tempEncrypted.length()) {
                "Copied backup size mismatch ($copiedLength != ${tempEncrypted.length()})"
            }

            Result.success(summary)
        } catch (err: Throwable) {
            if (deleteDestOnFailure) {
                deleteUriSafely(context, destUri)
            }
            Result.failure(err)
        } finally {
            runCatching { tempSnapshot.delete() }
            runCatching { tempEncrypted.delete() }
        }
    }

    /**
     * Internal test-friendly overload accepting arbitrary RoomDatabase, DB file, sigDir, and dest File.
     * Also verifies inside cacheDir before copying to destFile.
     */
    internal fun createEncryptedBackupToFile(
        context: Context,
        roomDb: ObraSeguraDatabase,
        dbFile: File,
        sigDir: File,
        destFile: File,
        password: String,
        settings: AppSettings? = null,
        minPasswordLength: Int = MIN_CREATE_PASSWORD_LENGTH,
    ): Result<BackupVerificationSummary> {
        val tempSnapshot = File(context.cacheDir, "backup_snapshot_${UUID.randomUUID()}.db")
        val tempEncrypted = File(context.cacheDir, "backup_verified_${UUID.randomUUID()}.obraseg")
        val destExistedWithContent = destFile.exists() && destFile.length() > 0L
        return try {
            require(password.length >= minPasswordLength) {
                "Password must be at least $minPasswordLength characters"
            }
            snapshotDatabaseSafely(roomDb, dbFile, tempSnapshot)
            val expectedCounts = readDatabaseAndSigCounts(tempSnapshot, sigDir)
            val settingsJson = settings?.let { buildNonSensitiveSettingsJson(it) }
            val zipBytes = buildBackupZip(tempSnapshot, sigDir, settingsJson)
            val encrypted = SecurityCrypto.encryptBackupBytes(zipBytes, password)
            tempEncrypted.writeBytes(encrypted)

            val inspection = inspectBackupBytes(context, tempEncrypted.readBytes(), password)
            val summary = try {
                check(inspection.workerCount == expectedCounts.workerCount) { "Worker count mismatch" }
                check(inspection.sessionCount == expectedCounts.sessionCount) { "Session count mismatch" }
                check(inspection.participantCount == expectedCounts.participantCount) { "Participant count mismatch" }
                check(inspection.signatureCount == expectedCounts.signatureCount) { "Signature count mismatch" }
                BackupVerificationSummary(
                    workerCount = inspection.workerCount,
                    sessionCount = inspection.sessionCount,
                    participantCount = inspection.participantCount,
                    signatureCount = inspection.signatureCount,
                    hasSettings = inspection.restoredSettings != null,
                )
            } finally {
                inspection.dispose()
            }

            destFile.parentFile?.mkdirs()
            tempEncrypted.copyTo(destFile, overwrite = true)
            check(destFile.length() == tempEncrypted.length()) { "Copied backup size mismatch" }
            Result.success(summary)
        } catch (err: Throwable) {
            if (!destExistedWithContent) {
                runCatching { destFile.delete() }
            }
            Result.failure(err)
        } finally {
            runCatching { tempSnapshot.delete() }
            runCatching { tempEncrypted.delete() }
        }
    }

    /**
     * Serializes strictly non-sensitive app preferences (never PIN, recovery code, or crypto keys).
     */
    private fun buildNonSensitiveSettingsJson(settings: AppSettings): String =
        JSONObject().apply {
            put("companyName", settings.companyName)
            put("supervisorName", settings.supervisorName)
            put("languageCode", if (settings.languageCode == "en") "en" else "es")
            put("fontSize", settings.fontSize.key)
            put("reminderDays", settings.reminderDays)
            put("autoReadEnabled", settings.autoReadEnabled)
        }.toString()

    private fun parseNonSensitiveSettingsJson(json: String): RestoredAppSettings? =
        runCatching {
            val obj = JSONObject(json)
            RestoredAppSettings(
                companyName = obj.optString("companyName").takeIf { it.isNotBlank() },
                supervisorName = if (obj.has("supervisorName")) obj.optString("supervisorName") else null,
                languageCode = obj.optString("languageCode").takeIf { it == "es" || it == "en" },
                fontSizeKey = obj.optString("fontSize").takeIf { it.isNotBlank() },
                reminderDays = if (obj.has("reminderDays")) obj.optInt("reminderDays", 0) else null,
                autoReadEnabled = if (obj.has("autoReadEnabled")) obj.optBoolean("autoReadEnabled", false) else null,
            )
        }.getOrNull()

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
        val vacuumSucceeded = runCatching {
            val escaped = tempSnapshot.absolutePath.replace("'", "''")
            supportDb.execSQL("VACUUM INTO '$escaped'")
            tempSnapshot.exists() && tempSnapshot.length() > 100L
        }.getOrDefault(false)

        if (vacuumSucceeded) return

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

    private fun buildBackupZip(
        dbSnapshot: File,
        sigDir: File,
        settingsJson: String? = null,
    ): ByteArray =
        ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry(DB_ENTRY))
                FileInputStream(dbSnapshot).use { it.copyTo(zos) }
                zos.closeEntry()

                if (!settingsJson.isNullOrBlank()) {
                    zos.putNextEntry(ZipEntry(SETTINGS_ENTRY))
                    zos.write(settingsJson.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                }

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
        maxEntries: Int = MAX_ZIP_ENTRIES,
        maxEntryBytes: Long = MAX_ENTRY_UNCOMPRESSED_BYTES,
        maxTotalBytes: Long = MAX_TOTAL_UNCOMPRESSED_BYTES,
    ): BackupInspection {
        val plainZip = SecurityCrypto.decryptBackupBytes(encrypted, password)
        val stageDir = File(context.cacheDir, "restore_stage_${UUID.randomUUID()}").apply { mkdirs() }
        val stagedDb = File(stageDir, "obra_segura.db")
        val stagedSigDir = File(stageDir, "signatures").apply { mkdirs() }
        val canonicalStage = stageDir.canonicalPath
        var extractedDb = false
        var sigCount = 0
        var entryCount = 0
        var totalBytesRead = 0L
        var restoredSettings: RestoredAppSettings? = null

        try {
            ZipInputStream(ByteArrayInputStream(plainZip)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    entryCount++
                    if (entryCount > maxEntries) {
                        throw BackupLimitExceededException("Backup has too many entries (>$maxEntries)")
                    }
                    val name = entry.name
                    if (name.contains("..") || name.startsWith("/") || name.startsWith("\\")) {
                        error("Unsafe archive entry: $name")
                    }
                    when {
                        name == DB_ENTRY -> {
                            totalBytesRead += copyBounded(
                                input = zis,
                                output = FileOutputStream(stagedDb),
                                maxEntryBytes = maxEntryBytes,
                                currentTotalBytes = totalBytesRead,
                                maxTotalBytes = maxTotalBytes,
                            )
                            val canonicalDb = stagedDb.canonicalPath
                            check(canonicalDb.startsWith(canonicalStage + File.separator)) { "Unsafe DB entry" }
                            extractedDb = true
                        }
                        name == SETTINGS_ENTRY && !entry.isDirectory -> {
                            val settingsOut = ByteArrayOutputStream()
                            totalBytesRead += copyBounded(
                                input = zis,
                                output = settingsOut,
                                maxEntryBytes = minOf(maxEntryBytes, 1024L * 1024L),
                                currentTotalBytes = totalBytesRead,
                                maxTotalBytes = maxTotalBytes,
                            )
                            restoredSettings = parseNonSensitiveSettingsJson(
                                settingsOut.toString(Charsets.UTF_8.name()),
                            )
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
                            totalBytesRead += copyBounded(
                                input = zis,
                                output = FileOutputStream(target),
                                maxEntryBytes = maxEntryBytes,
                                currentTotalBytes = totalBytesRead,
                                maxTotalBytes = maxTotalBytes,
                            )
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

            val header = ByteArray(15)
            FileInputStream(stagedDb).use { it.read(header) }
            require(String(header, Charsets.US_ASCII) == SQLITE_MAGIC) {
                "Invalid SQLite database header"
            }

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
                        "Missing v2/v3 training tables"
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
                    restoredSettings = restoredSettings,
                )
            } finally {
                checkDb.close()
            }
        } catch (err: Throwable) {
            runCatching { stageDir.deleteRecursively() }
            throw err
        }
    }

    private fun copyBounded(
        input: InputStream,
        output: OutputStream,
        maxEntryBytes: Long,
        currentTotalBytes: Long,
        maxTotalBytes: Long,
    ): Long {
        val buffer = ByteArray(8192)
        var entryRead = 0L
        output.use { out ->
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                entryRead += read
                if (entryRead > maxEntryBytes) {
                    throw BackupLimitExceededException("Backup entry exceeds limit ($maxEntryBytes bytes)")
                }
                if (currentTotalBytes + entryRead > maxTotalBytes) {
                    throw BackupLimitExceededException("Backup exceeds total uncompressed limit ($maxTotalBytes bytes)")
                }
                out.write(buffer, 0, read)
            }
        }
        return entryRead
    }

    private fun calculateDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun collectSignatureSizes(sigDir: File): Map<String, Long> {
        if (!sigDir.exists()) return emptyMap()
        return sigDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedBy { it.name }
            ?.associate { it.name to it.length() }
            .orEmpty()
    }

    private fun verifyDirectoryMatchesManifest(
        dbFile: File,
        walFile: File,
        shmFile: File,
        sigDir: File,
        manifest: RollbackManifest,
    ): Boolean {
        if (manifest.hasDb) {
            if (!dbFile.exists() || dbFile.length() != manifest.dbSize) return false
            if (!verifySqliteIntegrity(dbFile)) return false
        }
        if (manifest.walSize >= 0L) {
            if (!walFile.exists() || walFile.length() != manifest.walSize) return false
        }
        if (manifest.shmSize >= 0L) {
            if (!shmFile.exists() || shmFile.length() != manifest.shmSize) return false
        }
        val actualSigs = collectSignatureSizes(sigDir)
        if (actualSigs.size != manifest.signatures.size) return false
        return manifest.signatures.all { (name, expectedSize) ->
            actualSigs[name] == expectedSize
        }
    }

    /**
     * Atomically replaces live DB and signatures from a staged BackupInspection.
     * - Checks free disk space for BOTH rollback copy and new restored data with safety margin first.
     * - Verifies the entire rollback copy (DB integrity, signature count, and exact file sizes)
     *   BEFORE modifying live files.
     * - Tracks liveFilesModified so pre-replace failures never overwrite live files from rollbackDir.
     * - On rollback recovery, verifies BOTH DB integrity AND every signature file size/count.
     */
    suspend fun commitStagedRestore(
        context: Context,
        inspection: BackupInspection,
        databaseName: String = ObraSeguraDatabase.DATABASE_NAME,
        targetSigDir: File = File(context.filesDir, "signatures"),
        closeRoom: () -> Unit = { ObraSeguraDatabase.closeInstance() },
        availableBytesProvider: (File) -> Long = { it.usableSpace },
        onBeforeReplaceHook: () -> Unit = {},
        onBeforeVerifyHook: () -> Unit = {},
    ): Result<RestoreCommitResult> = withContext(Dispatchers.IO) {
        val dbFile = context.getDatabasePath(databaseName)
        val walFile = File("${dbFile.absolutePath}-wal")
        val shmFile = File("${dbFile.absolutePath}-shm")
        val stagedDb = File(inspection.stageDir, "obra_segura.db")
        val stagedSigDir = File(inspection.stageDir, "signatures")
        val markerFile = File(context.filesDir, ROLLBACK_MARKER_FILE)

        // 0. Check free space for BOTH rollback copy + new restored data + margin BEFORE touching anything
        val rollbackRequired = calculateDirectorySize(dbFile) +
            calculateDirectorySize(walFile) +
            calculateDirectorySize(shmFile) +
            calculateDirectorySize(targetSigDir)
        val newRestoreRequired = calculateDirectorySize(stagedDb) +
            calculateDirectorySize(stagedSigDir)
        val requiredTotal = ((rollbackRequired + newRestoreRequired) * 1.25).toLong() + SAFETY_MARGIN_BYTES
        val availableBytes = runCatching { availableBytesProvider(context.filesDir) }.getOrDefault(0L)
        if (availableBytes < requiredTotal) {
            inspection.dispose()
            return@withContext Result.failure(
                InsufficientStorageException(
                    "Need $requiredTotal bytes free to safely restore, only $availableBytes available",
                ),
            )
        }

        val rollbackDir = File(context.filesDir, "rollback_${UUID.randomUUID()}").apply { mkdirs() }
        var roomClosed = false
        var liveFilesModified = false
        var safeToDeleteRollback = false

        try {
            check(stagedDb.exists()) { "Staged backup database no longer exists" }

            // 1. Close Room first so WAL checkpoint/removal finishes, THEN capture live manifest
            val stagedSigManifest = collectSignatureSizes(stagedSigDir)
            roomClosed = true
            closeRoom()

            val liveManifest = RollbackManifest(
                hasDb = dbFile.exists(),
                dbSize = if (dbFile.exists()) dbFile.length() else -1L,
                walSize = if (walFile.exists()) walFile.length() else -1L,
                shmSize = if (shmFile.exists()) shmFile.length() else -1L,
                signatures = collectSignatureSizes(targetSigDir),
            )

            val rollbackDb = File(rollbackDir, "obra_segura.db")
            val rollbackWal = File(rollbackDir, "obra_segura.db-wal")
            val rollbackShm = File(rollbackDir, "obra_segura.db-shm")
            val rollbackSig = File(rollbackDir, "signatures")

            if (dbFile.exists()) dbFile.copyTo(rollbackDb, overwrite = true)
            if (walFile.exists()) walFile.copyTo(rollbackWal, overwrite = true)
            if (shmFile.exists()) shmFile.copyTo(rollbackShm, overwrite = true)
            if (targetSigDir.exists()) targetSigDir.copyRecursively(rollbackSig, overwrite = true)

            // 2. Verify ENTIRE rollback copy (DB integrity, signature count, exact file sizes) BEFORE modifying live data
            check(
                verifyDirectoryMatchesManifest(
                    dbFile = rollbackDb,
                    walFile = rollbackWal,
                    shmFile = rollbackShm,
                    sigDir = rollbackSig,
                    manifest = liveManifest,
                ),
            ) { "Rollback copy failed full verification before restore" }

            File(rollbackDir, ROLLBACK_MANIFEST_FILE).writeText(liveManifest.toJson(), Charsets.UTF_8)

            // Write persistent marker BEFORE modifying live files (covers crash mid-restore)
            JSONObject().apply {
                put("rollbackDirName", rollbackDir.name)
                put("databaseName", databaseName)
                put("targetSigPath", targetSigDir.absolutePath)
            }.let { markerFile.writeText(it.toString(), Charsets.UTF_8) }

            // Optional test hook before modifying live files
            onBeforeReplaceHook()

            // 3. Mark live files as modified and replace DB + signatures from stageDir
            liveFilesModified = true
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

            // 4. Rewrite signaturePath values to point to THIS phone's signatures directory
            rewriteSignaturePaths(dbFile, targetSigDir)

            // Optional test hook to inject failure after Room closed & live files modified
            onBeforeVerifyHook()

            // 5. Verify integrity of restored DB AND every restored signature file size/count
            check(verifySqliteIntegrity(dbFile)) { "Restored database failed integrity check" }
            val actualRestoredSigs = collectSignatureSizes(targetSigDir)
            check(actualRestoredSigs == stagedSigManifest) {
                "Restored signatures did not match staged backup"
            }

            // 6. Remove any unfinished session draft so old talk is never kept after restore
            runCatching { File(context.filesDir, "active_session_draft.json").delete() }

            safeToDeleteRollback = true
            Result.success(RestoreCommitResult(restoredSettings = inspection.restoredSettings))
        } catch (err: Throwable) {
            if (!liveFilesModified) {
                // Live files were never touched — do NOT overwrite them from rollbackDir!
                safeToDeleteRollback = true
                Result.failure(
                    if (roomClosed) RestorePreWriteException(roomClosed = true, cause = err)
                    else err,
                )
            } else {
                val recoveredAndVerified = restoreFromRollbackDir(rollbackDir, dbFile, walFile, shmFile, targetSigDir)
                if (recoveredAndVerified) {
                    safeToDeleteRollback = true
                }
                Result.failure(
                    RestoreRollbackException(
                        verified = recoveredAndVerified,
                        liveFilesModified = true,
                        cause = err,
                    ),
                )
            }
        } finally {
            if (safeToDeleteRollback) {
                runCatching { markerFile.delete() }
                runCatching { rollbackDir.deleteRecursively() }
            }
            inspection.dispose()
        }
    }

    /**
     * Finishes recovering a previous interrupted restore on app startup before Room opens.
     * Never deletes rollbackDir unless BOTH recovered database AND signatures pass verification.
     */
    fun recoverIncompleteRestoreIfNeeded(context: Context): Boolean {
        val markerFile = File(context.filesDir, ROLLBACK_MARKER_FILE)
        if (!markerFile.exists()) return false
        return runCatching {
            val obj = JSONObject(markerFile.readText(Charsets.UTF_8))
            val dirName = obj.getString("rollbackDirName")
            val databaseName = obj.optString("databaseName", ObraSeguraDatabase.DATABASE_NAME)
            val targetSigPath = obj.optString("targetSigPath", File(context.filesDir, "signatures").absolutePath)
            val rollbackDir = File(context.filesDir, dirName)
            if (!rollbackDir.exists()) {
                markerFile.delete()
                return false
            }
            val dbFile = context.getDatabasePath(databaseName)
            val walFile = File("${dbFile.absolutePath}-wal")
            val shmFile = File("${dbFile.absolutePath}-shm")
            val targetSigDir = File(targetSigPath)
            val recovered = restoreFromRollbackDir(rollbackDir, dbFile, walFile, shmFile, targetSigDir)
            if (recovered) {
                markerFile.delete()
                rollbackDir.deleteRecursively()
            }
            recovered
        }.getOrDefault(false)
    }

    private fun restoreFromRollbackDir(
        rollbackDir: File,
        dbFile: File,
        walFile: File,
        shmFile: File,
        targetSigDir: File,
    ): Boolean = runCatching {
        val rollbackDb = File(rollbackDir, "obra_segura.db")
        val rollbackWal = File(rollbackDir, "obra_segura.db-wal")
        val rollbackShm = File(rollbackDir, "obra_segura.db-shm")
        val rollbackSig = File(rollbackDir, "signatures")
        val manifestFile = File(rollbackDir, ROLLBACK_MANIFEST_FILE)
        if (!rollbackDb.exists()) return false

        val expectedManifest = if (manifestFile.exists()) {
            RollbackManifest.fromJson(manifestFile.readText(Charsets.UTF_8))
        } else {
            RollbackManifest(
                hasDb = rollbackDb.exists(),
                dbSize = if (rollbackDb.exists()) rollbackDb.length() else -1L,
                walSize = if (rollbackWal.exists()) rollbackWal.length() else -1L,
                shmSize = if (rollbackShm.exists()) rollbackShm.length() else -1L,
                signatures = collectSignatureSizes(rollbackSig),
            )
        }

        // First verify the rollback source itself hasn't been damaged
        if (!verifyDirectoryMatchesManifest(rollbackDb, rollbackWal, rollbackShm, rollbackSig, expectedManifest)) {
            return false
        }

        dbFile.parentFile?.mkdirs()
        rollbackDb.copyTo(dbFile, overwrite = true)
        if (rollbackWal.exists()) rollbackWal.copyTo(walFile, overwrite = true) else walFile.delete()
        if (rollbackShm.exists()) rollbackShm.copyTo(shmFile, overwrite = true) else shmFile.delete()
        targetSigDir.deleteRecursively()
        if (rollbackSig.exists()) {
            rollbackSig.copyRecursively(targetSigDir, overwrite = true)
        } else {
            targetSigDir.mkdirs()
        }

        // Verify BOTH database integrity AND every signature file size/count after restoring rollback
        verifyDirectoryMatchesManifest(dbFile, walFile, shmFile, targetSigDir, expectedManifest)
    }.getOrDefault(false)

    internal fun verifySqliteIntegrity(dbFile: File): Boolean {
        if (!dbFile.exists() || dbFile.length() < 100L) return false
        return runCatching {
            val verifyDb = SQLiteDatabase.openDatabase(
                dbFile.absolutePath,
                null,
                SQLiteDatabase.OPEN_READONLY,
            )
            try {
                verifyDb.rawQuery("PRAGMA integrity_check", null).use { c ->
                    c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
                }
            } finally {
                verifyDb.close()
            }
        }.getOrDefault(false)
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

    fun deleteUriSafely(context: Context, uri: Uri) {
        runCatching {
            if (uri.scheme == "file") {
                uri.path?.let { File(it).delete() }
            } else {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            }
        }
    }
}
