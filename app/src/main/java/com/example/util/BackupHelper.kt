package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.local.ObraSeguraDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object BackupHelper {
    private const val DB_ENTRY = "db/obra_segura.db"
    private const val SIG_PREFIX = "signatures/"
    private const val SQLITE_MAGIC = "SQLite format 3"

    suspend fun createEncryptedBackup(
        context: Context,
        destUri: Uri,
        password: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            require(password.length >= 6) { "Password must be at least 6 characters" }
            // Flush WAL cleanly into main DB file before reading
            val db = ObraSeguraDatabase.getInstance(context)
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()

            val dbFile = context.getDatabasePath(ObraSeguraDatabase.DATABASE_NAME)
            require(dbFile.exists()) { "Database file not found" }

            val zipBytes = ByteArrayOutputStream().use { baos ->
                ZipOutputStream(baos).use { zos ->
                    zos.putNextEntry(ZipEntry(DB_ENTRY))
                    FileInputStream(dbFile).use { it.copyTo(zos) }
                    zos.closeEntry()

                    val sigDir = File(context.filesDir, "signatures")
                    if (sigDir.exists()) {
                        sigDir.listFiles()?.filter { it.isFile && it.name.endsWith(".png") }?.forEach { sig ->
                            zos.putNextEntry(ZipEntry("$SIG_PREFIX${sig.name}"))
                            FileInputStream(sig).use { it.copyTo(zos) }
                            zos.closeEntry()
                        }
                    }
                }
                baos.toByteArray()
            }

            val encrypted = SecurityCrypto.encryptBackupBytes(zipBytes, password)
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                out.write(encrypted)
                out.flush()
            } ?: error("Cannot open output stream")
        }
    }

    /**
     * Validates password, AES-GCM tag, ZIP structure, and SQLite magic before restoring.
     */
    suspend fun validateBackup(
        context: Context,
        srcUri: Uri,
        password: String,
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val encrypted = context.contentResolver.openInputStream(srcUri)?.use { it.readBytes() }
                ?: error("Cannot read backup file")
            val plainZip = SecurityCrypto.decryptBackupBytes(encrypted, password)

            var hasValidDb = false
            ZipInputStream(ByteArrayInputStream(plainZip)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (entry.name.contains("..")) error("Unsafe archive entry")
                    if (entry.name == DB_ENTRY) {
                        val header = ByteArray(16)
                        val read = zis.read(header)
                        if (read >= 15 && String(header, 0, 15, Charsets.US_ASCII) == SQLITE_MAGIC) {
                            hasValidDb = true
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
            require(hasValidDb) { "Backup does not contain a valid Obra Segura database" }
            plainZip
        }
    }

    suspend fun restoreFromValidatedZip(
        context: Context,
        plainZip: ByteArray,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            ObraSeguraDatabase.closeInstance()

            val dbFile = context.getDatabasePath(ObraSeguraDatabase.DATABASE_NAME)
            File("${dbFile.absolutePath}-wal").delete()
            File("${dbFile.absolutePath}-shm").delete()
            dbFile.parentFile?.mkdirs()

            val sigDir = File(context.filesDir, "signatures")
            sigDir.deleteRecursively()
            sigDir.mkdirs()

            val canonicalSigDir = sigDir.canonicalPath

            ZipInputStream(ByteArrayInputStream(plainZip)).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    when {
                        entry.name == DB_ENTRY -> {
                            FileOutputStream(dbFile).use { out -> zis.copyTo(out) }
                        }
                        entry.name.startsWith(SIG_PREFIX) && !entry.isDirectory -> {
                            val fileName = entry.name.removePrefix(SIG_PREFIX)
                            val target = File(sigDir, fileName)
                            if (target.canonicalPath.startsWith(canonicalSigDir + File.separator)) {
                                FileOutputStream(target).use { out -> zis.copyTo(out) }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }
        }
    }
}
