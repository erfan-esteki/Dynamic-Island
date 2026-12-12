package ir.dynamicisland.persian.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

enum class AppLanguage(
    val tag: String,
    val nativeName: String,
    val isRtl: Boolean,
) {
    ENGLISH("en", "English", false),
    PERSIAN("fa", "فارسی", true),
    RUSSIAN("ru", "Русский", false),
    SPANISH("es", "Español", false),
    GERMAN("de", "Deutsch", false);

    val locale: Locale
        get() = Locale.forLanguageTag(tag)

    companion object {
        fun fromTag(tag: String?): AppLanguage {
            if (tag.isNullOrBlank()) return ENGLISH
            return entries.firstOrNull { it.tag.equals(tag, ignoreCase = true) } ?: ENGLISH
        }
    }
}

object LocaleHelper {

    fun createLocalizedContext(baseContext: Context, language: AppLanguage): Context {
        val locale = language.locale
        val config = Configuration(baseContext.resources.configuration)
        config.setLocale(locale)
        config.setLayoutDirection(locale)
        return baseContext.createConfigurationContext(config)
    }
}