package at.aktionen.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.LocalDate

/** Store ids as written by the scraper in the data JSON files. Only these three. */
@Serializable
enum class StoreId {
    @SerialName("billa") BILLA,
    @SerialName("spar") SPAR,
    @SerialName("penny") PENNY,
}

@Serializable
data class PricePoint(val date: String, val price: Double)

/**
 * One product from `products.json` / `offers.json`; mirrors the `Product`
 * type in `scraper/src/types.ts` and docs/SPEC.md. Units are canonical:
 * "l", "kg" or "stk" (the scraper converts ml and g).
 */
@Serializable
data class Product(
    val id: String,
    val store: StoreId,
    val name: String,
    val brand: String? = null,
    val quantity: Double? = null,
    val unit: String? = null,
    val gtin: String? = null,
    val price: Double,
    val regularPrice: Double? = null,
    val onOffer: Boolean,
    val offerText: String? = null,
    /** ISO date; only set for PENNY offers that start later (penny.json). */
    val offerValidFrom: String? = null,
    /** ISO date (YYYY-MM-DD); only PENNY provides it. */
    val offerValidUntil: String? = null,
    val url: String? = null,
    val imageUrl: String? = null,
    val history: List<PricePoint> = emptyList(),
    /** Set by the app if [price] is from an offer that ended on this ISO date, not today's price. */
    @Transient val lastOffered: String? = null,
    /** Other item numbers of the same product (PENNY changes them), set by the app. */
    @Transient val aliases: List<String> = emptyList(),
)

private fun parseDay(day: String): LocalDate? = runCatching { LocalDate.parse(day) }.getOrNull()

/** True for an offer whose first day is after [today]. */
fun Product.startsAfter(today: LocalDate): Boolean =
    onOffer && offerValidFrom?.let(::parseDay)?.isAfter(today) == true

/** On offer today. Without dates (BILLA, SPAR) an offer runs as long as it is listed. */
fun Product.runsOn(today: LocalDate): Boolean {
    if (!onOffer || startsAfter(today)) return false
    return offerValidUntil?.let(::parseDay)?.isBefore(today) != true
}

/** True if [price] is what the product costs today: not an offer that starts later or is over. */
fun Product.isPriceOf(today: LocalDate): Boolean = lastOffered == null && !startsAfter(today)

/** True if [ids] contains this product under any of its item numbers. */
fun Product.isIn(ids: Set<String>): Boolean = id in ids || aliases.any { it in ids }

@Serializable
data class StoreStatus(val status: String, val count: Int? = null, val error: String? = null)

/** `meta.json`. Lists BILLA and PENNY only; SPAR is fetched by the app. */
@Serializable
data class Meta(val generatedAt: String, val stores: Map<StoreId, StoreStatus> = emptyMap())
