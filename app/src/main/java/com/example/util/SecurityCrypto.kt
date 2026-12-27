package com.example.util

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object SecurityCrypto {
    private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_ITERATIONS = 100_000
    private const val BACKUP_PBKDF2_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private const val LEGACY_PIN_SALT = "obra_segura_local_v1"
    private const val RECOVERY_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    private val secureRandom = SecureRandom()

    fun generateSaltBase64(): String {
        val salt = ByteArray(SALT_BYTES)
        secureRandom.nextBytes(salt)
        return Base64.encodeToString(salt, Base64.NO_WRAP)
    }

    fun generateRecoveryCode(): String = buildString {
        repeat(8) { index ->
            if (index == 4) append('-')
            append(RECOVERY_ALPHABET[secureRandom.nextInt(RECOVERY_ALPHABET.length)])
        }
    }

    fun normalizeRecoveryCode(code: String): String =
        code.uppercase().filter { it.isLetterOrDigit() }

    fun hashSecretPbkdf2(secret: String, saltBase64: String, iterations: Int = PBKDF2_ITERATIONS): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val keyBytes = deriveKeyBytes(secret.toCharArray(), salt, iterations)
        return Base64.encodeToString(keyBytes, Base64.NO_WRAP)
    }

    fun verifySecretPbkdf2(secret: String, saltBase64: String, expectedHashBase64: String): Boolean {
        if (saltBase64.isBlank() || expectedHashBase64.isBlank()) return false
        val actual = Base64.decode(hashSecretPbkdf2(secret, saltBase64), Base64.NO_WRAP)
        val expected = Base64.decode(expectedHashBase64, Base64.NO_WRAP)
        return MessageDigest.isEqual(actual, expected)
    }

    fun hashLegacyPinSha256(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$LEGACY_PIN_SALT:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun computeLockoutDurationMillis(failedAttempts: Int): Long {
        if (failedAttempts < 5) return 0L
        val exponent = (failedAttempts - 5).coerceAtMost(7)
        val seconds = 30L shl exponent // 30s, 60s, 120s, 240s, ... capped at 1h
        return (seconds.coerceAtMost(3600L)) * 1000L
    }

    private fun deriveKeyBytes(password: CharArray, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password, salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(PBKDF2_ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            password.fill('\u0000')
        }
    }

    private val BACKUP_MAGIC = "OBRASEG1".toByteArray(Charsets.US_ASCII)

    fun encryptBackupBytes(plainZip: ByteArray, password: String): ByteArray {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val keyBytes = deriveKeyBytes(password.toCharArray(), salt, BACKUP_PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.ENCRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, iv),
        )
        val cipherText = cipher.doFinal(plainZip)
        return ByteArray(BACKUP_MAGIC.size + 1 + salt.size + iv.size + cipherText.size).also { out ->
            var pos = 0
            BACKUP_MAGIC.copyInto(out, pos); pos += BACKUP_MAGIC.size
            out[pos++] = 1 // format version
            salt.copyInto(out, pos); pos += salt.size
            iv.copyInto(out, pos); pos += iv.size
            cipherText.copyInto(out, pos)
        }
    }

    fun decryptBackupBytes(encrypted: ByteArray, password: String): ByteArray {
        val headerSize = BACKUP_MAGIC.size + 1 + SALT_BYTES + GCM_IV_BYTES
        require(encrypted.size > headerSize + 16) { "Invalid backup file size" }
        val magic = encrypted.copyOfRange(0, BACKUP_MAGIC.size)
        require(magic.contentEquals(BACKUP_MAGIC)) { "Invalid backup header" }
        val formatVersion = encrypted[BACKUP_MAGIC.size].toInt()
        require(formatVersion == 1) { "Unsupported backup format version" }
        var pos = BACKUP_MAGIC.size + 1
        val salt = encrypted.copyOfRange(pos, pos + SALT_BYTES); pos += SALT_BYTES
        val iv = encrypted.copyOfRange(pos, pos + GCM_IV_BYTES); pos += GCM_IV_BYTES
        val cipherText = encrypted.copyOfRange(pos, encrypted.size)
        val keyBytes = deriveKeyBytes(password.toCharArray(), salt, BACKUP_PBKDF2_ITERATIONS)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(
            Cipher.DECRYPT_MODE,
            SecretKeySpec(keyBytes, "AES"),
            GCMParameterSpec(GCM_TAG_BITS, iv),
        )
        return cipher.doFinal(cipherText)
    }
}
