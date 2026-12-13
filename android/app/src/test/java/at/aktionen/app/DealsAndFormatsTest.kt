package at.aktionen.app

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.deals.buildDeals
import at.aktionen.app.ui.deals.discountPercent
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.offerCondition
import at.aktionen.app.ui.format.Formats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class DealsAndFormatsTest {
    private val de = Formats.displayLocale(Locale.GERMAN)
    private val en = Formats.displayLocale(Locale.ENGLISH)

    /** Replaces the no-break spaces NumberFormat uses with plain spaces. */
    private fun String.plain() = replace(' ', ' ').replace(' ', ' ')

    @Test
    fun formatsPricesPerLanguage() {
        assertEquals("€ 1,29", Formats.price(1.29, de).plain())
        assertEquals("€1.29", Formats.price(1.29, en).plain())
    }

    @Test
    fun formatsSizes() {
        assertEquals("1,5 l", Formats.size(1.5, "l", de, "%1\$s Stk."))
        assertEquals("330 ml", Formats.size(0.33, "l", de, "%1\$s Stk."))
        assertEquals("500 g", Formats.size(0.5, "kg", en, "%1\$s pcs"))
        assertEquals("6 Stk.", Formats.size(6.0, "stk", de, "%1\$s Stk."))
    }

    @Test
    fun formatsOfferEndDate() {
        val sat = LocalDate.of(2026, 12, 19)
        assertEquals("Sa, 19.12.", Formats.shortDate(sat, de, "dd.MM."))
        assertEquals("Sat, 19 Dec", Formats.shortDate(sat, en, "d MMM"))
    }

    @Test
    fun discountAndCondition() {
        val p = Product(id = "billa:1", store = StoreId.BILLA, name = "X", price = 1.09, regularPrice = 2.19, onOffer = true, offerText = "-50% Bei 2 Flaschen je")
        assertEquals(50, discountPercent(p))
        assertEquals("Bei 2 Flaschen je", offerCondition(p.offerText))
        assertNull(offerCondition("-30%"))
        assertEquals("12 + 12 GRATIS - ab 24 Stk. je", offerCondition("12 + 12 GRATIS - ab 24 Stk. je"))
        assertNull(discountPercent(p.copy(regularPrice = null, offerText = "1+1 gratis")))
    }

    @Test
    fun buildsHomeScreen() {
        val today = LocalDate.of(2026, 12, 13)
        val products = listOf(
            Product(id = "billa:1", store = StoreId.BILLA, name = "Coca-Cola Zero", quantity = 1.5, unit = "l", price = 1.99, onOffer = false),
            Product(id = "penny:1", store = StoreId.PENNY, name = "Coca-Cola Original, Zero od. Fanta", quantity = 1.0, unit = "l", price = 1.39, regularPrice = 1.99, onOffer = true, offerValidUntil = "2026-12-16"),
            Product(id = "penny:2", store = StoreId.PENNY, name = "Coca-Cola Zero Dose", price = 0.5, regularPrice = 0.6, onOffer = true, offerValidUntil = "2026-12-12"),
            Product(id = "billa:2", store = StoreId.BILLA, name = "Butter", price = 2.49, regularPrice = 2.99, onOffer = true),
            Product(id = "billa:3", store = StoreId.BILLA, name = "Gouda", price = 3.29, onOffer = false),
        )
        val items = listOf(
            WatchItem(id = 1, label = "Cola Zero", query = "cola zero", matchedProductIds = listOf("billa:1", "penny:1", "penny:2")),
            WatchItem(id = 2, label = "Butter", query = "butter", matchedProductIds = listOf("billa:2")),
            WatchItem(id = 3, label = "Gouda", query = "gouda", matchedProductIds = listOf("billa:3")),
        )
        val content = buildDeals(items, SearchIndex(products), today)

        // Best discount first; the PENNY offer that ended yesterday is gone.
        assertEquals(listOf("penny:1", "billa:2"), content.deals.map { it.product.id })
        assertEquals(30, content.deals[0].discountPercent)
        assertEquals(listOf("Cola Zero"), content.deals[0].forItems)
        assertEquals(listOf("Gouda"), content.notOnOffer.map { it.item.label })
        assertEquals("billa:3", content.notOnOffer[0].cheapest?.id)
    }

    @Test
    fun addsBrandOnlyWhenTheNameLacksIt() {
        val penny = Product(id = "penny:1", store = StoreId.PENNY, name = "Original, Zero od. Fanta", brand = "Coca-Cola", price = 1.19, onOffer = true)
        assertEquals("Coca-Cola Original, Zero od. Fanta", displayName(penny))
        assertEquals("Coca Cola", displayName(penny.copy(name = "Coca Cola")))
        assertEquals("Clever Cola", displayName(penny.copy(name = "Clever Cola", brand = "Clever")))
    }
}
