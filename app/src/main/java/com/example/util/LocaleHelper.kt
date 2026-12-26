package com.example.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.AssetManager
import android.content.res.Configuration
import android.content.res.Resources
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private class LocalizedContextWrapper(
    base: Context,
    private val localizedContext: Context,
) : ContextWrapper(base) {
    override fun getResources(): Resources = localizedContext.resources
    override fun getAssets(): AssetManager = localizedContext.assets
}

object LocaleHelper {

    fun localeFor(languageCode: String): Locale =
        if (languageCode == "en") Locale.US else Locale("es", "US")

    fun createLocalizedContext(baseContext: Context, languageCode: String): Context {
        val locale = localeFor(languageCode)
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        val configContext = baseContext.createConfigurationContext(config)
        return LocalizedContextWrapper(baseContext, configContext)
    }

    fun formatDateTime(millis: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        val formatter = DateFormat.getDateTimeInstance(
            DateFormat.MEDIUM,
            DateFormat.SHORT,
            locale,
        )
        return formatter.format(Date(millis))
    }

    fun formatShortDate(millis: Long, languageCode: String): String {
        val locale = localeFor(languageCode)
        val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
        return formatter.format(Date(millis))
    }
}
