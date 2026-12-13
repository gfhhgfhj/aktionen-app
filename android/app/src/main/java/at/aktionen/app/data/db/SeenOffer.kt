package at.aktionen.app.data.db

import androidx.room.Entity

/**
 * An offer we already notified about, so each offer fires once. BILLA and
 * SPAR have no end date, so an offer is identified by product + price
 * (see docs/DECISIONS.md).
 */
@Entity(tableName = "seen_offers", primaryKeys = ["productId", "price"])
data class SeenOffer(
    val productId: String,
    val price: Double,
    val validUntil: String? = null,
    val firstSeen: Long = System.currentTimeMillis(),
)
