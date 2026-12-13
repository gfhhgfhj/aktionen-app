package at.aktionen.app

import at.aktionen.app.data.model.DataJson
import at.aktionen.app.data.spar.SparHit
import at.aktionen.app.data.spar.SparMapper
import at.aktionen.app.work.DailyCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

/** Same cases as the SPAR tests in scraper/test/stores.test.ts. */
class SparAndScheduleTest {
    private fun hit(name1: String, name2: String?, name3: String, geo: String): SparHit {
        val n2 = if (name2 != null) "\"name2\":\"$name2\"," else ""
        return DataJson.decodeFromString(
            """{"masterValues":{"productId":"2020005443426","name1":"$name1",$n2"name3":"$name3",
            "slug":"coca-cola-zero-p2020005443426",
            "productImage_assetUrl":"https://cdn1.interspar.at/x/2020005443426/HB_{size}px.{ext}",
            "geoInformation":[{"market":"8999","geoValues":$geo}],"somethingElse":1}}""",
        )
    }

    @Test
    fun mapsMultiBuyOffer() {
        val p = SparMapper.map(
            hit(
                "Coca-Cola zero  0,33l Dose", null, "330 ML",
                """{"calculatedPrice":0.69,"basePrice":1.39,"stattPrice":1.39,"inAngebot":true,"promotionBadgeText":"12 + 12 GRATIS - ab 24 Stk. je"}""",
            ),
        )!!
        assertEquals("spar:2020005443426", p.id)
        assertEquals("Coca-Cola zero 0,33l Dose", p.name)
        assertNull(p.brand)
        assertEquals(0.33, p.quantity!!, 1e-9)
        assertEquals("l", p.unit)
        assertEquals(0.69, p.price, 0.0)
        assertEquals(1.39, p.regularPrice!!, 0.0)
        assertTrue(p.onOffer)
        assertEquals("12 + 12 GRATIS - ab 24 Stk. je", p.offerText)
        assertEquals("https://www.spar.at/produktwelt/coca-cola-zero-p2020005443426", p.url)
        assertEquals("https://cdn1.interspar.at/x/2020005443426/HB_500px.jpg", p.imageUrl)
    }

    @Test
    fun usesName1AsBrandAndComputesDiscount() {
        val p = SparMapper.map(
            hit(
                "SPAR ASIA", "Garnelenspieße natur 2 Stück", "180 G",
                """{"calculatedPrice":4.87,"basePrice":6.49,"stattPrice":6.49,"inAngebot":true,"promotionBadgeText":null}""",
            ),
        )!!
        assertEquals("SPAR ASIA Garnelenspieße natur 2 Stück", p.name)
        assertEquals("SPAR ASIA", p.brand)
        assertEquals(0.18, p.quantity!!, 1e-9)
        assertEquals("kg", p.unit)
        assertEquals("-25%", p.offerText)
    }

    @Test
    fun couponOnlyItemsAreNoOffer() {
        val p = SparMapper.map(
            hit("SPAR", "Soda Zitron", "330 ML", """{"calculatedPrice":0.89,"basePrice":0.89,"stattPrice":null,"inAngebot":true}"""),
        )!!
        assertFalse(p.onOffer)
        assertNull(p.regularPrice)
        assertNull(p.offerText)
    }

    @Test
    fun dailyCheckStartsAtTheNextFullHour() {
        val vienna = ZoneId.of("Europe/Vienna")
        val morning = ZonedDateTime.of(2026, 12, 13, 6, 30, 0, 0, vienna)
        assertEquals(Duration.ofMinutes(90), DailyCheck.initialDelay(morning, 8))
        val evening = ZonedDateTime.of(2026, 12, 13, 16, 0, 0, 0, vienna)
        assertEquals(Duration.ofHours(16), DailyCheck.initialDelay(evening, 8))
        val exactly = ZonedDateTime.of(2026, 12, 13, 8, 0, 0, 0, vienna)
        assertEquals(Duration.ofHours(24), DailyCheck.initialDelay(exactly, 8))
    }
}
