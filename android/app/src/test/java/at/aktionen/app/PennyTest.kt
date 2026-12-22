package at.aktionen.app

import at.aktionen.app.data.PennyFile
import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.flyer.FlyerOffer
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.match.productKey
import at.aktionen.app.data.mergePenny
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.deals.buildDeals
import at.aktionen.app.ui.deals.representative
import at.aktionen.app.ui.detail.buildDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Real PENNY items from December 2026. */
class PennyTest {
    private val today = LocalDate.of(2026, 12, 22)
    private fun cola(id: String, price: Double, qty: Double = 1.0, from: String? = null, until: String, brand: String? = null, regular: Double? = 1.99) =
        Product(
            id = "penny:$id", store = StoreId.PENNY, name = "Coca-Cola Original, Zero od. Fanta", brand = brand,
            quantity = qty, unit = "l", price = price, regularPrice = regular, onOffer = true, offerValidFrom = from, offerValidUntil = until,
        )

    private val lastWeek = cola("78-365291", 1.69, until = "2026-12-16", brand = "Coca-Cola", regular = 2.09)
    private val thisWeek = cola("78-538356", 0.89, until = "2026-12-23")
    private val twoLitres = cola("78-537412", 1.44, qty = 2.0, from = "2026-12-24", until = "2026-12-30", regular = null)
    private fun watch(vararg ids: String) = listOf(WatchItem(id = 1, label = "Cola", query = "cola", matchedProductIds = ids.toList()))

    @Test
    fun keyIgnoresNumberAndSpellingButNotSizeOrBrand() {
        assertEquals(productKey(lastWeek), productKey(thisWeek))
        assertEquals(productKey(thisWeek), productKey(thisWeek.copy(name = "Coca Cola Original, Zero od. Fanta")))
        assertNotEquals(productKey(thisWeek), productKey(twoLitres))
        val cheese = thisWeek.copy(name = "Mascarpone", brand = "Kärntnermilch")
        assertNotEquals(productKey(cheese), productKey(cheese.copy(brand = "Ich bin Österreich")))
    }

    @Test
    fun tickFromAnEarlierOfferFindsTheNewOne() {
        val merged = mergePenny(today, listOf(thisWeek), PennyFile(known = listOf(thisWeek)), picked = listOf(lastWeek))
        assertEquals(listOf("penny:78-538356"), merged.map { it.id })
        val deals = buildDeals(watch("penny:78-365291"), SearchIndex(merged), today)
        assertEquals(0.89, deals.deals.single().product.price, 0.001)
        assertEquals(0, buildDetail(watch("penny:78-365291").single(), SearchIndex(merged), today).missing)
    }

    @Test
    fun upcomingOfferIsShownThenRuns() {
        val file = PennyFile(upcoming = listOf(twoLitres))
        val index = SearchIndex(mergePenny(today, listOf(thisWeek), file, emptyList()))
        val content = buildDeals(watch("penny:78-537412"), index, today)
        assertTrue(content.deals.isEmpty())
        assertTrue(content.notOnOffer.isEmpty())
        assertEquals(LocalDate.of(2026, 12, 24), content.upcoming.single().startsOn)

        // On the first day it runs, even with the data from the day before.
        val thursday = LocalDate.of(2026, 12, 24)
        val later = buildDeals(watch("penny:78-537412"), index, thursday)
        assertEquals(1.44, later.deals.single().product.price, 0.001)
        assertTrue(later.upcoming.isEmpty())
    }

    @Test
    fun marktguruDoesNotDoubleAnUpcomingOffer() {
        val flyer = FlyerOffer(
            id = "1", store = StoreId.PENNY, retailer = "PENNY", brand = "Coca-Cola", name = "Cola", description = "Original, Zero od. Fanta 2 l",
            volume = 2.0, unit = "l", price = 1.44, from = "2026-12-24", to = "2026-12-30",
        )
        val index = SearchIndex(mergePenny(today, listOf(thisWeek), PennyFile(upcoming = listOf(twoLitres)), emptyList()))
        assertEquals(1, buildDeals(watch("penny:78-537412"), index, today, listOf(flyer)).upcoming.size)
    }

    @Test
    fun anOldOfferPriceIsNeverTodaysPrice() {
        val old = mergePenny(today, listOf(twoLitres.copy(offerValidFrom = null)), PennyFile(known = listOf(lastWeek)), emptyList())
            .single { it.quantity == 1.0 }
        assertEquals("2026-12-16", old.lastOffered)
        assertFalse(old.onOffer)
        val billa = Product(id = "billa:1", store = StoreId.BILLA, name = "Coca Cola", quantity = 1.0, unit = "l", price = 2.09, onOffer = false)
        val detail = buildDetail(watch(old.id, "billa:1").single(), SearchIndex(listOf(old, billa)), today)
        assertTrue(detail.rows.none { it.cheapest })
        assertEquals("billa:1", representative(listOf(old, billa), today)?.id)
        assertEquals("billa:1", buildDeals(watch(old.id, "billa:1"), SearchIndex(listOf(old, billa)), today).notOnOffer.single().cheapest?.id)
    }

    @Test
    fun keepsOffersRunningWhenPennyFailedToday() {
        val merged = mergePenny(today, emptyList(), PennyFile(known = listOf(thisWeek, lastWeek.copy(quantity = 1.5))), emptyList())
        assertTrue(merged.single { it.quantity == 1.0 }.onOffer)
        assertNull(merged.single { it.quantity == 1.0 }.lastOffered)
        assertFalse(merged.single { it.quantity == 1.5 }.onOffer)
    }
}
