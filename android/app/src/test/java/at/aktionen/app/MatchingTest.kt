package at.aktionen.app

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.match.IndexedProduct
import at.aktionen.app.data.match.Quantity
import at.aktionen.app.data.match.QuantityParser
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.match.SearchQuery
import at.aktionen.app.data.match.TextNorm
import at.aktionen.app.data.match.WatchMatcher
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatchingTest {
    private fun product(id: String, name: String, store: StoreId = StoreId.BILLA, quantity: Double? = null, unit: String? = null, brand: String? = null) =
        Product(id = id, store = store, name = name, brand = brand, quantity = quantity, unit = unit, price = 1.0, onOffer = false)

    @Test
    fun normalizesUmlautsAndPunctuation() {
        assertEquals("coca cola zero", TextNorm.normalize("Coca-Cola  Zero"))
        assertEquals("kase gouda", TextNorm.normalize("Käse, Gouda"))
        assertEquals("strasse", TextNorm.normalize("Straße"))
    }

    @Test
    fun parsesQuantitiesLikeTheScraper() {
        assertEquals(Quantity(1.5, "l"), QuantityParser.parse("1,5l"))
        assertEquals(Quantity(1.5, "l"), QuantityParser.parse("1.5 l"))
        assertEquals(Quantity(1.5, "l"), QuantityParser.parse("1500ml"))
        assertEquals(Quantity(3.0, "l"), QuantityParser.parse("6x0,5l"))
        assertEquals(Quantity(0.5, "kg"), QuantityParser.parse("500 g"))
        assertNull(QuantityParser.parse("Coca-Cola Zero"))
    }

    @Test
    fun queryMatchesWordsAndSize() {
        val cola15 = IndexedProduct(product("billa:1", "Coca-Cola Zero", quantity = 1.5, unit = "l"))
        val cola05 = IndexedProduct(product("billa:2", "Coca-Cola Zero", quantity = 0.5, unit = "l"))
        val fanta = IndexedProduct(product("billa:3", "Fanta Orange", quantity = 1.5, unit = "l"))

        val q = SearchQuery.parse("cola zero 1,5l")
        assertEquals(listOf("cola", "zero"), q.tokens)
        assertTrue(q.matches(cola15))
        assertFalse(q.matches(cola05))
        assertFalse(q.matches(fanta))

        assertTrue(SearchQuery.parse("1500 ml cola").matches(cola15))
        assertTrue(SearchQuery.parse("cocacola").matches(cola05))
        assertTrue(SearchQuery.parse("COCA-COLA").matches(cola05))
    }

    @Test
    fun pennyFlyerNameMatches() {
        val penny = IndexedProduct(product("penny:1", "Coca-Cola Original, Zero od. Fanta", StoreId.PENNY, 1.0, "l"))
        assertTrue(SearchQuery.parse("coca cola zero").matches(penny))
    }

    @Test
    fun brandIsSearchedToo() {
        val p = IndexedProduct(product("billa:9", "Vollmilch 3,5%", quantity = 1.0, unit = "l", brand = "NÖM"))
        assertTrue(SearchQuery.parse("nöm milch").matches(p))
        assertTrue(SearchQuery.parse("nom vollmilch").matches(p))
    }

    @Test
    fun watchItemUsesTicksExclusionsAndAutoMatch() {
        val cola15 = IndexedProduct(product("billa:1", "Coca-Cola Zero", quantity = 1.5, unit = "l"))
        val cola05 = IndexedProduct(product("billa:2", "Coca-Cola Zero", quantity = 0.5, unit = "l"))
        val sparNew = IndexedProduct(product("spar:7", "Coca-Cola Zero Sugar", StoreId.SPAR, 1.5, "l"))
        val other = IndexedProduct(product("billa:3", "Pepsi Max"))

        val item = WatchItem(
            label = "Cola Zero",
            query = "cola zero",
            matchedProductIds = listOf("billa:1", "billa:3"),
            excludedProductIds = listOf("billa:2"),
            autoMatch = true, // old items only
        )
        val m = WatchMatcher(item)
        assertTrue(m.matches(cola15))
        assertFalse("unticked size is excluded", m.matches(cola05))
        assertTrue("new product found by auto-match", m.matches(sparNew))
        assertTrue("ticked product counts even if words differ", m.matches(other))

        val noAuto = WatchMatcher(item.copy(autoMatch = false))
        assertFalse(noAuto.matches(sparNew))
        assertTrue(noAuto.matches(cola15))
        assertFalse("only ticked products count", noAuto.matches(cola05))
        assertFalse("new items default to exactly the ticked products", WatchMatcher(WatchItem(label = "x", query = "cola zero", matchedProductIds = listOf("billa:1"))).matches(sparNew))
    }

    @Test
    fun searchRanksNamesStartingWithTheWordFirst() {
        val index = SearchIndex(
            listOf(
                product("billa:1", "Schoko Milchreis"),
                product("billa:2", "Milch"),
                product("billa:3", "Bananen"),
            ),
        )
        val found = index.search(SearchQuery.parse("milch")).map { it.id }
        assertEquals(listOf("billa:2", "billa:1"), found)
    }
}
