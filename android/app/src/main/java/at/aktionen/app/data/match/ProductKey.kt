package at.aktionen.app.data.match

import at.aktionen.app.data.model.Product

/**
 * What stays the same when PENNY offers a product again: brand, name and
 * size. PENNY's item number changes almost every time, so a ticked product is
 * recognised by this key. Port of `productKey` in scraper/src/known.ts.
 */
fun productKey(p: Product): String {
    val brand = TextNorm.normalize(p.brand.orEmpty()).replace(" ", "")
    val name = TextNorm.normalize(p.name).replace(" ", "")
    val full = if (brand in name) name else brand + name
    return "$full|${p.quantity ?: ""}${p.unit.orEmpty()}"
}
