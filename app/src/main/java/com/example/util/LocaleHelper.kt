package com.example.util

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private class LocalizedContextWrapper(
    base: Context,
    private val localizedContext: Context,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedContext.resources
    override fun getAssets(): AssetManager = localizedContext.assets
}

object LocaleHelper {

    fun localeFor(languageCode: String): Locale =
        if (languageCode == "en") Locale.US else Locale.Builder().setLanguage("es").setRegion("US").build()

    fun fallbackLocalesFor(languageCode: String): List<Locale> =
        if (languageCode == "en") {
            listOf(Locale.US, Locale.ENGLISH)
        } else {
            listOf(
                Locale.Builder().setLanguage("es").setRegion("US").build(),
                Locale.Builder().setLanguage("es").setRegion("MX").build(),
                Locale.Builder().setLanguage("es").setRegion("ES").build(),
                Locale.Builder().setLanguage("es").build(),
            )
        }

    fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return null
    }

    fun createLocalizedContext(baseContext: Context, languageCode: String): Context {
        val locale = localeFor(languageCode)
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        val configContext = baseContext.createConfigurationContext(config)
        return LocalizedContextWrapper(baseContext, configContext)
    }

    fun formatDateTime(millis: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        val pattern = if (languageCode == "en") "MMM d, yyyy, h:mm a" else "d MMM yyyy, h:mm a"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatTime12hWithDate(millis: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        val pattern = if (languageCode == "en") "h:mm a\nMMM d" else "h:mm a\nd MMM"
        return SimpleDateFormat(pattern, locale).apply {
            timeZone = TimeZone.getDefault()
        }.format(Date(millis))
    }

    fun formatShortDate(millis: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM, locale).apply {
            timeZone = TimeZone.getDefault()
        }
        return formatter.format(Date(millis))
    }
}
