package at.aktionen.app.data

import at.aktionen.app.data.model.PricePoint
import at.aktionen.app.data.model.Product
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** Price history of one product: change points only (see scraper/src/history.ts). */
@Serializable
data class HistoryEntry(val lastSeen: String, val points: List<PricePoint>)

/**
 * Kotlin port of scraper/src/history.ts, used for SPAR, whose prices the
 * phone fetches itself (the scraper has no SPAR history).
 */
object PriceHistory {
    const val KEEP_DAYS = 90L

    /** Adds today's prices; a point is added only when the price changed. */
    fun record(history: Map<String, HistoryEntry>, products: List<Product>, today: LocalDate): Map<String, HistoryEntry> {
        val day = today.toString()
        val next = history.toMutableMap()
        for (p in products) {
            val points = next[p.id]?.points.orEmpty().toMutableList()
            val last = points.lastOrNull()
            if (last?.date == day) {
                points[points.lastIndex] = PricePoint(day, p.price)
                if (points.size >= 2 && points[points.lastIndex - 1].price == p.price) points.removeAt(points.lastIndex)
            } else if (last == null || last.price != p.price) {
                points += PricePoint(day, p.price)
            }
            next[p.id] = HistoryEntry(day, points)
        }
        return next
    }

    /**
     * Keeps the last [KEEP_DAYS] days; the last point before the window moves
     * to the window start. Products not seen for that long are dropped.
     */
    fun prune(history: Map<String, HistoryEntry>, today: LocalDate): Map<String, HistoryEntry> {
        val cutoff = today.minusDays(KEEP_DAYS).toString()
        return history.filterValues { it.lastSeen >= cutoff }.mapValues { (_, e) ->
            val inside = e.points.filter { it.date >= cutoff }
            val before = e.points.lastOrNull { it.date < cutoff }
            val points = if (before != null && inside.firstOrNull()?.date != cutoff) listOf(PricePoint(cutoff, before.price)) + inside else inside
            e.copy(points = points)
        }
    }
}
