package at.aktionen.app.data.match

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.isIn
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs

/**
 * Text and size matching for the search and the watchlist (docs/SPEC.md,
 * "Matching"). Pure Kotlin, so it is unit tested on the JVM.
 */
object TextNorm {
    private val marks = Regex("\\p{Mn}+")
    private val nonAlnum = Regex("[^a-z0-9]+")

    /** "Coca-Cola Zero, Käse" → "coca cola zero kase": lowercase ASCII words. */
    fun normalize(text: String): String {
        val lower = text.lowercase(Locale.ROOT).replace("ß", "ss")
        val ascii = Normalizer.normalize(lower, Normalizer.Form.NFD).replace(marks, "")
        return ascii.replace(nonAlnum, " ").trim()
    }
}

/** A size in canonical units, as the scraper writes them: "l", "kg" or "stk". */
data class Quantity(val amount: Double, val unit: String) {
    fun sameAs(other: Quantity): Boolean = unit == other.unit && abs(amount - other.amount) < 0.0005
}

/** Port of `parseQuantity` in scraper/src/normalize.ts. */
object QuantityParser {
    private data class Alias(val unit: String, val factor: Double)

    private val aliases = mapOf(
        "l" to Alias("l", 1.0), "lt" to Alias("l", 1.0), "ltr" to Alias("l", 1.0), "liter" to Alias("l", 1.0),
        "cl" to Alias("l", 0.01), "ml" to Alias("l", 0.001),
        "kg" to Alias("kg", 1.0), "g" to Alias("kg", 0.001), "gr" to Alias("kg", 0.001),
        "gramm" to Alias("kg", 0.001), "dag" to Alias("kg", 0.01),
        "stk" to Alias("stk", 1.0), "st" to Alias("stk", 1.0), "stück" to Alias("stk", 1.0), "stueck" to Alias("stk", 1.0),
    )

    val pattern = Regex(
        "(?:(\\d+)\\s*[x×]\\s*)?(\\d+(?:[.,]\\d+)*)\\s*(kg|dag|gramm|gr|g|ml|cl|liter|ltr|lt|l|stück|stueck|stk|st)\\.?(?![a-zäöüß])",
        RegexOption.IGNORE_CASE,
    )

    /** "1,5l", "1.5 l", "1500ml" → 1.5 l; "6x0,5l" → 3 l. The last size in the text wins. */
    fun parse(text: String?): Quantity? {
        if (text.isNullOrBlank()) return null
        var last: Quantity? = null
        for (m in pattern.findAll(text)) {
            val (packRaw, numRaw, unitRaw) = m.destructured
            val unitKey = unitRaw.lowercase(Locale.ROOT)
            val alias = aliases[unitKey] ?: continue
            val pack = packRaw.toIntOrNull() ?: 1
            val amount = parseNumber(numRaw, unitKey) ?: continue
            if (amount <= 0) continue
            last = Quantity(Math.round(pack * amount * alias.factor * 1000) / 1000.0, alias.unit)
        }
        return last
    }

    private fun parseNumber(raw: String, unitKey: String): Double? {
        val thousands = Regex("^\\d{1,3}(\\.\\d{3})+$").matches(raw) && (unitKey == "g" || unitKey == "ml")
        val cleaned = if (thousands) raw.replace(".", "") else raw.replace(",", ".")
        return cleaned.toDoubleOrNull()
    }
}

/** A product prepared for fast searching: its normalized name and its size. */
class IndexedProduct(val product: Product) {
    val text: String = TextNorm.normalize(listOfNotNull(product.brand, product.name).joinToString(" "))

    /** Without spaces, so "cocacola" finds "Coca-Cola". */
    val compact: String = text.replace(" ", "")

    val quantity: Quantity? =
        if (product.quantity != null && product.unit != null) Quantity(product.quantity, product.unit)
        else QuantityParser.parse(product.name)
}

/**
 * What the user typed, e.g. "cola zero 1,5l": words that must all appear in
 * the name, plus an optional size that must equal the product's size.
 */
class SearchQuery private constructor(val tokens: List<String>, val quantity: Quantity?) {
    val isBlank: Boolean get() = tokens.isEmpty() && quantity == null

    fun matches(entry: IndexedProduct): Boolean {
        if (isBlank) return false
        if (quantity != null && entry.quantity?.sameAs(quantity) != true) return false
        return tokens.all { it in entry.text || it in entry.compact }
    }

    companion object {
        fun parse(raw: String): SearchQuery {
            val quantity = QuantityParser.parse(raw)
            val rest = if (quantity != null) raw.replace(QuantityParser.pattern, " ") else raw
            val tokens = TextNorm.normalize(rest).split(' ').filter { it.isNotEmpty() }.distinct()
            return SearchQuery(tokens, quantity)
        }
    }
}

/**
 * A watch item counts a product if it was ticked in the add flow, or (with
 * auto-match) if it matches the item's search words and was not left
 * unticked. That way new SPAR/PENNY offers are found later too.
 */
class WatchMatcher(val item: WatchItem) {
    private val query = SearchQuery.parse(item.query)
    private val picked = item.matchedProductIds.toHashSet()
    private val excluded = item.excludedProductIds.toHashSet()

    fun matches(entry: IndexedProduct): Boolean {
        if (entry.product.isIn(picked)) return true
        return item.autoMatch && !entry.product.isIn(excluded) && query.matches(entry)
    }
}

/** All products of one download, indexed for search. */
class SearchIndex(products: List<Product>) {
    val entries: List<IndexedProduct> = products.map(::IndexedProduct)

    /** Matches, the closest first: names starting with the first word, then shorter names. */
    fun search(query: SearchQuery): List<Product> {
        if (query.isBlank) return emptyList()
        val first = query.tokens.firstOrNull()
        return entries.asSequence()
            .filter { query.matches(it) }
            .sortedWith(
                compareBy<IndexedProduct>(
                    { if (first != null && (it.text.startsWith(first) || it.text.contains(" $first"))) 0 else 1 },
                    { it.text.length },
                    { it.text },
                ),
            )
            .map { it.product }
            .toList()
    }
}
