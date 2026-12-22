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

/** 1.4: value per litre, and flyer prices in the curve. */
class DetailValueTest {
    private val today = java.time.LocalDate.of(2026, 12, 22)
    private val history = listOf(at.aktionen.app.data.model.PricePoint("2026-12-13", 2.49))
    private fun cola(id: String, qty: Double?, price: Double) = at.aktionen.app.data.model.Product(
        id = id, store = at.aktionen.app.data.model.StoreId.BILLA, name = "Coca Cola Zero", brand = "Coca Cola",
        quantity = qty, unit = qty?.let { "l" }, price = price, onOffer = false, history = history,
    )
    private val flyer = at.aktionen.app.data.flyer.FlyerOffer(
        id = "1", store = at.aktionen.app.data.model.StoreId.BILLA, retailer = "BILLA", brand = "Coca-Cola", name = "Zero",
        volume = 1.5, unit = "l", price = 1.24, from = "2026-12-17", to = "2026-12-20",
    )

    @org.junit.Test
    fun cheapestComparesPerLitreIfSizesDiffer() {
        val small = cola("a", 1.0, 0.89)
        val large = cola("b", 1.5, 1.24)
        org.junit.Assert.assertEquals("b", at.aktionen.app.ui.deals.cheapestOf(listOf(small, large))?.id)
        org.junit.Assert.assertNull(at.aktionen.app.ui.deals.comparableUnit(listOf(small, small.copy(id = "c"))))
        // A size is unknown: only the plain price is left to compare.
        org.junit.Assert.assertEquals("a", at.aktionen.app.ui.deals.cheapestOf(listOf(small, large, cola("d", null, 3.0)))?.id)
    }

    @org.junit.Test
    fun curveShowsFlyerDays() {
        val series = at.aktionen.app.ui.detail.priceSeries(cola("b", 1.5, 2.49), today, flyer = listOf(flyer))!!
        org.junit.Assert.assertEquals(
            listOf("2026-12-13" to 2.49, "2026-12-17" to 1.24, "2026-12-21" to 2.49),
            series.points.map { it.date to it.price },
        )
        org.junit.Assert.assertEquals("2026-12-17", series.lowest.date)
    }
}
