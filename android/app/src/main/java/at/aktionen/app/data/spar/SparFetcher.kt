package at.aktionen.app.data.spar

import at.aktionen.app.data.match.QuantityParser
import at.aktionen.app.data.model.DataJson
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import android.util.Log
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/*
 * SPAR offers, fetched on the phone because SPAR blocks GitHub's servers.
 * Kotlin port of scraper/src/stores/spar.ts (same URL, filter, mapping and
 * offer rules; see docs/DECISIONS.md). Offers only: about 52 requests of
 * 32 hits, one at a time with a 1.5 s pause, so about 80 s in total.
 */

@Serializable
data class SparGeoValues(
    val calculatedPrice: Double? = null,
    val basePrice: Double? = null,
    val stattPrice: Double? = null,
    val inAngebot: Boolean? = null,
    val promotionBadgeText: String? = null,
)

@Serializable
data class SparGeo(val market: String? = null, val geoValues: SparGeoValues = SparGeoValues())

@Serializable
data class SparMasterValues(
    val productId: String,
    val name1: String? = null,
    val name2: String? = null,
    val name3: String? = null,
    val slug: String? = null,
    val productImage_assetUrl: String? = null,
    val geoInformation: List<SparGeo> = emptyList(),
)

@Serializable
data class SparHit(val masterValues: SparMasterValues)

@Serializable
private data class SparPaging(val pageCount: Int? = null)

@Serializable
private data class SparPageMeta(
    val hits: List<kotlinx.serialization.json.JsonElement> = emptyList(),
    val paging: SparPaging? = null,
)

object SparMapper {
    /** The market the website uses before you pick one; national prices. */
    const val MARKET_ID = "8999"

    private val footnotes = Regex("[*¹²³⁴⁵⁶⁷⁸⁹⁰]+")
    private val spaces = Regex("\\s+")
    private val spaceBeforePunct = Regex("\\s+([,.])")

    /** Same as cleanName in scraper/src/normalize.ts. */
    fun cleanName(name: String): String =
        name.replace(footnotes, "").replace(spaces, " ").replace(spaceBeforePunct, "$1").trim()

    private fun roundEur(v: Double): Double = (v * 100).roundToInt() / 100.0

    fun map(hit: SparHit): Product? {
        val m = hit.masterValues
        val geo = (m.geoInformation.firstOrNull { it.market == MARKET_ID } ?: m.geoInformation.firstOrNull())?.geoValues
            ?: return null
        val price = geo.calculatedPrice?.takeIf { it > 0 } ?: return null

        val regular = geo.stattPrice ?: geo.basePrice
        val badge = geo.promotionBadgeText?.trim()?.takeIf { it.isNotEmpty() }
        // Coupon-only items in the SPAR app have no visible price change:
        // no real offer for us (see DECISIONS.md).
        val cheaper = regular != null && regular > price
        val onOffer = geo.inAngebot == true && (cheaper || badge != null)

        // name1 is usually the brand ("SPAR"), name2 the product; some items only have name1.
        val name1 = m.name1?.trim().orEmpty()
        val name2 = m.name2?.trim().orEmpty()
        val name = cleanName(if (name2.isNotEmpty()) "$name1 $name2" else name1)
        val quantity = QuantityParser.parse(m.name3) ?: QuantityParser.parse(name)
        val regularPrice = regular?.takeIf { onOffer && it > price }?.let(::roundEur)
        val offerText = if (!onOffer) {
            null
        } else {
            badge ?: regularPrice?.let { r -> ((1 - price / r) * 100).roundToInt().takeIf { it > 0 }?.let { "-$it%" } }
        }

        return Product(
            id = "spar:${m.productId}",
            store = StoreId.SPAR,
            name = name,
            brand = name1.takeIf { name2.isNotEmpty() && it.isNotEmpty() },
            quantity = quantity?.amount,
            unit = quantity?.unit,
            price = roundEur(price),
            regularPrice = regularPrice,
            onOffer = onOffer,
            offerText = offerText,
            url = m.slug?.let { "https://www.spar.at/produktwelt/$it" },
            imageUrl = m.productImage_assetUrl?.replace("{size}", "500")?.replace("{ext}", "jpg"),
        )
    }
}

