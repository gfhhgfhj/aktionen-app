package at.aktionen.app.data.flyer

import android.util.Log
import at.aktionen.app.data.model.DataJson
import at.aktionen.app.data.model.StoreId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId

/**
 * One flyer offer from marktguru.at (BILLA, SPAR and PENNY flyers, with
 * start and end dates). Dates are days in Vienna, ISO "YYYY-MM-DD".
 */
@Serializable
data class FlyerOffer(
    val id: String,
    val store: StoreId,
    /** As marktguru writes it: "BILLA PLUS", "INTERSPAR", … */
    val retailer: String,
    val brand: String? = null,
    val name: String? = null,
    val description: String? = null,
    /** Size of one item in [unit] ("l", "kg"), e.g. 1.5. */
    val volume: Double? = null,
    val unit: String? = null,
    val price: Double,
    val oldPrice: Double? = null,
    val from: String,
    val to: String,
    /** Only with a store app or club card (e.g. "jö"). */
    val loyalty: Boolean = false,
    /** BILLA only: the shop product the flyer links to, as our product id. */
    val linkedProductId: String? = null,
)

// marktguru's JSON, only the fields we use.
@Serializable private class MgResponse(val results: List<MgOffer> = emptyList())
@Serializable private class MgNamed(val name: String? = null)
@Serializable private class MgUnit(val shortName: String? = null)
@Serializable private class MgValidity(val from: String? = null, val to: String? = null)
@Serializable
private class MgOffer(
    val id: Long,
    val brand: MgNamed? = null,
    val advertisers: List<MgNamed> = emptyList(),
    val product: MgNamed? = null,
    val description: String? = null,
    val volume: Double? = null,
    val unit: MgUnit? = null,
    val price: Double? = null,
    val oldPrice: Double? = null,
    val requiresLoyalityMembership: Boolean = false,
    val validityDates: List<MgValidity> = emptyList(),
    val externalUrl: String? = null,
)

object MarktguruMapper {
    private val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")
    private val billaLink = Regex("""shop\.billa\.at/produkte/[^?]*-(\d{2})(\d{6})(?:\?|$)""")

    /** "BILLA PLUS" → BILLA, "INTERSPAR"/"EUROSPAR"/"SPAR-Gourmet" → SPAR; other chains → null. */
    fun store(retailer: String): StoreId? {
        val r = retailer.uppercase()
        return when {
            r.startsWith("BILLA") -> StoreId.BILLA
            r.startsWith("PENNY") -> StoreId.PENNY
            r == "SPAR" || r == "EUROSPAR" || r == "INTERSPAR" || r.startsWith("SPAR-") || r.startsWith("SPAR ") -> StoreId.SPAR
            else -> null
        }
    }

    /** "2026-12-16T23:00:00Z" → 2026-12-17 (Vienna). */
    fun day(timestamp: String): String? =
        runCatching { Instant.parse(timestamp).atZone(VIENNA).toLocalDate().toString() }.getOrNull()

    /** One entry per store chain we track (an offer can be in several flyers). */
    private fun map(o: MgOffer): List<FlyerOffer> {
        val price = o.price?.takeIf { it > 0 } ?: return emptyList()
        val validity = o.validityDates.firstOrNull() ?: return emptyList()
        val from = validity.from?.let(::day) ?: return emptyList()
        val to = validity.to?.let(::day) ?: return emptyList()
        val (volume, unit) = normalizeSize(o.volume, o.unit?.shortName)
        val linked = o.externalUrl?.let { billaLink.find(it) }?.let { "billa:${it.groupValues[1]}-${it.groupValues[2].trimStart('0')}" }
        return o.advertisers.mapNotNull { a ->
            val retailer = a.name ?: return@mapNotNull null
            val store = store(retailer) ?: return@mapNotNull null
            FlyerOffer(
                id = "mg:${o.id}:${store.name.lowercase()}",
                store = store,
                retailer = retailer,
                brand = o.brand?.name,
                name = o.product?.name,
                description = o.description,
                volume = volume,
                unit = unit,
                price = price,
                oldPrice = o.oldPrice?.takeIf { it > price },
                from = from,
                to = to,
                loyalty = o.requiresLoyalityMembership,
                linkedProductId = if (store == StoreId.BILLA) linked else null,
            )
        }
    }

    /** Same units as the product data: "l", "kg", "stk". */
    private fun normalizeSize(volume: Double?, unit: String?): Pair<Double?, String?> {
        if (volume == null || volume <= 0 || unit == null) return null to null
        return when (unit.lowercase()) {
            "l", "liter" -> volume to "l"
            "ml" -> volume / 1000 to "l"
            "kg" -> volume to "kg"
            "g" -> volume / 1000 to "kg"
            "stk", "stück", "st" -> volume to "stk"
            else -> null to null
        }
    }

    fun parse(json: String): List<FlyerOffer> =
        DataJson.decodeFromString<MgResponse>(json).results.flatMap(::map)

}

/**
 * Asks marktguru's search, the same way its website does: the website's
 * public keys are read from its home page on every run (nothing stored).
 * Not an official API; if it changes, the app just has no flyer offers.
 */
class MarktguruClient {
    private var keys: Pair<String, String>? = null

    /** Flyer offers for BILLA, SPAR and PENNY matching [query], one request. */
    suspend fun search(query: String): List<FlyerOffer> = withContext(Dispatchers.IO) {
        val (apiKey, clientKey) = keys ?: loadKeys().also { keys = it }
        val q = URLEncoder.encode(query, "UTF-8").replace("+", "%20")
        val url = "$API?as=web&limit=$LIMIT&offset=0&q=$q&zipCode=$ZIP"
        MarktguruMapper.parse(get(url, mapOf("x-apikey" to apiKey, "x-clientkey" to clientKey, "Accept" to "application/json")))
    }

    /** Searches each query with a polite gap; skips queries that fail. */
    suspend fun searchAll(queries: List<String>): List<FlyerOffer> {
        val all = LinkedHashMap<String, FlyerOffer>()
        var failures = 0
        queries.forEachIndexed { i, q ->
            if (i > 0) delay(GAP_MS)
            try {
                search(q).forEach { all[it.id] = it }
            } catch (e: IOException) {
                failures++
                Log.w(TAG, "marktguru search failed for a query: ${e.message}")
            }
        }
        if (failures == queries.size && queries.isNotEmpty()) throw IOException("marktguru: every search failed")
        return all.values.toList()
    }

    private fun loadKeys(): Pair<String, String> {
        val html = get(HOME, mapOf("Accept" to "text/html"))
        val api = Regex(""""apiKey":"([^"]+)"""").find(html)?.groupValues?.get(1)
        val client = Regex(""""clientKey":"([^"]+)"""").find(html)?.groupValues?.get(1)
        if (api == null || client == null) throw IOException("marktguru: keys not found on the home page")
        return api to client
    }

    private fun get(url: String, headers: Map<String, String>): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 15_000
            conn.readTimeout = 30_000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val status = conn.responseCode
            if (status != 200) {
                if (status == 401 || status == 403) keys = null // keys changed: reload next time
                throw IOException("marktguru HTTP $status")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    private companion object {
        const val TAG = "Marktguru"
        const val HOME = "https://www.marktguru.at/"
        const val API = "https://api.marktguru.at/api/v1/offers/search"
        const val LIMIT = 100
        /** Vienna; flyers differ a little by region. */
        const val ZIP = "1010"
        const val GAP_MS = 1_500L
        const val USER_AGENT = "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"
    }
}
