package at.aktionen.app.data.settings

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Per-app language (System / Deutsch / English). AppCompat stores the choice
 * itself (Android 13+: in the system, older: via AppLocalesMetadataHolderService),
 * so there is no own preference for it.
 */
enum class AppLanguage(val tag: String?) {
    SYSTEM(null),
    GERMAN("de"),
    ENGLISH("en");

    companion object {
        fun fromLanguageTag(tag: String?): AppLanguage = when (tag?.substringBefore('-')?.lowercase()) {
            "de" -> GERMAN
            "en" -> ENGLISH
            else -> SYSTEM
        }

        fun current(): AppLanguage {
            val locales = AppCompatDelegate.getApplicationLocales()
            return if (locales.isEmpty) SYSTEM else fromLanguageTag(locales[0]?.toLanguageTag())
        }

        fun apply(language: AppLanguage) {
            val locales = language.tag?.let { LocaleListCompat.forLanguageTags(it) }
                ?: LocaleListCompat.getEmptyLocaleList()
            AppCompatDelegate.setApplicationLocales(locales)
        }
    }
}
