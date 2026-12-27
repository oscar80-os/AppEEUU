package com.example.data.model

data class LocalizedText(
    val es: String,
    val en: String,
) {
    fun get(languageCode: String): String =
        if (languageCode == "en") en.ifBlank { es } else es
}

data class LocalizedList(
    val es: List<String>,
    val en: List<String>,
) {
    fun get(languageCode: String): List<String> =
        if (languageCode == "en") en.ifEmpty { es } else es
}

data class LessonCard(
    val title: LocalizedText,
    val body: LocalizedText,
    val imageKey: String,
    val emergencyNote: LocalizedText? = null,
)

data class QuizQuestion(
    val prompt: LocalizedText,
    val options: LocalizedList,
    val correctIndex: Int,
    val explanation: LocalizedText,
)

data class Course(
    val id: String,
    val icon: String,
    val durationMinutes: Int,
    val isDraft: Boolean,
    val version: String = "",
    val reviewDate: String = "",
    val reviewerName: String = "",
    val draftNotice: LocalizedText,
    val title: LocalizedText,
    val summary: LocalizedText,
    val cards: List<LessonCard>,
    val questions: List<QuizQuestion>,
)

enum class FontSizeOption(val key: String, val multiplier: Float) {
    NORMAL("normal", 1.0f),
    LARGE("large", 1.15f),
    XLARGE("xlarge", 1.30f);

    companion object {
        fun fromKey(key: String): FontSizeOption =
            entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

enum class ParticipantStatus(val dbValue: String) {
    PASSED("PASSED"),
    FAILED("FAILED"),
    ATTENDED_ONLY("ATTENDED_ONLY");

    companion object {
        fun fromDb(value: String): ParticipantStatus =
            entries.firstOrNull { it.dbValue == value } ?: ATTENDED_ONLY
    }
}

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val companyName: String = "",
    val supervisorName: String = "",
    val languageCode: String = "es",
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
    val supervisorPinHash: String = "",
    val supervisorPinSalt: String = "",
    val pinVersion: Int = 2, // 1 = legacy 4-digit SHA-256, 2 = 6-digit PBKDF2
    val pinFailedAttempts: Int = 0,
    val pinLockoutUntilMillis: Long = 0L,
    val recoveryCodeHash: String = "",
    val recoveryCodeSalt: String = "",
    val lastBackupAtMillis: Long = 0L,
    val firstSetupAtMillis: Long = 0L,
    val reminderDays: Int = 0, // 0 = off, optional reminder interval in days
    val autoReadEnabled: Boolean = false,
    val isLoaded: Boolean = false,
) {
    val hasLegacyPin: Boolean get() = supervisorPinHash.isNotBlank() && pinVersion < 2
    val needsBackupReminder: Boolean
        get() {
            if (!onboardingCompleted) return false
            val base = if (lastBackupAtMillis > 0L) lastBackupAtMillis else firstSetupAtMillis
            if (base == 0L) return false
            val thirtyDays = 30L * 24 * 60 * 60 * 1000
            return (System.currentTimeMillis() - base) >= thirtyDays
        }
}
