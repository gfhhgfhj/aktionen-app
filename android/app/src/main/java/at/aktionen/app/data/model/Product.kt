package at.aktionen.app.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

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
    /** ISO date (YYYY-MM-DD); only PENNY provides it. */
    val offerValidUntil: String? = null,
    val url: String? = null,
    val imageUrl: String? = null,
    val history: List<PricePoint> = emptyList(),
)

@Serializable
data class StoreStatus(val status: String, val count: Int? = null, val error: String? = null)

/** `meta.json`. Lists BILLA and PENNY only; SPAR is fetched by the app. */
@Serializable
data class Meta(val generatedAt: String, val stores: Map<StoreId, StoreStatus> = emptyMap())
