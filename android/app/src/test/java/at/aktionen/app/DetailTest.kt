package at.aktionen.app

import at.aktionen.app.data.HistoryEntry
import at.aktionen.app.data.PriceHistory
import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.model.PricePoint
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.detail.buildDetail
import at.aktionen.app.ui.detail.priceSeries
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class DetailTest {
    private val today = LocalDate.of(2026, 12, 13)
    private fun p(id: String, store: StoreId, price: Double, onOffer: Boolean = false, history: List<PricePoint> = emptyList()) =
        Product(id = id, store = store, name = "Coca-Cola Zero", price = price, onOffer = onOffer, history = history)

    @Test
    fun recordsChangesOnlyAndPrunes() {
        var h = emptyMap<String, HistoryEntry>()
        h = PriceHistory.record(h, listOf(p("spar:1", StoreId.SPAR, 2.49)), today.minusDays(100))
        h = PriceHistory.record(h, listOf(p("spar:1", StoreId.SPAR, 2.49)), today.minusDays(50))
        h = PriceHistory.record(h, listOf(p("spar:1", StoreId.SPAR, 1.79)), today)
        assertEquals(listOf(2.49, 1.79), h.getValue("spar:1").points.map { it.price })
        val pruned = PriceHistory.prune(h, today)
        assertEquals(listOf(PricePoint("2026-09-14", 2.49), PricePoint("2026-12-13", 1.79)), pruned.getValue("spar:1").points)
    }

    @Test
    fun seriesClipsTo90DaysAndEndsToday() {
        val prod = p("billa:1", StoreId.BILLA, 1.49, history = listOf(PricePoint("2026-01-01", 1.99), PricePoint("2026-12-01", 1.49)))
        val s = priceSeries(prod, today)!!
        assertEquals(today.minusDays(90), s.from)
        assertEquals(today, s.to)
        assertEquals(listOf(1.99, 1.49), s.points.map { it.price })
        assertNull(priceSeries(p("x:1", StoreId.PENNY, 1.0), today))
    }

    @Test
    fun detailGroupsByStoreAndMarksCheapest() {
        val products = listOf(
            p("penny:1", StoreId.PENNY, 1.29, onOffer = true),
            p("billa:1", StoreId.BILLA, 1.99),
            p("spar:1", StoreId.SPAR, 2.49),
        )
        val item = WatchItem(id = 1, label = "Cola", query = "cola", matchedProductIds = listOf("penny:1", "billa:1", "spar:1", "penny:9"))
        val d = buildDetail(item, SearchIndex(products), today)
        assertEquals(listOf("billa:1", "spar:1", "penny:1"), d.rows.map { it.product.id })
        assertTrue(d.rows.single { it.cheapest }.product.id == "penny:1")
        assertEquals(1, d.missing)
    }
}
