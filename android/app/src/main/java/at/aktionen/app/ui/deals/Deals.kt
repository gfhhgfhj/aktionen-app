package at.aktionen.app.ui.deals

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.flyer.FlyerMatcher
import at.aktionen.app.data.flyer.FlyerOffer
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.match.TextNorm
import at.aktionen.app.data.match.WatchMatcher
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.isPriceOf
import at.aktionen.app.data.model.runsOn
import at.aktionen.app.data.model.startsAfter
import java.time.LocalDate
import kotlin.math.roundToInt

/** One offer card on the home screen. */
data class DealCard(
    val product: Product,
    /** Discount in percent (30 for -30 %), or null if the store gives none (e.g. "1+1 gratis"). */
    val discountPercent: Int?,
    /** The store's condition without the percentage, e.g. "ab 2 Packungen". */
    val condition: String?,
    /** Watch item labels this offer belongs to. */
    val forItems: List<String>,
    /** Ids of those watch items (the card opens the first one's detail). */
    val forItemIds: List<Long> = emptyList(),
    /** Last day of the offer: the store's date (PENNY) or the flyer's (BILLA, SPAR). */
    val validUntil: LocalDate? = null,
    /** Set for an upcoming offer: its first day (after today). */
    val startsOn: LocalDate? = null,
)

/** A watch item with nothing on offer, with its cheapest known regular price. */
data class NotOnOffer(val item: WatchItem, val cheapest: Product?)

data class DealsContent(
    val deals: List<DealCard>,
    val notOnOffer: List<NotOnOffer>,
    /** Upcoming offers for the list, soonest first. */
    val upcoming: List<DealCard> = emptyList(),
)

private val leadingPercent = Regex("^\\s*[-−]\\s*(\\d+)\\s*%\\s*")

/** Discount from the prices, else from the store's text ("-25% ab 2 Packungen"). */
fun discountPercent(product: Product): Int? {
    val regular = product.regularPrice
    if (regular != null && regular > product.price) {
        return ((1 - product.price / regular) * 100).roundToInt().takeIf { it > 0 }
    }
    return product.offerText?.let { leadingPercent.find(it)?.groupValues?.get(1)?.toIntOrNull() }
}

/** "-50% Bei 2 Flaschen je" → "Bei 2 Flaschen"; "-30%" → null. */
fun offerCondition(offerText: String?): String? =
    offerText?.replaceFirst(leadingPercent, "")?.trim()?.trimStart(',', ' ')?.removeSuffix(" je")?.takeIf { it.isNotEmpty() }

/**
 * The home screen: every current offer of a watch item, best discount
 * first (offers without a percentage last), and the items with no offer.
 */
fun buildDeals(
    items: List<WatchItem>,
    index: SearchIndex,
    today: LocalDate,
    flyer: List<FlyerOffer> = emptyList(),
): DealsContent {
    val day = today.toString()
    val runningFlyer = flyer.filter { it.from <= day && it.to >= day }
    val upcomingFlyer = flyer.filter { it.from > day }
    val upcoming = LinkedHashMap<String, DealCard>()
    val labelsByOffer = LinkedHashMap<String, MutableList<String>>()
    val idsByOffer = HashMap<String, MutableList<Long>>()
    val offerProducts = HashMap<String, Product>()
    val notOnOffer = mutableListOf<NotOnOffer>()

    for (item in items) {
        val matcher = WatchMatcher(item)
        val matched = index.entries.filter { matcher.matches(it) }.map { it.product }
        // PENNY lists its next offers itself.
        val later = matched.filter { it.startsAfter(today) }
        for (p in later) {
            val key = "${p.id}|${p.offerValidFrom}"
            val prev = upcoming[key]
            upcoming[key] = prev?.copy(forItems = prev.forItems + item.label, forItemIds = prev.forItemIds + item.id)
                ?: upcomingCard(p, item, p.offerValidFrom!!, p.offerValidUntil)
        }
        for (offer in upcomingFlyer) {
            if (later.any { FlyerMatcher.matches(offer, it) }) continue
            val product = matched.firstOrNull { FlyerMatcher.matches(offer, it) } ?: continue
            // One card per product and start day (BILLA + BILLA PLUS flyers are often the same offer).
            val key = "${product.id}|${offer.from}"
            val prev = upcoming[key]
            if (prev != null && item.id in prev.forItemIds) continue
            upcoming[key] = prev?.copy(forItems = prev.forItems + item.label, forItemIds = prev.forItemIds + item.id)
                ?: upcomingCard(flyerPrice(product, offer), item, offer.from, offer.to)
        }
        // Online offers, plus flyer-only offers running today (BILLA often has
        // a flyer price the online shop doesn't show, e.g. Cola 1,5 l -50 %).
        val online = matched.filter { it.runsOn(today) }
        val onlineIds = online.mapTo(HashSet()) { it.id }
        val fromFlyer = matched.filter { it.id !in onlineIds }
            .map { it.withFlyerPrice(runningFlyer, today) }
            .filter { it.runsOn(today) }
        val offers = online + fromFlyer
        if (offers.isEmpty()) {
            val cheapest = cheapestOf(matched.filter { it.isPriceOf(today) })
                ?: cheapestOf(matched.filter { it.lastOffered != null })
            // An item that only has an upcoming offer is already shown there.
            if (cheapest != null || later.isEmpty()) notOnOffer += NotOnOffer(item, cheapest)
        }
        for (p in offers) {
            offerProducts[p.id] = p
            labelsByOffer.getOrPut(p.id) { mutableListOf() } += item.label
            idsByOffer.getOrPut(p.id) { mutableListOf() } += item.id
        }
    }

    val deals = labelsByOffer.map { (id, labels) ->
        val p = offerProducts.getValue(id)
        val until = p.offerValidUntil?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: runningFlyer.filter { FlyerMatcher.matches(it, p) }.minOfOrNull { it.to }?.let(LocalDate::parse)
        DealCard(p, discountPercent(p), offerCondition(p.offerText), labels, idsByOffer[id].orEmpty(), validUntil = until)
    }.sortedWith(compareBy<DealCard>({ -(it.discountPercent ?: -1) }, { it.product.name }))

    val soon = upcoming.values.sortedWith(compareBy<DealCard>({ it.startsOn }, { -(it.discountPercent ?: -1) }))
    return DealsContent(deals, notOnOffer, soon)
}

