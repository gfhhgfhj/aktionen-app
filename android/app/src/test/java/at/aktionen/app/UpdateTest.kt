package at.aktionen.app

import at.aktionen.app.data.update.Releases
import at.aktionen.app.notify.OfferNotifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateTest {
    private val body = "**Deutsch**\\n- **Neu:** Erste\\n  Zeile.\\n- Zweite.\\n\\n**English**\\n- First.\\n\\nUpdate: install it."
    private fun release(url: String) =
        """{"tag_name":"v1.4.0","draft":false,"prerelease":false,"body":"$body","assets":[{"name":"Aktionen-1.4.0.apk","size":123,"digest":"sha256:ABC","browser_download_url":"$url"}]}"""

    @Test
    fun readsRelease() {
        val info = Releases.parse(release("https://github.com/gfhhgfhj/aktionen-app/releases/download/v1.4.0/Aktionen-1.4.0.apk"))!!
        assertEquals("1.4.0", info.version)
        assertEquals("abc", info.sha256)
        assertEquals(listOf("Neu: Erste Zeile.", "Zweite."), Releases.notes(info.notes, german = true))
        assertEquals(listOf("First."), Releases.notes(info.notes, german = false))
    }

    @Test
    fun ignoresFilesFromElsewhere() = assertNull(Releases.parse(release("https://example.com/Aktionen.apk")))

    @Test
    fun comparesVersionsAsNumbers() {
        assertTrue(Releases.isNewer("1.4.0", "1.3.1"))
        assertTrue(Releases.isNewer("1.10.0", "1.9.2"))
        assertTrue(Releases.isNewer("1.4.0.1", "1.4.0"))
        assertFalse(Releases.isNewer("1.4.0", "1.4.0"))
        assertFalse(Releases.isNewer("1.3.1", "1.4.0"))
        assertFalse(Releases.isNewer("beta", "1.4.0"))
    }

    @Test
    fun anOfferAfterABreakIsNewAgain() {
        val day = 24L * 60 * 60 * 1000
        val now = 100 * day
        assertTrue(OfferNotifier.isNewOffer(null, now))
        assertFalse(OfferNotifier.isNewOffer(now - day, now))
        assertFalse(OfferNotifier.isNewOffer(now - 3 * day, now)) // a few failed fetches
        assertTrue(OfferNotifier.isNewOffer(now - 7 * day, now)) // the week between two flyers
    }
}
