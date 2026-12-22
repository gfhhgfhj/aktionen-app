package at.aktionen.app.data

import at.aktionen.app.data.match.productKey
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.model.runsOn
import at.aktionen.app.data.model.startsAfter
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** data/penny.json: offers that start later, and every product as it was last on offer. */
@Serializable
data class PennyFile(val upcoming: List<Product> = emptyList(), val known: List<Product> = emptyList())

/**
 * PENNY's part of the catalog. PENNY only publishes offers, so this joins
 * today's offers, the ones that start later, and products that were on offer
 * before (marked with [Product.lastOffered]). Each product appears once per
 * state; all item numbers it ever had are kept in [Product.aliases], so a
 * tick from an earlier offer still finds it.
 */
fun mergePenny(today: LocalDate, listed: List<Product>, file: PennyFile, picked: List<Product>): List<Product> {
    val ours = picked.filter { it.store == StoreId.PENNY }
    // If PENNY couldn't be read today, the last known offers still tell what runs.
    val source = listed.ifEmpty { file.known }
    val running = (source + file.upcoming).filter { it.runsOn(today) }.distinctBy(::productKey)
    val later = file.upcoming.filter { it.startsAfter(today) }.distinctBy { productKey(it) to it.offerValidFrom }
    val shown = (running + later).mapTo(HashSet(), ::productKey)
    val before = (file.known + listed + file.upcoming + ours)
        .filter { productKey(it) !in shown }
        .sortedByDescending { it.offerValidUntil.orEmpty() }
        .distinctBy(::productKey)
        .map { it.copy(onOffer = false, offerText = null, lastOffered = it.offerValidUntil ?: today.toString()) }

    val ids = (listed + file.upcoming + file.known + ours).groupBy(::productKey) { it.id }
    return (running + later + before).distinctBy { it.id }
        .map { p -> p.copy(aliases = ids[productKey(p)].orEmpty().distinct() - p.id) }
}
