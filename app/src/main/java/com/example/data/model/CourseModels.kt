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

data class AppSettings(
    val onboardingCompleted: Boolean = false,
    val companyName: String = "",
    val languageCode: String = "es",
    val fontSize: FontSizeOption = FontSizeOption.NORMAL,
    val supervisorPinHash: String = "",
    val isLoaded: Boolean = false,
)
