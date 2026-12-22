package at.aktionen.app.ui.detail

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.flyer.FlyerOffer
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.match.WatchMatcher
import at.aktionen.app.data.model.PricePoint
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.isPriceOf
import at.aktionen.app.data.model.runsOn
import at.aktionen.app.ui.deals.withFlyerPrice
import java.time.LocalDate

/** One product of a watch item on the detail screen. */
data class DetailRow(val product: Product, val onOffer: Boolean, val cheapest: Boolean)

data class ItemDetail(
    val item: WatchItem,
    /** By store (BILLA, SPAR, PENNY), cheapest first within a store. */
    val rows: List<DetailRow>,
    /** Ticked products the data doesn't list right now. */
    val missing: Int,
)

fun buildDetail(item: WatchItem, index: SearchIndex, today: LocalDate, flyer: List<FlyerOffer> = emptyList()): ItemDetail {
    val matcher = WatchMatcher(item)
    val products = index.entries.filter { matcher.matches(it) }
        .map { it.product.withFlyerPrice(flyer, today) }
        .take(MAX_ROWS)
    val now = products.filter { it.isPriceOf(today) }
    val cheapestPrice = now.minOfOrNull { it.price }
    val rows = products
        .sortedWith(compareBy<Product>({ it.store.ordinal }, { it.price }, { it.name }))
        .map { DetailRow(it, it.runsOn(today), it.isPriceOf(today) && it.price == cheapestPrice && now.size > 1) }
    val listed = products.flatMapTo(HashSet()) { it.aliases + it.id }
    return ItemDetail(item, rows, item.matchedProductIds.count { it !in listed })
}

private const val MAX_ROWS = 30

/** A step line for the chart: the price from [from] to [to], one point per change. */
data class PriceSeries(val points: List<PricePoint>, val from: LocalDate, val to: LocalDate) {
    val min: Double get() = points.minOf { it.price }
    val max: Double get() = points.maxOf { it.price }
    val lowest: PricePoint get() = points.minBy { it.price }
}

/**
 * The last 90 days of [product]'s price as a step series ending today with
 * the current price. Null if there is no history at all.
 */
fun priceSeries(product: Product, today: LocalDate, days: Long = 90): PriceSeries? {
    val start = today.minusDays(days)
    val parsed = product.history.mapNotNull { pt ->
        runCatching { LocalDate.parse(pt.date) }.getOrNull()?.let { it to pt.price }
    }.sortedBy { it.first }
    if (parsed.isEmpty()) return null
    val before = parsed.lastOrNull { it.first < start }
    val inside = parsed.filter { !it.first.isBefore(start) && !it.first.isAfter(today) }
    val points = buildList {
        if (before != null && inside.firstOrNull()?.first != start) add(start to before.second)
        addAll(inside)
    }
    if (points.isEmpty()) return null
    return PriceSeries(points.map { PricePoint(it.first.toString(), it.second) }, points.first().first, today)
}

