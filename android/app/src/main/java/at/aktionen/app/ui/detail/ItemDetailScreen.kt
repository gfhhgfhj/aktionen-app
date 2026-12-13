package at.aktionen.app.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.ProductImage
import at.aktionen.app.ui.common.SectionTitle
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.common.storeName
import at.aktionen.app.ui.deals.discountPercent
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.groupShape
import at.aktionen.app.ui.deals.offerCondition
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.theme.AppTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * One list item: a header with its photo and best price, its products side
 * by side (grouped by store, cheapest marked), and the 90-day price curve of
 * the product tapped.
 */
@Composable
fun ItemDetailScreen(itemId: Long) {
    val viewModel: ItemDetailViewModel = viewModel(key = "detail-$itemId", factory = ItemDetailViewModel.factory(itemId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val s = state) {
        DetailState.Loading -> Loading(stringResource(R.string.deals_loading))
        DetailState.Gone -> EmptyState(title = stringResource(R.string.detail_gone), body = null, icon = Icons.Filled.Info)
        is DetailState.Ready -> DetailContent(s.detail, s.today)
    }
}

@Composable
private fun DetailContent(detail: ItemDetail, today: LocalDate) {
    val rows = detail.rows
    // Chart shows the tapped product; first an offer, else the cheapest.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = rows.firstOrNull { it.product.id == selectedId }
        ?: rows.firstOrNull { it.onOffer }
        ?: rows.firstOrNull { it.cheapest }
        ?: rows.firstOrNull()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = LocalBottomBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        item(key = "header") { Header(detail, selected) }
        item(key = "now") { SectionTitle(stringResource(R.string.detail_prices_now)) }
        if (rows.isEmpty()) {
            item { Text(stringResource(R.string.deals_no_price), style = MaterialTheme.typography.bodyLarge) }
        }
        val last = rows.lastIndex
        itemsIndexed(rows, key = { _, r -> r.product.id }) { i, row ->
            ProductRow(
                row,
                shape = groupShape(i, last),
                selected = rows.size > 1 && row.product.id == selected?.product?.id,
                onSelect = { selectedId = row.product.id },
            )
        }
        if (detail.missing > 0) {
            item {
                Text(
                    pluralStringResource(R.plurals.detail_missing, detail.missing, detail.missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, top = 6.dp),
                )
            }
        }
        if (selected != null) {
            item(key = "history") { HistorySection(selected, today, canChoose = rows.size > 1) }
        }
    }
}

/** Big photo, the list item's name and where it is cheapest right now. */
@Composable
private fun Header(detail: ItemDetail, selected: DetailRow?) {
    val locale = displayLocale()
    val best = detail.rows.minByOrNull { it.product.price }?.product
    Surface(shape = MaterialTheme.shapes.extraLarge, color = AppTheme.colors.card, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProductImage(selected?.product?.imageUrl ?: best?.imageUrl, size = 104.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(detail.item.label, style = MaterialTheme.typography.headlineSmall)
                if (best != null) {
                    Text(
                        stringResource(R.string.detail_best, Formats.price(best.price, locale), storeName(best.store)),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.shapes.small)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductRow(row: DetailRow, shape: Shape, selected: Boolean, onSelect: () -> Unit) {
    val p = row.product
    val locale = displayLocale()
    val shownInChart = stringResource(R.string.detail_selected)
    Surface(
        shape = shape,
        color = AppTheme.colors.card,
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { if (selected) contentDescription = shownInChart },
    ) {
        Row(
            Modifier
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .heightIn(min = 72.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProductImage(p.imageUrl, size = 52.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(displayName(p), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    StoreBadge(p.store)
                    sizeText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (row.cheapest) {
                        Text(
                            stringResource(R.string.detail_cheapest),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                                .padding(horizontal = 10.dp, vertical = 2.dp),
                        )
                    }
                }
                // Condition and end date get their own line, so nothing is cut off.
                if (row.onOffer) {
                    val until = p.offerValidUntil?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                    val extra = listOfNotNull(
                        offerCondition(p.offerText),
                        until?.let { stringResource(R.string.deal_until, Formats.shortDate(it, locale, stringResource(R.string.date_pattern_short))) },
                    ).joinToString(" · ")
                    if (extra.isNotEmpty()) {
                        Text(extra, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                    }
                } else {
                    Text(stringResource(R.string.detail_normal_price), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(Formats.price(p.price, locale), style = MaterialTheme.typography.titleLarge)
                if (row.onOffer) {
                    discountPercent(p)?.let {
                        Text(
                            Formats.percent(-it, locale),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                    p.regularPrice?.let { regular ->
                        val formatted = Formats.price(regular, locale)
                        val spoken = stringResource(R.string.deal_instead_of, formatted)
                        Text(
                            formatted,
                            style = MaterialTheme.typography.bodyMedium,
                            textDecoration = TextDecoration.LineThrough,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.semantics { contentDescription = spoken },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySection(row: DetailRow, today: LocalDate, canChoose: Boolean) {
    val locale = displayLocale()
    val series = priceSeries(row.product, today)
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(stringResource(R.string.detail_history))
        Surface(shape = MaterialTheme.shapes.large, color = AppTheme.colors.card, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StoreBadge(row.product.store)
                    Text(displayName(row.product), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (series == null) {
                    Text(stringResource(R.string.detail_no_history), style = MaterialTheme.typography.bodyLarge)
                } else {
                    // A curve needs some days of data; until then, say so instead of an empty chart.
                    val days = ChronoUnit.DAYS.between(series.from, series.to)
                    if (series.points.size > 1 || days >= 7) PriceChart(series, Modifier.padding(top = 8.dp))
                    val text = if (days < 7) {
                        stringResource(R.string.detail_history_growing)
                    } else {
                        val lowest = series.lowest
                        val date = DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern_short), locale).format(LocalDate.parse(lowest.date))
                        stringResource(R.string.detail_lowest, Formats.price(lowest.price, locale), date)
                    }
                    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (canChoose) {
            Text(
                stringResource(R.string.detail_tap_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp),
            )
        }
    }
}