/**
 * Name with the brand in front when the store's name leaves it out: PENNY
 * writes "Original, Zero od. Fanta" with brand "Coca-Cola".
 */
fun displayName(product: Product): String {
    val brand = product.brand?.trim().orEmpty()
    if (brand.isEmpty()) return product.name
    val name = TextNorm.normalize(product.name)
    val brandWords = TextNorm.normalize(brand).split(' ')
    return if (brandWords.any { it.length > 2 && it in name }) product.name else "$brand ${product.name}"
}

/**
 * The product at today's flyer price when the flyer is cheaper and the online
 * shop shows no offer: BILLA often has flyer prices its shop doesn't (e.g.
 * Cola 1,5 l -50 %). An offer without an end date gets the flyer's. Otherwise
 * the product unchanged.
 */
fun Product.withFlyerPrice(flyer: List<FlyerOffer>, today: LocalDate): Product {
    if (startsAfter(today)) return this
    if (runsOn(today)) {
        if (offerValidUntil != null || flyer.isEmpty()) return this
        val now = today.toString()
        val until = flyer.filter { it.from <= now && it.to >= now && FlyerMatcher.matches(it, this) }.minOfOrNull { it.to }
        return if (until != null) copy(offerValidUntil = until) else this
    }
    val usual = if (lastOffered != null) regularPrice ?: price else price
    val day = today.toString()
    val offer = flyer
        .filter { it.from <= day && it.to >= day && it.price < usual && FlyerMatcher.matches(it, this) }
        .minByOrNull { it.price } ?: return this
    return flyerPrice(this, offer)
}

/** Our product at a flyer's price, valid until the flyer's last day. */
private fun flyerPrice(product: Product, offer: FlyerOffer): Product =
    product.copy(
        price = offer.price,
        regularPrice = offer.oldPrice ?: if (product.lastOffered != null) product.regularPrice else product.price,
        onOffer = true,
        offerText = null,
        offerValidFrom = null,
        offerValidUntil = offer.to,
        lastOffered = null,
    )

private fun upcomingCard(product: Product, item: WatchItem, from: String, to: String?): DealCard = DealCard(
    product = product,
    discountPercent = discountPercent(product),
    condition = offerCondition(product.offerText),
    forItems = listOf(item.label),
    forItemIds = listOf(item.id),
    validUntil = to?.let(LocalDate::parse),
    startsOn = LocalDate.parse(from),
)

/**
 * The product that stands for a list item in "Meine Liste": the best running
 * offer, else the cheapest price today, else what comes next or was last.
 */
fun representative(products: List<Product>, today: LocalDate): Product? =
    products.filter { it.runsOn(today) }.maxWithOrNull(compareBy<Product>({ discountPercent(it) ?: 0 }, { -it.price }))
        ?: cheapestOf(products.filter { it.isPriceOf(today) })
        ?: products.filter { it.startsAfter(today) }.minByOrNull { it.offerValidFrom.orEmpty() }
        ?: cheapestOf(products)

/**
 * The unit ("l", "kg", "stk") to compare these products by, if their sizes
 * differ and all are known. Null: the plain prices can be compared.
 */
fun comparableUnit(products: List<Product>): String? {
    val unit = products.map { it.unit }.distinct().singleOrNull() ?: return null
    if (products.any { (it.quantity ?: 0.0) <= 0.0 }) return null
    return unit.takeIf { products.distinctBy { it.quantity }.size > 1 }
}

/** The best value: per litre/kilo/piece if the sizes differ, else the lowest price. */
fun cheapestOf(products: List<Product>): Product? {
    val perUnit = comparableUnit(products) != null
    return products.minByOrNull { if (perUnit) it.price / it.quantity!! else it.price }
}
