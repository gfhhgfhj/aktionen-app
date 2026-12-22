package at.aktionen.app.ui.deals

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.update.UpdateState
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.BandEnd
import at.aktionen.app.ui.common.CardLine
import at.aktionen.app.ui.common.DiscountPill
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.PriceTag
import at.aktionen.app.ui.common.PriceText
import at.aktionen.app.ui.common.ProductCard
import at.aktionen.app.ui.common.ProductTile
import at.aktionen.app.ui.common.SectionTitle
import at.aktionen.app.ui.common.StoreFilter
import at.aktionen.app.ui.common.endsSoon
import at.aktionen.app.ui.common.rememberNotificationAccess
import at.aktionen.app.ui.common.shortDate
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.common.storeName
import at.aktionen.app.ui.common.viennaToday
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.format.hourText
import at.aktionen.app.ui.theme.AppTheme
import at.aktionen.app.ui.theme.PriceFont
import at.aktionen.app.ui.update.UpdateCard
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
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
    val update by viewModel.update.collectAsStateWithLifecycle()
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
            contentPadding = PaddingValues(bottom = LocalBottomBarSpace.current),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val content = state.content
            val hasDeals = content != null && state.hasWatchItems && content.deals.isNotEmpty()
            if (!hasDeals) item(key = "band") { BandEnd() }
            val updateCard = {
                if (update != UpdateState.None) {
                    item(key = "update") { UpdateCard(update, onUpdate = viewModel::installUpdate, modifier = side.padding(top = 6.dp)) }
                }
            }
            if (!hasDeals) updateCard()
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

                    val open: (DealCard) -> Unit = { deal -> deal.forItemIds.firstOrNull()?.let(onOpenItem) }

                    if (hasDeals) item(key = "hero") { Hero(deals.firstOrNull(), content.deals, onOpen = open) }
                    if (hasDeals) updateCard()
                    if (stores.size > 1) {
                        item(key = "filter") { StoreFilter(stores, filter, onSelect = { storeFilter = it }, modifier = side.padding(top = 6.dp)) }
                    }
                    item(key = "notes") { Notes(state, side) }
                    if (askForNotifications && !notificationAccess.granted) {
                        item(key = "notify-prompt") {
                            NotificationPrompt(
                                modifier = side,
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
                    items(deals.drop(1), key = { it.product.id }) { deal ->
                        DealRow(deal, onClick = { open(deal) }, modifier = side.animateItem())
                    }
                    if (upcoming.isNotEmpty()) {
                        item(key = "soon-header") { SectionTitle(stringResource(R.string.deals_coming_soon), side.animateItem()) }
                        items(upcoming, key = { "soon-${it.product.id}-${it.startsOn}" }) { deal ->
                            UpcomingRow(deal, onClick = { open(deal) }, modifier = side.animateItem())
                        }
                    }
                    if (content.notOnOffer.isNotEmpty()) {
                        item(key = "not-header") {
                            NotOnOfferHeader(
                                count = content.notOnOffer.size,
                                expanded = showNotOnOffer,
                                onToggle = { showNotOnOffer = !showNotOnOffer },
                                modifier = side.animateItem(),
                            )
                        }
                        if (showNotOnOffer) {
                            items(content.notOnOffer, key = { "not-${it.item.id}" }) { entry ->
                                NotOnOfferRow(entry, onClick = { onOpenItem(entry.item.id) }, modifier = side.animateItem())
                            }
                        }
                    }
                    state.generatedAt?.let {
                        item(key = "updated") {
                            Text(
                                updatedText(it),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = side.padding(start = 4.dp, top = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** Side margin of everything below the red header. */
private val side = Modifier.padding(horizontal = 16.dp)

/** The red header: how many offers, what they save, and the best one as a poster. */
@Composable
private fun Hero(best: DealCard?, all: List<DealCard>, onOpen: (DealCard) -> Unit) {
    val locale = displayLocale()
    val saving = all.sumOf { d -> d.product.regularPrice?.let { (it - d.product.price).coerceAtLeast(0.0) } ?: 0.0 }
    val count = pluralStringResource(R.plurals.notif_summary_title, all.size, all.size)
    val save = stringResource(R.string.deals_you_save, Formats.price(saving, locale))
    BandEnd {
        Text(
            if (saving >= 0.01) "$count · $save" else count,
            style = MaterialTheme.typography.titleSmall,
            color = AppTheme.colors.onBandSoft,
        )
        if (best != null) {
            val p = best.product
            Column(Modifier.padding(top = 14.dp).clip(MaterialTheme.shapes.large).clickable(role = Role.Button) { onOpen(best) }, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    ProductTile(p.imageUrl, p.store, size = 146.dp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PriceTag(p.price, p.regularPrice, Modifier.widthIn(max = 210.dp).fillMaxWidth())
                        validityText(best)?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = AppTheme.colors.onBand) }
                    }
                }
                Column {
                    Text(displayName(p), style = MaterialTheme.typography.titleLarge, color = AppTheme.colors.onBand)
                    val cheaper = best.discountPercent?.let { stringResource(R.string.deal_cheaper, Formats.percent(it, locale)) }
                    Text(
                        listOfNotNull(sizeText(p), best.condition, cheaper).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium,
                        color = AppTheme.colors.onBandSoft,
                    )
                }
            }
        }
    }
}

/** "Nur noch 2 Tage" when it ends soon, else "bis Sa, 19.12."; null if unknown. */
@Composable
private fun validityText(deal: DealCard): String? {
    val until = deal.validUntil ?: return null
    if (!endsSoon(until)) return stringResource(R.string.deal_until, shortDate(until))
    val days = ChronoUnit.DAYS.between(viennaToday(), until).toInt()
    return if (days == 0) stringResource(R.string.deal_ends_today) else pluralStringResource(R.plurals.deal_days_left, days, days)
}

@Composable
private fun DealRow(deal: DealCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ProductCard(deal.product, displayName(deal.product), modifier, subtitle = sizeText(deal.product), interaction = Modifier.clickable(role = Role.Button, onClick = onClick)) {
        deal.condition?.let { CardLine(it, strong = true, color = MaterialTheme.colorScheme.primary) }
        validityText(deal)?.let {
            val soon = deal.validUntil?.let { d -> endsSoon(d) } == true
            CardLine(it, strong = soon, color = if (soon) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** An offer that starts later, with its first day as a calendar leaf. */
@Composable
private fun UpcomingRow(deal: DealCard, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = deal.product
    val start = deal.startsOn ?: return
    val spoken = stringResource(R.string.deal_from, shortDate(start))
    Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
        Row(Modifier.padding(start = 10.dp, end = 14.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            CalendarLeaf(start, Modifier.clearAndSetSemantics { contentDescription = spoken })
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(displayName(p), style = MaterialTheme.typography.titleMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
                CardLine(listOfNotNull(storeName(p.store), sizeText(p), deal.condition).joinToString(" · "))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                PriceText(p.price, 42.sp, MaterialTheme.colorScheme.onSurface)
                if (deal.discountPercent != null) DiscountPill(p)
            }
        }
    }
}

@Composable
private fun CalendarLeaf(date: LocalDate, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    val ink = MaterialTheme.colorScheme.onTertiaryContainer
    Column(
        modifier.widthIn(min = 64.dp).background(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.shapes.small).padding(horizontal = 6.dp, vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale).removeSuffix("."), style = MaterialTheme.typography.labelMedium, color = ink)
        Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.headlineLarge, fontFamily = PriceFont, fontSize = 38.sp, lineHeight = 36.sp, color = ink)
        Text(DateTimeFormatter.ofPattern("MMM", locale).format(date), style = MaterialTheme.typography.labelSmall, color = ink)
    }
}

/** Problems worth knowing about: nothing is shown when all is well. */
@Composable
private fun Notes(state: DealsUiState, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.sparLoading) NoteCard(stringResource(R.string.deals_spar_loading))
        if (state.refreshFailed) NoteCard(stringResource(R.string.deals_refresh_failed))
        state.missingStores.forEach { NoteCard(stringResource(R.string.deals_store_missing, storeName(it))) }
    }
}

@Composable
private fun NotOnOfferRow(entry: NotOnOffer, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val p = entry.cheapest
    if (p != null) {
        ProductCard(p, entry.item.label, modifier, subtitle = sizeText(p), interaction = Modifier.clickable(role = Role.Button, onClick = onClick)) {
            p.lastOffered?.let { CardLine(stringResource(R.string.price_last_until, shortDate(it).orEmpty())) }
        }
    } else {
        Surface(onClick = onClick, shape = MaterialTheme.shapes.large, color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(entry.item.label, style = MaterialTheme.typography.titleMedium)
                CardLine(stringResource(R.string.deals_no_price))
            }
        }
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

@Composable
private fun NotOnOfferHeader(count: Int, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val angle by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Surface(
        onClick = onToggle,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier.padding(top = 6.dp).fillMaxWidth(),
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

/** The friendly question before Android's own permission dialog. */
@Composable
private fun NotificationPrompt(hour: Int, onYes: () -> Unit, onNo: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.fillMaxWidth(),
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
