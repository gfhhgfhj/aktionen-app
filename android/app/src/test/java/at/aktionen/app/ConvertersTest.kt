package at.aktionen.app

import at.aktionen.app.data.db.Converters
import org.junit.Assert.assertEquals
import org.junit.Test

class ConvertersTest {
    private val converters = Converters()

    @Test
    fun roundTripsProductIds() {
        val ids = listOf("billa:00-726806", "spar:2020005443426", "penny:78-365291")
        assertEquals(ids, converters.toStringList(converters.fromStringList(ids)))
    }

    @Test
    fun handlesEmptyLists() {
        assertEquals(emptyList<String>(), converters.toStringList(converters.fromStringList(emptyList())))
        assertEquals(emptyList<String>(), converters.toStringList(""))
    }
}
