package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.FontSizeOption
import com.example.util.SecurityCrypto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

private val Context.obraSeguraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "obra_segura_prefs",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val COMPANY_NAME = stringPreferencesKey("company_name")
        val SUPERVISOR_NAME = stringPreferencesKey("supervisor_name")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val SUPERVISOR_PIN_HASH = stringPreferencesKey("supervisor_pin_hash")
        val SUPERVISOR_PIN_SALT = stringPreferencesKey("supervisor_pin_salt")
        val PIN_VERSION = intPreferencesKey("pin_version")
        val PIN_FAILED_ATTEMPTS = intPreferencesKey("pin_failed_attempts")
        val PIN_LOCKOUT_UNTIL = longPreferencesKey("pin_lockout_until")
        val RECOVERY_CODE_HASH = stringPreferencesKey("recovery_code_hash")
        val RECOVERY_CODE_SALT = stringPreferencesKey("recovery_code_salt")
        val LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
        val FIRST_SETUP_AT = longPreferencesKey("first_setup_at")
        val REMINDER_DAYS = intPreferencesKey("reminder_days")
        val AUTO_READ_ENABLED = booleanPreferencesKey("auto_read_enabled")
        val PENDING_CLEANUP_BACKUP_URI = stringPreferencesKey("pending_cleanup_backup_uri")
    }

    val settingsFlow: Flow<AppSettings> = context.obraSeguraDataStore.data.map { prefs ->
        val pinHash = prefs[Keys.SUPERVISOR_PIN_HASH] ?: ""
        val pinSalt = prefs[Keys.SUPERVISOR_PIN_SALT] ?: ""
        val detectedPinVersion = prefs[Keys.PIN_VERSION]
            ?: if (pinHash.isNotBlank() && pinSalt.isBlank()) 1 else 2
        AppSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            companyName = prefs[Keys.COMPANY_NAME] ?: "",
            supervisorName = prefs[Keys.SUPERVISOR_NAME] ?: "",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "es",
            fontSize = FontSizeOption.fromKey(prefs[Keys.FONT_SIZE] ?: FontSizeOption.NORMAL.key),
            supervisorPinHash = pinHash,
            supervisorPinSalt = pinSalt,
            pinVersion = detectedPinVersion,
            pinFailedAttempts = prefs[Keys.PIN_FAILED_ATTEMPTS] ?: 0,
            pinLockoutUntilMillis = prefs[Keys.PIN_LOCKOUT_UNTIL] ?: 0L,
            recoveryCodeHash = prefs[Keys.RECOVERY_CODE_HASH] ?: "",
            recoveryCodeSalt = prefs[Keys.RECOVERY_CODE_SALT] ?: "",
            lastBackupAtMillis = prefs[Keys.LAST_BACKUP_AT] ?: 0L,
            firstSetupAtMillis = prefs[Keys.FIRST_SETUP_AT] ?: 0L,
            reminderDays = prefs[Keys.REMINDER_DAYS] ?: 0,
            autoReadEnabled = prefs[Keys.AUTO_READ_ENABLED] ?: false,
            isLoaded = true,
        )
    }

    suspend fun completeOnboarding(
        companyName: String,
        supervisorName: String,
        languageCode: String,
        pin: String,
    ): String {
        val pinSalt = SecurityCrypto.generateSaltBase64()
        val pinHash = SecurityCrypto.hashSecretPbkdf2(pin, pinSalt)
        val recoveryCode = SecurityCrypto.generateRecoveryCode()
        val recSalt = SecurityCrypto.generateSaltBase64()
        val recHash = SecurityCrypto.hashSecretPbkdf2(
            SecurityCrypto.normalizeRecoveryCode(recoveryCode),
            recSalt,
        )
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = true
            prefs[Keys.COMPANY_NAME] = companyName.trim()
            prefs[Keys.SUPERVISOR_NAME] = supervisorName.trim()
            prefs[Keys.LANGUAGE_CODE] = if (languageCode == "en") "en" else "es"
            prefs[Keys.SUPERVISOR_PIN_SALT] = pinSalt
            prefs[Keys.SUPERVISOR_PIN_HASH] = pinHash
            prefs[Keys.PIN_VERSION] = 2
            prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
            prefs[Keys.RECOVERY_CODE_SALT] = recSalt
            prefs[Keys.RECOVERY_CODE_HASH] = recHash
            if (prefs[Keys.FIRST_SETUP_AT] == null) {
                prefs[Keys.FIRST_SETUP_AT] = System.currentTimeMillis()
            }
        }
        return recoveryCode
    }

    suspend fun updateSupervisorPinWithRecovery(newPin: String): String {
        val pinSalt = SecurityCrypto.generateSaltBase64()
        val pinHash = SecurityCrypto.hashSecretPbkdf2(newPin, pinSalt)
        val recoveryCode = SecurityCrypto.generateRecoveryCode()
        val recSalt = SecurityCrypto.generateSaltBase64()
        val recHash = SecurityCrypto.hashSecretPbkdf2(
            SecurityCrypto.normalizeRecoveryCode(recoveryCode),
            recSalt,
        )
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.SUPERVISOR_PIN_SALT] = pinSalt
            prefs[Keys.SUPERVISOR_PIN_HASH] = pinHash
            prefs[Keys.PIN_VERSION] = 2
            prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
            prefs[Keys.RECOVERY_CODE_SALT] = recSalt
            prefs[Keys.RECOVERY_CODE_HASH] = recHash
        }
        return recoveryCode
    }

    suspend fun verifyPin(candidatePin: String, settings: AppSettings): Boolean =
        withContext(Dispatchers.Default) {
            if (settings.supervisorPinHash.isBlank()) return@withContext true
            if (settings.pinVersion < 2 || settings.supervisorPinSalt.isBlank()) {
                SecurityCrypto.hashLegacyPinSha256(candidatePin) == settings.supervisorPinHash
            } else {
                SecurityCrypto.verifySecretPbkdf2(
                    candidatePin,
                    settings.supervisorPinSalt,
                    settings.supervisorPinHash,
                )
            }
        }

    suspend fun verifyRecoveryCode(candidate: String, settings: AppSettings): Boolean =
        withContext(Dispatchers.Default) {
            val normalized = SecurityCrypto.normalizeRecoveryCode(candidate)
            if (normalized.length < 8) return@withContext false
            SecurityCrypto.verifySecretPbkdf2(
                normalized,
                settings.recoveryCodeSalt,
                settings.recoveryCodeHash,
            )
        }

    suspend fun recordFailedPinAttempt(currentAttempts: Int): Pair<Int, Long> {
        val next = currentAttempts + 1
        val lockoutMs = SecurityCrypto.computeLockoutDurationMillis(next)
        val until = if (lockoutMs > 0L) System.currentTimeMillis() + lockoutMs else 0L
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.PIN_FAILED_ATTEMPTS] = next
            prefs[Keys.PIN_LOCKOUT_UNTIL] = until
        }
        return next to until
    }

    suspend fun clearPinFailures() {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.PIN_FAILED_ATTEMPTS] = 0
            prefs[Keys.PIN_LOCKOUT_UNTIL] = 0L
        }
    }

    suspend fun setLanguage(languageCode: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = if (languageCode == "en") "en" else "es"
        }
    }

    suspend fun setCompanyDetails(companyName: String, supervisorName: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.COMPANY_NAME] = companyName.trim()
            prefs[Keys.SUPERVISOR_NAME] = supervisorName.trim()
        }
    }

    suspend fun setFontSize(fontSize: FontSizeOption) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.FONT_SIZE] = fontSize.key
        }
    }

    suspend fun setReminderDays(days: Int) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.REMINDER_DAYS] = days.coerceAtLeast(0)
        }
    }

    suspend fun setAutoReadEnabled(enabled: Boolean) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.AUTO_READ_ENABLED] = enabled
        }
    }

    suspend fun setPendingCleanupBackupUri(uriString: String?) {
        context.obraSeguraDataStore.edit { prefs ->
            if (uriString.isNullOrBlank()) {
                prefs.remove(Keys.PENDING_CLEANUP_BACKUP_URI)
            } else {
                prefs[Keys.PENDING_CLEANUP_BACKUP_URI] = uriString
            }
        }
    }

    suspend fun getPendingCleanupBackupUri(): String? {
        var result: String? = null
        context.obraSeguraDataStore.edit { prefs ->
            result = prefs[Keys.PENDING_CLEANUP_BACKUP_URI]
        }
        return result
    }

    suspend fun applyRestoredNonSensitiveSettings(
        companyName: String?,
        supervisorName: String?,
        languageCode: String?,
        fontSizeKey: String?,
        reminderDays: Int?,
        autoReadEnabled: Boolean?,
    ) {
        context.obraSeguraDataStore.edit { prefs ->
            if (!companyName.isNullOrBlank()) prefs[Keys.COMPANY_NAME] = companyName.trim()
            if (supervisorName != null) prefs[Keys.SUPERVISOR_NAME] = supervisorName.trim()
            if (languageCode == "es" || languageCode == "en") prefs[Keys.LANGUAGE_CODE] = languageCode
            if (!fontSizeKey.isNullOrBlank()) {
                prefs[Keys.FONT_SIZE] = FontSizeOption.fromKey(fontSizeKey).key
            }
            if (reminderDays != null) prefs[Keys.REMINDER_DAYS] = reminderDays.coerceAtLeast(0)
            if (autoReadEnabled != null) prefs[Keys.AUTO_READ_ENABLED] = autoReadEnabled
        }
    }

    suspend fun markBackupCompleted(timestampMillis: Long = System.currentTimeMillis()) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.LAST_BACKUP_AT] = timestampMillis
        }
    }

    suspend fun resetAllKeepingLanguage(currentLanguage: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.LANGUAGE_CODE] = currentLanguage
            prefs[Keys.ONBOARDING_DONE] = false
        }
    }
}
