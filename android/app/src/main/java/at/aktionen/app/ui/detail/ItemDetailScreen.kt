package at.aktionen.app.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.isPriceOf
import at.aktionen.app.data.model.startsAfter
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.BandEnd
import at.aktionen.app.ui.common.CardLine
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.FittedPrice
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.ProductCard
import at.aktionen.app.ui.common.ProductTile
import at.aktionen.app.ui.common.SectionTitle
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.shortDate
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.common.unitPriceText
import at.aktionen.app.ui.deals.cheapestOf
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.offerCondition
import at.aktionen.app.ui.deals.representative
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
fun ItemDetailScreen(itemId: Long, onTitle: (String) -> Unit, onEdit: () -> Unit, onDone: () -> Unit) {
    val viewModel: ItemDetailViewModel = viewModel(key = "detail-$itemId", factory = ItemDetailViewModel.factory(itemId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askRemove by rememberSaveable { mutableStateOf(false) }
    val label = (state as? DetailState.Ready)?.detail?.item?.label
    LaunchedEffect(label) { if (label != null) onTitle(label) }

    if (askRemove && label != null) {
        AlertDialog(
            onDismissRequest = { askRemove = false },
            title = { Text(stringResource(R.string.watchlist_remove_question, label), style = MaterialTheme.typography.titleLarge) },
            confirmButton = {
                TextButton(onClick = { askRemove = false; viewModel.remove(onDone) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_remove)) }
            },
            dismissButton = {
                TextButton(onClick = { askRemove = false }, modifier = Modifier.heightIn(min = 48.dp)) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    when (val s = state) {
        DetailState.Loading -> Loading(stringResource(R.string.deals_loading))
        DetailState.Gone -> EmptyState(title = stringResource(R.string.detail_gone), body = null, icon = Icons.Filled.Info)
        is DetailState.Ready -> DetailContent(s.detail, s.today, onEdit = onEdit, onRemove = { askRemove = true })
    }
}

@Composable
private fun DetailContent(detail: ItemDetail, today: LocalDate, onEdit: () -> Unit, onRemove: () -> Unit) {
    val rows = detail.rows
    // Chart shows the tapped product; first an offer, else the cheapest.
    var selectedId by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = rows.firstOrNull { it.product.id == selectedId }
        ?: rows.firstOrNull { it.onOffer }
        ?: rows.firstOrNull { it.cheapest }
        ?: rows.firstOrNull()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = LocalBottomBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "header") { Header(rows, today, detail.perUnit) }
        item(key = "now") { SectionTitle(stringResource(R.string.detail_prices_now), side) }
        if (rows.isEmpty()) {
            item { Text(stringResource(R.string.deals_no_price), style = MaterialTheme.typography.bodyLarge, modifier = side) }
        }
        items(rows, key = { it.product.id }) { row ->
            ProductRow(
                row,
                today = today,
                perUnit = detail.perUnit,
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
                    modifier = side,
                )
            }
        }
        if (selected != null) {
            item(key = "history") { HistorySection(selected, today, canChoose = rows.size > 1, modifier = side) }
        }
        item(key = "edit") {
            OutlinedButton(onClick = onEdit, shape = MaterialTheme.shapes.medium, modifier = side.padding(top = 14.dp).fillMaxWidth().heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.watchlist_edit))
            }
        }
        item(key = "remove") {
            OutlinedButton(onClick = onRemove, shape = MaterialTheme.shapes.medium, modifier = side.fillMaxWidth().heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.watchlist_remove))
            }
        }
    }
}

private val side = Modifier.padding(horizontal = 16.dp)

/** The red header: photo, best price today, where and until when. */
@Composable
private fun Header(rows: List<DetailRow>, today: LocalDate, perUnit: String?) {
    val p = cheapestOf(rows.map { it.product }.filter { it.isPriceOf(today) })
        ?: representative(rows.map { it.product }, today)
        ?: return BandEnd()
    BandEnd {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            ProductTile(p.imageUrl, p.store, size = 146.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val note = when {
                    p.lastOffered != null -> stringResource(R.string.price_last)
                    p.startsAfter(today) -> stringResource(R.string.deal_from, shortDate(p.offerValidFrom).orEmpty())
                    else -> cheapestText(perUnit)
                }
                Text(note.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.onBand)
                FittedPrice(p.price, 92.sp, AppTheme.colors.onBand)
                val until = shortDate(p.lastOffered ?: p.offerValidUntil)?.let { stringResource(R.string.deal_until, it) }
                Text(listOfNotNull(sizeText(p), unitPriceText(p).takeIf { perUnit != null }, until).joinToString(" · "), style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.onBandSoft)
            }
        }
    }
}

@Composable
private fun ProductRow(row: DetailRow, today: LocalDate, perUnit: String?, selected: Boolean, onSelect: () -> Unit) {
    val p = row.product
    val shownInChart = stringResource(R.string.detail_selected)
    ProductCard(
        p,
        displayName(p),
        side.semantics { if (selected) stateDescription = shownInChart },
        subtitle = sizeText(p),
        interaction = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        when {
            p.lastOffered != null -> CardLine(stringResource(R.string.price_last_until, shortDate(p.lastOffered).orEmpty()))
            row.onOffer || p.startsAfter(today) -> {
                offerCondition(p.offerText)?.let { CardLine(it, strong = true, color = MaterialTheme.colorScheme.primary) }
                shortDate(p.offerValidUntil)?.let { CardLine(stringResource(R.string.deal_until, it)) }
            }
            else -> CardLine(stringResource(R.string.detail_normal_price))
        }
        if (perUnit != null && p.isPriceOf(today)) unitPriceText(p)?.let { CardLine(it) }
        if (row.cheapest) CardLine(cheapestText(perUnit), strong = true, color = MaterialTheme.colorScheme.secondary)
    }
}

/** "Am günstigsten", or "Am günstigsten pro l" if the sizes differ. */
@Composable
private fun cheapestText(perUnit: String?): String = when (perUnit) {
    null -> stringResource(R.string.detail_cheapest)
    "stk" -> stringResource(R.string.detail_cheapest_per, stringResource(R.string.unit_piece))
    else -> stringResource(R.string.detail_cheapest_per, perUnit)
}

@Composable
private fun HistorySection(row: DetailRow, today: LocalDate, canChoose: Boolean, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    val series = priceSeries(row.product, today, flyer = row.flyer)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                modifier = Modifier.padding(start = 4.dp),
            )
        }
    }
}
