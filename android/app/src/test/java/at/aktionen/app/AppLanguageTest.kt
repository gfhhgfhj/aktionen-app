package at.aktionen.app

import at.aktionen.app.data.settings.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Test

class AppLanguageTest {
    @Test
    fun mapsLanguageTags() {
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromLanguageTag("de"))
        assertEquals(AppLanguage.GERMAN, AppLanguage.fromLanguageTag("de-AT"))
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLanguageTag("en-GB"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag("fr"))
        assertEquals(AppLanguage.SYSTEM, AppLanguage.fromLanguageTag(null))
    }
}
