package at.aktionen.app.data.flyer

import at.aktionen.app.data.match.Quantity
import at.aktionen.app.data.match.TextNorm
import at.aktionen.app.data.model.Product

/**
 * Does a flyer offer (marktguru) mean one of our products? Flyers don't use
 * the shops' product numbers, so: same store, same brand, same size, and
 * either "div. Sorten" (any flavour) or one of the product's own words
 * ("Zero") in the offer text. A BILLA flyer link to the exact product wins.
 */
object FlyerMatcher {
    /** "div. Sorten", "versch. Sorten", "verschiedene Sorten", "Sortiment" … */
    private val anyFlavour = Regex("""\b(sorten|sortiment)\b""")
    /** Words that say nothing about the variant. */
    private val filler = setOf(
        "der", "die", "das", "und", "oder", "od", "mit", "ohne", "fur", "von", "bei", "je",
        "flasche", "flaschen", "dose", "dosen", "pet", "glas", "packung", "pkg", "stk", "stuck",
        "liter", "ml", "kg", "div", "versch", "verschiedene", "mw", "ew", "ewf",
    )

    fun matches(offer: FlyerOffer, product: Product): Boolean {
        if (offer.store != product.store) return false
        if (offer.linkedProductId != null && offer.linkedProductId == product.id) return true
        if (!sameBrand(offer, product)) return false
        if (!sameSize(offer, product)) return false
        val text = TextNorm.normalize(listOfNotNull(offer.brand, offer.name, offer.description).joinToString(" "))
        if (anyFlavour.containsMatchIn(text)) return true
        val words = variantWords(product)
        if (words.isEmpty()) return true
        val textWords = text.split(' ').toSet()
        return words.any { it in textWords }
    }

    private fun sameBrand(offer: FlyerOffer, product: Product): Boolean {
        val brand = offer.brand?.let(TextNorm::normalize)?.replace(" ", "")?.takeIf { it.isNotEmpty() } ?: return false
        val ours = TextNorm.normalize(listOfNotNull(product.brand, product.name).joinToString(" ")).replace(" ", "")
        return brand in ours
    }

    private fun sameSize(offer: FlyerOffer, product: Product): Boolean {
        val a = offer.volume ?: return false
        val u = offer.unit ?: return false
        val b = product.quantity ?: return false
        val pu = product.unit ?: return false
        return Quantity(a, u).sameAs(Quantity(b, pu))
    }

    /** "Coca Cola Zero Zucker 1,5l" → {zero, zucker}: the name minus brand, size and filler. */
    internal fun variantWords(product: Product): Set<String> {
        val brandWords = TextNorm.normalize(product.brand.orEmpty()).split(' ').toSet()
        return TextNorm.normalize(product.name).split(' ')
            .filter { it.length > 2 && it !in brandWords && it !in filler && it.none(Char::isDigit) }
            .toSet()
    }
}
