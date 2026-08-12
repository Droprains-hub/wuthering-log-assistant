package com.wuwalogdecoder.ui

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.core.content.edit
import java.util.Locale

enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    SIMPLIFIED_CHINESE("zh-Hans"),
    ENGLISH("en"),
}

object AppLanguageManager {
    fun load(context: Context): AppLanguage = runCatching {
        AppLanguage.valueOf(
            context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
                .getString(KEY_LANGUAGE, null)
                .orEmpty(),
        )
    }.getOrDefault(AppLanguage.SYSTEM)

    fun save(context: Context, language: AppLanguage) {
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit { putString(KEY_LANGUAGE, language.name) }
        applyToResources(context.applicationContext, language)
    }

    fun wrap(context: Context): Context {
        val language = load(context)
        val locale = localeFor(language)
        Locale.setDefault(locale)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        return context.createConfigurationContext(configuration)
    }

    @Suppress("DEPRECATION")
    private fun applyToResources(context: Context, language: AppLanguage) {
        val locale = localeFor(language)
        Locale.setDefault(locale)
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(locale)
        configuration.setLayoutDirection(locale)
        context.resources.updateConfiguration(configuration, context.resources.displayMetrics)
    }

    private fun localeFor(language: AppLanguage): Locale =
        language.languageTag?.let(Locale::forLanguageTag)
            ?: Resources.getSystem().configuration.locales[0]

    private const val PREFERENCES_NAME = "app_language"
    private const val KEY_LANGUAGE = "selected_language"
}
