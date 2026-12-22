package at.aktionen.app.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.model.runsOn
import at.aktionen.app.data.model.startsAfter
import at.aktionen.app.ui.deals.discountPercent
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.theme.AppTheme
import at.aktionen.app.ui.theme.PriceFont
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

private val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")

/** Offers follow the shops' calendar, not the phone's time zone. */
fun viennaToday(): LocalDate = LocalDate.now(VIENNA)

private val PriceStyle = TextStyle(
    fontFamily = PriceFont,
    fontWeight = FontWeight.Black,
    lineHeight = 0.8.em,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** "1,24" with small raised cents, like a shelf label. Read out as "€ 1,24". */
@Composable
fun PriceText(value: Double, size: TextUnit, color: Color, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    val spoken = Formats.price(value, locale)
    val (euros, cents) = Formats.priceParts(value, locale)
    Row(modifier.clearAndSetSemantics { contentDescription = spoken }, verticalAlignment = Alignment.Top) {
        Text(euros, style = PriceStyle, fontSize = size, color = color, maxLines = 1, softWrap = false)
        Text(cents, style = PriceStyle, fontSize = size * 0.62f, color = color, maxLines = 1, softWrap = false)
    }
}

/** A price as large as fits into the available width, but at most [max]. */
@Composable
fun FittedPrice(value: Double, max: TextUnit, color: Color, modifier: Modifier = Modifier) {
    val digits = Formats.priceParts(value, displayLocale()).first.length - 1
    BoxWithConstraints(modifier) {
        val fits = with(LocalDensity.current) { (maxWidth / (0.80f + 0.46f * digits)).toSp() }
        PriceText(value, if (fits < max) fits else max, color)
    }
}

/** The photo with the store's name on a strip in the store's color underneath. */
@Composable
fun ProductTile(url: String?, store: StoreId, size: Dp, modifier: Modifier = Modifier) {
    val (bg, fg) = storeColors(store)
    val big = size >= 120.dp
    val shape = RoundedCornerShape(if (big) 20.dp else 14.dp)
    val outline = if (big || isSystemInDarkTheme()) Modifier else Modifier.border(1.dp, AppTheme.colors.hairline, shape)
    Column(
        modifier.width(size).clip(shape).background(AppTheme.colors.photo).then(outline),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        ProductImage(url, size = size - if (big) 20.dp else 22.dp, modifier = Modifier.padding(vertical = 2.dp))
        Text(
            storeName(store),
            style = if (big) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.ExtraBold,
            color = fg,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth().background(bg).padding(vertical = if (big) 3.dp else 1.dp),
        )
    }
}

/** Small label with square-ish corners: "-50 %", "Aktion", "ab Do, 24.12.". */
@Composable
fun Pill(text: String, background: Color, color: Color, modifier: Modifier = Modifier, narrow: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        fontFamily = if (narrow) PriceFont else MaterialTheme.typography.labelMedium.fontFamily,
        fontSize = if (narrow) 21.sp else MaterialTheme.typography.labelMedium.fontSize,
        fontWeight = FontWeight.ExtraBold,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = modifier.background(background, MaterialTheme.shapes.extraSmall).padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

@Composable
fun DiscountPill(p: Product) {
    val pct = discountPercent(p)
    Pill(
        if (pct != null) Formats.percent(-pct, displayLocale()) else stringResource(R.string.add_on_offer),
        background = MaterialTheme.colorScheme.primary,
        color = MaterialTheme.colorScheme.onPrimary,
        narrow = pct != null,
    )
}

@Composable
fun OldPrice(value: Double, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, style: TextStyle = MaterialTheme.typography.bodyMedium) {
    val formatted = Formats.price(value, displayLocale())
    val spoken = stringResource(R.string.deal_instead_of, formatted)
    Text(
        formatted,
        style = style,
        textDecoration = TextDecoration.LineThrough,
        color = color,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.semantics { contentDescription = spoken },
    )
}

@Composable
fun shortDate(date: LocalDate): String = Formats.shortDate(date, displayLocale(), stringResource(R.string.date_pattern_short))

@Composable
fun shortDate(iso: String?): String? = iso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }?.let { shortDate(it) }

/** Whether an offer that ends on [until] should be marked as ending soon (today, 1 or 2 days). */
fun endsSoon(until: LocalDate, today: LocalDate = viennaToday()): Boolean = ChronoUnit.DAYS.between(today, until) in 0..2

/** Right side of a card: the price, and under it what kind of price it is. */
@Composable
fun PriceColumn(p: Product, showOldPrice: Boolean = true) {
    val today = viennaToday()
    val runs = p.runsOn(today)
    val later = p.startsAfter(today)
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        PriceText(p.price, 42.sp, if (p.lastOffered != null) soft else MaterialTheme.colorScheme.onSurface)
        when {
            runs -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showOldPrice) p.regularPrice?.let { OldPrice(it) }
                DiscountPill(p)
            }
            later -> Pill(
                stringResource(R.string.deal_from, shortDate(p.offerValidFrom).orEmpty()),
                background = MaterialTheme.colorScheme.tertiaryContainer,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            p.lastOffered != null -> Text(stringResource(R.string.price_last), style = MaterialTheme.typography.labelMedium, color = soft)
        }
    }
}