class SparFetcher {
    /** All current SPAR offers. Throws [IOException] if SPAR does not answer. */
    suspend fun fetchOffers(): List<Product> = withContext(Dispatchers.IO) {
        val hits = mutableListOf<SparHit>()
        var pageCount = 1
        var page = 1
        while (page <= pageCount && page <= MAX_PAGES) {
            if (page > 1) delay(GAP_MS)
            val body = getWithRetry(pageUrl(page))
            val data = try {
                DataJson.decodeFromString<SparPageMeta>(body)
            } catch (e: kotlinx.serialization.SerializationException) {
                throw IOException("SPAR page $page unreadable: ${e.message?.take(200)}", e)
            }
            // One odd item must not break the whole fetch: decode hit by hit.
            data.hits.forEach { el -> runCatching { DataJson.decodeFromJsonElement(SparHit.serializer(), el) }.onSuccess(hits::add) }
            Log.i(TAG, "SPAR page $page/${data.paging?.pageCount}: ${hits.size} items")
            pageCount = data.paging?.pageCount ?: page
            page++
        }
        // Coupon-only items stay in with onOffer = false, like the scraper.
        hits.mapNotNull(SparMapper::map)
    }

    /**
     * Searches SPAR's whole range (about 43,500 products, offers or not) for
     * the add flow: one request per page, at most [maxPages] pages of 32.
     * No retries: the user is waiting and can search again.
     */
    suspend fun search(text: String, maxPages: Int = 2): List<Product> = withContext(Dispatchers.IO) {
        val hits = mutableListOf<SparHit>()
        var pageCount = 1
        var page = 1
        while (page <= pageCount && page <= maxPages) {
            if (page > 1) delay(SEARCH_GAP_MS)
            val data = DataJson.decodeFromString<SparPageMeta>(get(pageUrl(page, query = text, offersOnly = false)))
            data.hits.forEach { el -> runCatching { DataJson.decodeFromJsonElement(SparHit.serializer(), el) }.onSuccess(hits::add) }
            pageCount = data.paging?.pageCount ?: page
            page++
        }
        hits.mapNotNull(SparMapper::map)
    }

    private fun pageUrl(page: Int, query: String = "*", offersOnly: Boolean = true): String {
        val params = linkedMapOf(
            "query" to query,
            "sort" to "Relevancy:asc",
            "page" to page.toString(),
            "hitsPerPage" to HITS_PER_PAGE.toString(),
            "marketId" to SparMapper.MARKET_ID,
            "showPermutedSearchParams" to "false",
        )
        if (offersOnly) params["filter"] = "inAngebot:true"
        return SEARCH_URL + "?" + params.entries.joinToString("&") { (k, v) ->
            "$k=${URLEncoder.encode(v, "UTF-8").replace("+", "%20")}"
        }
    }

    /** Retries twice on network errors, 429 and 5xx, like scraper/src/http.ts. */
    private suspend fun getWithRetry(url: String): String {
        var attempt = 0
        while (true) {
            try {
                return get(url)
            } catch (e: HttpStatusException) {
                if (e.status != 429 && e.status < 500 || attempt >= RETRY_DELAYS_MS.size) throw e
            } catch (e: IOException) {
                if (attempt >= RETRY_DELAYS_MS.size) throw e
            }
            delay(RETRY_DELAYS_MS[attempt++])
        }
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Accept-Language", "de-AT,de;q=0.9")
            conn.setRequestProperty("Referer", "https://www.spar.at/produktwelt/")
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                val start = runCatching { conn.errorStream?.bufferedReader()?.use { it.readText().take(120) } }.getOrNull()
                throw HttpStatusException(code, start)
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    class HttpStatusException(val status: Int, body: String? = null) :
        IOException("SPAR answered HTTP $status: ${body?.replace(Regex("\\s+"), " ")}")

    private companion object {
        const val TAG = "SparFetcher"
        const val SEARCH_URL = "https://api-scp.spar-ics.com/ecom/pw/v1/search/v1/search"
        const val HITS_PER_PAGE = 32
        const val MAX_PAGES = 150
        const val GAP_MS = 1_500L
        const val SEARCH_GAP_MS = 1_000L
        val RETRY_DELAYS_MS = longArrayOf(5_000, 20_000)
        const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
    }
}
