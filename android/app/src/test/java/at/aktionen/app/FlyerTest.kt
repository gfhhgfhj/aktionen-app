package at.aktionen.app

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.flyer.FlyerMatcher
import at.aktionen.app.data.flyer.FlyerOffer
import at.aktionen.app.data.flyer.MarktguruMapper
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.deals.buildDeals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class FlyerTest {
    // Shortened real response (marktguru, 13 Dec 2026).
    private val json = """
        {"results":[
          {"brand":{"id":3168,"name":"Coca-Cola"},"advertisers":[{"id":"retailers/12810","name":"BILLA"},{"id":"retailers/1","name":"BILLA PLUS"}],
           "id":3550427,"description":"div. Sorten 1,5 l","volume":1.5,"quantity":1,"price":1.24,"oldPrice":2.49,
           "requiresLoyalityMembership":false,"validityDates":[{"from":"2026-12-16T23:00:00Z","to":"2026-12-23T22:59:59Z"}],
           "externalUrl":"https://shop.billa.at/produkte/coca-cola-00769750?utm_campaign=x","product":{"id":1,"name":"Cola"},"unit":{"shortName":"l"}},
          {"brand":{"name":"Monster Energy"},"advertisers":[{"name":"Lidl"}],"id":2,"volume":0.5,"price":0.89,
           "validityDates":[{"from":"2026-12-15T23:00:00Z","to":"2026-12-19T22:59:59Z"}],"unit":{"shortName":"l"}},
          {"brand":{"name":"Coca-Cola"},"advertisers":[{"name":"INTERSPAR"}],"id":3,"description":"Classic 1,5-Liter-Flasche","volume":1.5,"price":1.24,
           "validityDates":[{"from":"2026-12-09T23:00:00Z","to":"2026-12-16T22:59:59Z"}],"unit":{"shortName":"l"},"product":{"name":"Cola"}}
        ]}
    """.trimIndent()

    private fun prod(id: String, store: StoreId, name: String, brand: String? = "Coca Cola", qty: Double = 1.5, onOffer: Boolean = false) =
        Product(id = id, store = store, name = name, brand = brand, quantity = qty, unit = "l", price = 2.49, onOffer = onOffer)

    @Test
    fun mapsOnlyOurStoresWithViennaDates() {
        val offers = MarktguruMapper.parse(json)
        assertEquals(listOf(StoreId.BILLA, StoreId.BILLA, StoreId.SPAR), offers.map { it.store })
        val billa = offers.first()
        assertEquals("2026-12-17", billa.from)
        assertEquals("2026-12-23", billa.to)
        assertEquals("billa:00-769750", billa.linkedProductId)
        assertNull(offers.last().linkedProductId)
    }

    @Test
    fun matchesBrandSizeAndFlavour() {
        val (billa, _, sparClassic) = MarktguruMapper.parse(json)
        val zero = prod("billa:00-769783", StoreId.BILLA, "Coca Cola Zero")
        assertTrue("div. Sorten covers Zero", FlyerMatcher.matches(billa, zero))
        assertFalse("other size", FlyerMatcher.matches(billa, zero.copy(quantity = 0.33)))
        assertFalse("other store", FlyerMatcher.matches(billa, zero.copy(store = StoreId.SPAR)))
        assertFalse("Classic is not Zero", FlyerMatcher.matches(sparClassic, prod("spar:1", StoreId.SPAR, "Zero 1,5l PET-Flasche")))
        assertTrue(FlyerMatcher.matches(sparClassic, prod("spar:2", StoreId.SPAR, "Classic 1,5l")))
        assertTrue("linked BILLA product", FlyerMatcher.matches(billa, prod("billa:00-769750", StoreId.BILLA, "Cola", brand = null, qty = 0.33)))
    }

    @Test
    fun upcomingAndEndDatesOnTheHomeScreen() {
        val today = LocalDate.of(2026, 12, 13)
        val flyer = MarktguruMapper.parse(json)
        val products = listOf(
            prod("billa:00-769783", StoreId.BILLA, "Coca Cola Zero"),
            prod("spar:2", StoreId.SPAR, "Classic 1,5l", onOffer = true).copy(price = 1.24, regularPrice = 2.49),
        )
        val items = listOf(WatchItem(id = 7, label = "Cola", query = "cola", matchedProductIds = products.map { it.id }))
        val content = buildDeals(items, SearchIndex(products), today, flyer)
        assertEquals(LocalDate.of(2026, 12, 16), content.deals.single().validUntil)
        val soon = content.upcoming.single() // BILLA + BILLA PLUS = one card
        assertEquals(LocalDate.of(2026, 12, 17), soon.startsOn)
        assertEquals(1.24, soon.product.price, 0.001)
        assertEquals(50, soon.discountPercent)
        assertEquals(listOf(7L), soon.forItemIds)
    }

    @Test
    fun runningFlyerOfferShowsEvenIfTheShopHasNoDiscount() {
        // 18 Dec: the BILLA flyer has Cola 1,5 l for 1,24 (17.-23.12.), the
        // online shop still says 2,49 with no offer.
        val today = LocalDate.of(2026, 12, 18)
        val flyer = MarktguruMapper.parse(json)
        val cola = prod("billa:00-769750", StoreId.BILLA, "Coca Cola")
        val other = prod("billa:00-726805", StoreId.BILLA, "Coca Cola", qty = 1.0)
        val items = listOf(WatchItem(id = 7, label = "Cola", query = "cola", matchedProductIds = listOf(cola.id, other.id)))
        val content = buildDeals(items, SearchIndex(listOf(cola, other)), today, flyer)
        val deal = content.deals.single() // BILLA + BILLA PLUS = one card; the 1 l has no offer
        assertEquals("billa:00-769750", deal.product.id)
        assertEquals(1.24, deal.product.price, 0.001)
        assertEquals(2.49, deal.product.regularPrice!!, 0.001)
        assertEquals(50, deal.discountPercent)
        assertEquals(LocalDate.of(2026, 12, 23), deal.validUntil)
        assertTrue(content.notOnOffer.isEmpty())
        assertTrue(content.upcoming.isEmpty())

        // After the flyer week it's gone again.
        val later = buildDeals(items, SearchIndex(listOf(cola, other)), LocalDate.of(2026, 12, 24), flyer)
        assertTrue(later.deals.isEmpty())
    }
}
