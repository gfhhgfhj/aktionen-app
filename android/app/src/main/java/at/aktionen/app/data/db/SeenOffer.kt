package at.aktionen.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity

/**
 * An offer we already notified about, so each offer fires once per run. BILLA and
 * SPAR have no end date, so an offer is identified by product + price
 * (see docs/DECISIONS.md). [lastSeen] moves on while the offer runs, so the
 * same price after a break counts as a new offer.
 */
@Entity(tableName = "seen_offers", primaryKeys = ["productId", "price"])
data class SeenOffer(
    val productId: String,
    val price: Double,
    val validUntil: String? = null,
    @ColumnInfo(name = "firstSeen") val lastSeen: Long = System.currentTimeMillis(),
)
