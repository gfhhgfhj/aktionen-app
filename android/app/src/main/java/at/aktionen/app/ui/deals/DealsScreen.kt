package at.aktionen.app.ui.deals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.ProductImage
import at.aktionen.app.ui.common.SectionTitle
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.rememberNotificationAccess
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.common.storeColors
import at.aktionen.app.ui.common.storeName
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.format.hourText
import at.aktionen.app.ui.theme.AppTheme
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DealsScreen(
    onOpenItem: (Long) -> Unit,
    viewModel: DealsViewModel = viewModel(factory = DealsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showNotOnOffer by rememberSaveable { mutableStateOf(false) }
    var storeFilter by rememberSaveable { mutableStateOf<StoreId?>(null) }
    val askForNotifications by viewModel.askForNotifications.collectAsStateWithLifecycle()
    val notifyHour by viewModel.notifyHour.collectAsStateWithLifecycle()
    // Allowed or not, the card has done its job once the question was answered.
    val notificationAccess = rememberNotificationAccess(onResult = { viewModel.dismissNotificationPrompt() })

    PullToRefreshBox(
        isRefreshing = state.refreshing && !state.loading,
        onRefresh = viewModel::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val content = state.content
            when {
                state.loading -> item { Loading(stringResource(R.string.deals_loading)) }
                content == null -> item {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        EmptyState(title = stringResource(R.string.data_error), body = null, icon = Icons.Filled.Info)
                        OutlinedButton(onClick = viewModel::refresh, modifier = Modifier.heightIn(min = 56.dp)) {
                            Text(stringResource(R.string.action_retry))
                        }
                    }
                }
                !state.hasWatchItems -> item {
                    EmptyState(
                        title = stringResource(R.string.deals_no_list_title),
                        body = stringResource(R.string.deals_empty_body),
                        icon = Icons.Filled.ShoppingCart,
                    )
                }
                else -> {
                    val stores = (content.deals + content.upcoming).map { it.product.store }.distinct().sorted()
                    val filter = storeFilter?.takeIf { it in stores && stores.size > 1 }
                    val deals = content.deals.filter { filter == null || it.product.store == filter }
                    val upcoming = content.upcoming.filter { filter == null || it.product.store == filter }

                    item(key = "summary") { Summary(state, content.deals) }
                    if (stores.size > 1) {
                        item(key = "filter") { StoreFilter(stores, filter, onSelect = { storeFilter = it }) }
                    }
                    if (askForNotifications && !notificationAccess.granted) {
                        item(key = "notify-prompt") {
                            NotificationPrompt(
                                hour = notifyHour,
                                onYes = notificationAccess.request,
                                onNo = viewModel::declineNotifications,
                            )
                        }
                    }
                    if (content.deals.isEmpty()) {
                        item(key = "empty") {
                            EmptyState(
                                title = stringResource(R.string.deals_empty_title),
                                body = stringResource(R.string.deals_none_on_offer_body),
                                icon = Icons.Filled.Star,
                            )
                        }
                    }
                    items(deals, key = { it.product.id }) { deal ->
                        DealCardView(
                            deal,
                            onClick = { deal.forItemIds.firstOrNull()?.let(onOpenItem) },
                            modifier = Modifier.animateItem(),
                        )
                    }
                    if (upcoming.isNotEmpty()) {
                        item(key = "soon-header") { SectionTitle(stringResource(R.string.deals_coming_soon), Modifier.animateItem()) }
                        items(upcoming, key = { "soon-${it.product.id}-${it.startsOn}" }) { deal ->
                            DealCardView(
                                deal,
                                onClick = { deal.forItemIds.firstOrNull()?.let(onOpenItem) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                    if (content.notOnOffer.isNotEmpty()) {
                        item(key = "not-header") {
                            NotOnOfferHeader(
                                count = content.notOnOffer.size,
                                expanded = showNotOnOffer,
                                onToggle = { showNotOnOffer = !showNotOnOffer },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (showNotOnOffer) {
                            val last = content.notOnOffer.lastIndex
                            itemsIndexed(content.notOnOffer, key = { _, e -> "not-${e.item.id}" }) { i, entry ->
                                NotOnOfferRow(
                                    entry,
                                    shape = groupShape(i, last),
                                    onClick = { onOpenItem(entry.item.id) },
                                    modifier = Modifier.animateItem(),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Rounded outer corners for a group of rows stacked closely together. */
fun groupShape(index: Int, last: Int): Shape {
    val big = 24.dp
    val small = 6.dp
    return RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomStart = if (index == last) big else small,
        bottomEnd = if (index == last) big else small,
    )
}

/** "3 Aktionen · du sparst € 1,72", when it was updated, and any problems. */
@Composable
private fun Summary(state: DealsUiState, deals: List<DealCard>) {
    val locale = displayLocale()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (deals.isNotEmpty()) {
            val saving = deals.sumOf { d -> d.product.regularPrice?.let { (it - d.product.price).coerceAtLeast(0.0) } ?: 0.0 }
            val count = pluralStringResource(R.plurals.notif_summary_title, deals.size, deals.size)
            val save = stringResource(R.string.deals_you_save, Formats.price(saving, locale))
            Text(
                if (saving >= 0.01) "$count · $save" else count,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
        state.generatedAt?.let {
            Text(updatedText(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.sparLoading) NoteCard(stringResource(R.string.deals_spar_loading))
        if (state.refreshFailed) NoteCard(stringResource(R.string.deals_refresh_failed))
        state.missingStores.forEach { NoteCard(stringResource(R.string.deals_store_missing, storeName(it))) }
    }
}

@Composable
private fun NoteCard(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.medium)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onTertiaryContainer)
    }
}

/** "Alle · BILLA · SPAR · PENNY": pills in the stores' colors. */
@Composable
private fun StoreFilter(stores: List<StoreId>, selected: StoreId?, onSelect: (StoreId?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        FilterPill(
            text = stringResource(R.string.filter_all),
            selected = selected == null,
            selectedColors = MaterialTheme.colorScheme.onSurface to MaterialTheme.colorScheme.surface,
            onClick = { onSelect(null) },
        )
        stores.forEach { store ->
            FilterPill(
                text = storeName(store),
                selected = selected == store,
                selectedColors = storeColors(store),
                onClick = { onSelect(if (selected == store) null else store) },
            )
        }
    }
}

@Composable
private fun FilterPill(text: String, selected: Boolean, selectedColors: Pair<Color, Color>, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) selectedColors.first else AppTheme.colors.card,
        contentColor = if (selected) selectedColors.second else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.heightIn(min = 48.dp),
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 20.dp), contentAlignment = Alignment.Center) {
            Text(text, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold)
        }
    }
}

/** "Zuletzt aktualisiert: heute 07:00" / "gestern" / date. */
@Composable
private fun updatedText(instant: Instant): String {
    val locale = displayLocale()
    val zone = ZoneId.systemDefault()
    val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(instant.atZone(zone))
    val day = instant.atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (day) {
        today -> stringResource(R.string.deals_updated_today, time)
        today.minusDays(1) -> stringResource(R.string.deals_updated_yesterday, time)
        else -> stringResource(R.string.deals_updated_date, Formats.shortDate(day, locale, stringResource(R.string.date_pattern_short)))
    }
}

/**
 * Compact card: photo on the left; name, price and store + validity on the
 * right; the discount as a red pill in the corner.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DealCardView(deal: DealCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = deal.product
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.large,
        color = AppTheme.colors.card,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ProductImage(p.imageUrl, size = 64.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Text(
                        displayName(p),
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    deal.discountPercent?.let { DiscountPill(it, Modifier.padding(start = 8.dp)) }
                }
                PriceRow(p)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    StoreBadge(p.store)
                    sizeText(p)?.let {
                        Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Validity(deal)
                }
                deal.condition?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscountPill(percent: Int, modifier: Modifier = Modifier) {
    Text(
        Formats.percent(-percent, displayLocale()),
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onPrimary,
        maxLines = 1,
        modifier = modifier
            .background(MaterialTheme.colorScheme.primary, CircleShape)
            .padding(horizontal = 8.dp, vertical = 2.dp),
    )
}

/** "ab Do, 17.12." for upcoming, "Nur noch 2 Tage" when it ends soon, else "bis Sa, 19.12.". */
@Composable
private fun Validity(deal: DealCard) {
    val locale = displayLocale()
    val pattern = stringResource(R.string.date_pattern_short)
    val starts = deal.startsOn
    val until = deal.validUntil
    when {
        starts != null -> Text(
            stringResource(R.string.deal_from, Formats.shortDate(starts, locale, pattern)),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onTertiaryContainer,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.tertiaryContainer, CircleShape)
                .padding(horizontal = 10.dp, vertical = 2.dp),
        )
        until != null -> {
            val days = ChronoUnit.DAYS.between(LocalDate.now(), until).toInt()
            if (days in 0..2) {
                Text(
                    if (days == 0) stringResource(R.string.deal_ends_today) else pluralStringResource(R.plurals.deal_days_left, days, days),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.tertiary,
                )
            } else {
                Text(
                    stringResource(R.string.deal_until, Formats.shortDate(until, locale, pattern)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PriceRow(p: Product) {
    val locale = displayLocale()
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(Formats.price(p.price, locale), style = MaterialTheme.typography.titleLarge)
        p.regularPrice?.let { regular ->
            val formatted = Formats.price(regular, locale)
            val spoken = stringResource(R.string.deal_instead_of, formatted)
            Text(
                formatted,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 2.dp).semantics { contentDescription = spoken },
            )
        }
    }
}

@Composable
private fun NotOnOfferHeader(count: Int, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Surface(
        onClick = onToggle,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.fillMaxWidth().padding(top = 12.dp),
    ) {
        Row(
            Modifier.heightIn(min = 56.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                stringResource(R.string.deals_not_on_offer, count),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(if (expanded) R.string.action_hide else R.string.action_show),
                modifier = Modifier.rotate(angle),
            )
        }
    }
}

@Composable
private fun NotOnOfferRow(entry: NotOnOffer, shape: Shape, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    val cheapest = entry.cheapest
    Surface(
        onClick = onClick,
        shape = shape,
        color = AppTheme.colors.card,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.heightIn(min = 72.dp).padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProductImage(cheapest?.imageUrl, size = 52.dp)
            Column(Modifier.weight(1f)) {
                Text(entry.item.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    if (cheapest == null) {
                        stringResource(R.string.deals_no_price)
                    } else {
                        stringResource(R.string.deals_price_at, Formats.price(cheapest.price, locale), storeName(cheapest.store))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The friendly question before Android's own permission dialog. */
@Composable
private fun NotificationPrompt(hour: Int, onYes: () -> Unit, onNo: () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.notif_prompt_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.notif_prompt_body, hourText(hour)), style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(top = 4.dp)) {
                Button(onClick = onYes, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.notif_prompt_yes))
                }
                OutlinedButton(onClick = onNo, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(stringResource(R.string.notif_prompt_no), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}
