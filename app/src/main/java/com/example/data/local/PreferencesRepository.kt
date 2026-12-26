package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppSettings
import com.example.data.model.FontSizeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.obraSeguraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "obra_segura_prefs",
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val COMPANY_NAME = stringPreferencesKey("company_name")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val SUPERVISOR_PIN_HASH = stringPreferencesKey("supervisor_pin_hash")
    }

    val settingsFlow: Flow<AppSettings> = context.obraSeguraDataStore.data.map { prefs ->
        AppSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_DONE] ?: false,
            companyName = prefs[Keys.COMPANY_NAME] ?: "",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "es",
            fontSize = FontSizeOption.fromKey(prefs[Keys.FONT_SIZE] ?: FontSizeOption.NORMAL.key),
            supervisorPinHash = prefs[Keys.SUPERVISOR_PIN_HASH] ?: "",
            isLoaded = true,
        )
    }

    suspend fun completeOnboarding(companyName: String, languageCode: String, pin: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_DONE] = true
            prefs[Keys.COMPANY_NAME] = companyName.trim()
            prefs[Keys.LANGUAGE_CODE] = languageCode
            if (pin.length == 4 && pin.all { it.isDigit() }) {
                prefs[Keys.SUPERVISOR_PIN_HASH] = hashPin(pin)
            }
        }
    }

    suspend fun setLanguage(languageCode: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE_CODE] = if (languageCode == "en") "en" else "es"
        }
    }

    suspend fun setCompanyName(companyName: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.COMPANY_NAME] = companyName.trim()
        }
    }

    suspend fun setFontSize(fontSize: FontSizeOption) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.FONT_SIZE] = fontSize.key
        }
    }

    suspend fun setSupervisorPin(pin: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs[Keys.SUPERVISOR_PIN_HASH] = hashPin(pin)
        }
    }

    fun verifyPin(candidatePin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return true
        return hashPin(candidatePin) == storedHash
    }

    suspend fun resetAllKeepingLanguage(currentLanguage: String) {
        context.obraSeguraDataStore.edit { prefs ->
            prefs.clear()
            prefs[Keys.LANGUAGE_CODE] = currentLanguage
            prefs[Keys.ONBOARDING_DONE] = false
        }
    }

    companion object {
        private const val PIN_SALT = "obra_segura_local_v1"

        fun hashPin(pin: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest("$PIN_SALT:$pin".toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
