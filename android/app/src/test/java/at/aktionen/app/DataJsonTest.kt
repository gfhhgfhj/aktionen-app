package at.aktionen.app

import at.aktionen.app.data.model.DataJson
import at.aktionen.app.data.model.Meta
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Lines copied from the scraper's real output (offers.json and meta.json, 2026-12-13). */
class DataJsonTest {
    @Test
    fun parsesPennyOfferWithHistory() {
        val json = """{"id":"penny:78-365291","store":"penny","name":"Coca-Cola Original, Zero od. Fanta","brand":"Coca-Cola","quantity":1,"unit":"l","price":1.69,"regularPrice":2.09,"onOffer":true,"offerText":"-19%","offerValidUntil":"2026-12-16","url":"https://www.penny.at/produkte/cocacola-original-zero-od-fanta-78365291","history":[{"date":"2026-12-13","price":1.69}]}"""
        val p = DataJson.decodeFromString<Product>(json)
        assertEquals(StoreId.PENNY, p.store)
        assertEquals(1.69, p.price, 0.0)
        assertEquals(2.09, p.regularPrice!!, 0.0)
        assertEquals("2026-12-16", p.offerValidUntil)
        assertEquals(1, p.history.size)
        assertNull(p.imageUrl)
    }

    @Test
    fun ignoresUnknownFields() {
        val p = DataJson.decodeFromString<Product>(
            """{"id":"billa:1","store":"billa","name":"X","price":1.0,"onOffer":false,"somethingNew":42}""",
        )
        assertEquals("billa:1", p.id)
        assertTrue(p.history.isEmpty())
    }

    @Test
    fun parsesMetaWithFailedStore() {
        val meta = DataJson.decodeFromString<Meta>(
            """{"generatedAt":"2026-12-13T15:11:53.020Z","stores":{"billa":{"status":"ok","count":12202},"penny":{"status":"failed","error":"HTTP 403"}}}""",
        )
        assertEquals(12202, meta.stores[StoreId.BILLA]?.count)
        assertEquals("failed", meta.stores[StoreId.PENNY]?.status)
        assertNull(meta.stores[StoreId.SPAR])
    }
}
