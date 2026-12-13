package at.aktionen.app.ui.detail

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.deals.Loading
import at.aktionen.app.ui.deals.discountPercent
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.offerCondition
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * One list item: its products side by side (grouped by store, cheapest
 * marked), and below the 90-day price curve of the product tapped.
 */
@Composable
fun ItemDetailScreen(itemId: Long) {
    val viewModel: ItemDetailViewModel = viewModel(key = "detail-$itemId", factory = ItemDetailViewModel.factory(itemId))
    val state by viewModel.state.collectAsStateWithLifecycle()
    when (val s = state) {
        DetailState.Loading -> Loading(stringResource(R.string.deals_loading))
        DetailState.Gone -> Text(
            stringResource(R.string.detail_gone),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(24.dp),
        )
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
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            Text(detail.item.label, style = MaterialTheme.typography.headlineSmall)
        }
        item {
            Text(stringResource(R.string.detail_prices_now), style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
        }
        if (rows.isEmpty()) {
            item { Text(stringResource(R.string.deals_no_price), style = MaterialTheme.typography.bodyLarge) }
        }
        items(rows, key = { it.product.id }) { row ->
            ProductRow(row, selected = row.product.id == selected?.product?.id, onSelect = { selectedId = row.product.id })
        }
        if (detail.missing > 0) {
            item {
                Text(
                    pluralStringResource(R.plurals.detail_missing, detail.missing, detail.missing),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (selected != null) {
            item { HistorySection(selected, today, canChoose = rows.size > 1) }
        }
    }
}

@Composable
private fun ProductRow(row: DetailRow, selected: Boolean, onSelect: () -> Unit) {
    val p = row.product
    val locale = displayLocale()
    val shownInChart = stringResource(R.string.detail_selected)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .semantics { if (selected) contentDescription = shownInChart },
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StoreBadge(p.store)
                sizeText(p)?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 10.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(Formats.price(p.price, locale), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            Text(displayName(p), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                if (row.onOffer) {
                    discountPercent(p)?.let {
                        Text(
                            Formats.percent(-it, locale),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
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
                } else {
                    Text(stringResource(R.string.detail_normal_price), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (row.cheapest) {
                    Spacer(Modifier.weight(1f))
                    Text(
                        stringResource(R.string.detail_cheapest),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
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
                if (extra.isNotEmpty()) Text(extra, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun HistorySection(row: DetailRow, today: LocalDate, canChoose: Boolean) {
    val locale = displayLocale()
    val series = priceSeries(row.product, today)
    Column(Modifier.fillMaxWidth().padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(R.string.detail_history), style = MaterialTheme.typography.titleMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StoreBadge(row.product.store)
            Text(displayName(row.product), style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (canChoose) {
            Text(stringResource(R.string.detail_tap_hint), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (series == null) {
            Text(stringResource(R.string.detail_no_history), style = MaterialTheme.typography.bodyLarge)
            return@Column
        }
        // A curve needs some days of data; until then, say so instead of an empty chart.
        val days = java.time.temporal.ChronoUnit.DAYS.between(series.from, series.to)
        if (series.points.size > 1 || days >= 7) PriceChart(series, Modifier.padding(top = 8.dp))
        val text = if (days < 7) {
            stringResource(R.string.detail_history_growing)
        } else {
            val lowest = series.lowest
            val date = DateTimeFormatter.ofPattern(stringResource(R.string.date_pattern_short), locale).format(LocalDate.parse(lowest.date))
            stringResource(R.string.detail_lowest, Formats.price(lowest.price, locale), date)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}