/**
 * The card every list uses: photo tile, name, price on the right, and
 * [details] below the name. With a large font setting the details get the
 * full width under the price instead, so they don't wrap word by word.
 */
@Composable
fun ProductCard(
    p: Product,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    interaction: Modifier = Modifier,
    color: Color = AppTheme.colors.card,
    border: BorderStroke? = null,
    showOldPrice: Boolean = true,
    onPhoto: (@Composable () -> Unit)? = null,
    details: @Composable ColumnScope.() -> Unit = {},
) {
    val wideDetails = LocalDensity.current.fontScale > 1.2f
    Surface(shape = MaterialTheme.shapes.large, color = color, border = border, modifier = modifier.fillMaxWidth()) {
        Row(
            interaction.padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                ProductTile(p.imageUrl, p.store, size = 84.dp)
                if (onPhoto != null) Box(Modifier.align(Alignment.TopStart).padding(4.dp)) { onPhoto() }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)
                        subtitle?.let { CardLine(it) }
                        if (!wideDetails) details()
                    }
                    Box(Modifier.padding(top = 4.dp)) { PriceColumn(p, showOldPrice) }
                }
                if (wideDetails) details()
            }
        }
    }
}

@Composable
fun CardLine(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, strong: Boolean = false) {
    Text(text, style = if (strong) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium, color = color)
}

/** "€ 0,83 pro l": price per litre, kilo or piece, when the size is known. */
@Composable
fun unitPriceText(p: Product): String? {
    val amount = p.quantity?.takeIf { it > 0 } ?: return null
    val unit = when (p.unit) {
        "l" -> "l"
        "kg" -> "kg"
        "stk" -> stringResource(R.string.unit_piece)
        else -> return null
    }
    if (p.unit == "stk" && amount <= 1.0) return null
    return stringResource(R.string.unit_price, Formats.price(p.price / amount, displayLocale()), unit)
}

/** "Alle · BILLA · SPAR · PENNY". */
@Composable
fun StoreFilter(stores: List<StoreId>, selected: StoreId?, onSelect: (StoreId?) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(stringResource(R.string.filter_all), selected == null, MaterialTheme.colorScheme.onSurface to MaterialTheme.colorScheme.surface) { onSelect(null) }
        stores.forEach { store ->
            FilterChip(storeName(store), selected == store, storeColors(store)) { onSelect(if (selected == store) null else store) }
        }
    }
}

@Composable
private fun FilterChip(text: String, isSelected: Boolean, selectedColors: Pair<Color, Color>, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) selectedColors.first else AppTheme.colors.card,
        contentColor = if (isSelected) selectedColors.second else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.heightIn(min = 48.dp).semantics { selected = isSelected },
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** A white price tag with a punched hole, as in the app icon. */
@Composable
fun PriceTag(value: Double, oldPrice: Double?, modifier: Modifier = Modifier) {
    val hole = AppTheme.colors.band
    Box(modifier) {
        Canvas(Modifier.matchParentSize()) {
            val r = 10.dp.toPx()
            val nose = 28.dp.toPx()
            // Drawn slightly smaller with a thick round-joined outline: that rounds the corners.
            val path = Path().apply {
                moveTo(r + nose, r)
                lineTo(size.width - r, r)
                lineTo(size.width - r, size.height - r)
                lineTo(r + nose, size.height - r)
                lineTo(r, size.height / 2)
                close()
            }
            drawPath(path, Color.White, style = Fill)
            drawPath(path, Color.White, style = Stroke(width = r * 2, join = StrokeJoin.Round))
            // The ring makes it a punched hole; a plain dot reads like a decimal point.
            val center = Offset(21.dp.toPx(), size.height / 2)
            drawCircle(Color(0xFFD9C3BF), radius = 10.dp.toPx(), center = center)
            drawCircle(hole, radius = 6.dp.toPx(), center = center)
        }
        Column(Modifier.padding(start = 50.dp, end = 10.dp, top = 16.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            FittedPrice(value, 84.sp, AppTheme.colors.tagInk)
            if (oldPrice != null) OldPrice(oldPrice, color = Color(0xFF55413F), style = MaterialTheme.typography.bodyLarge)
        }
    }
}
