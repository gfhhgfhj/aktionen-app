package at.aktionen.app.ui.deals

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.ui.EmptyState
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.rememberNotificationAccess
import at.aktionen.app.ui.format.hourText
import at.aktionen.app.ui.common.storeName
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.common.sizeText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DealsScreen(
    onOpenItem: (Long) -> Unit,
    viewModel: DealsViewModel = viewModel(factory = DealsViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showNotOnOffer by rememberSaveable { mutableStateOf(false) }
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val content = state.content
            when {
                state.loading -> item { Loading(stringResource(R.string.deals_loading)) }
                content == null -> item {
                    Column {
                        Text(
                            stringResource(R.string.data_error),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(24.dp),
                        )
                        OutlinedButton(
                            onClick = viewModel::refresh,
                            modifier = Modifier.padding(horizontal = 24.dp).heightIn(min = 56.dp),
                        ) { Text(stringResource(R.string.action_retry)) }
                    }
                }
                !state.hasWatchItems -> item {
                    EmptyState(
                        title = stringResource(R.string.deals_no_list_title),
                        body = stringResource(R.string.deals_empty_body),
                    )
                }
                else -> {
                    item { StatusLines(state) }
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
                        item {
                            EmptyState(
                                title = stringResource(R.string.deals_empty_title),
                                body = stringResource(R.string.deals_none_on_offer_body),
                            )
                        }
                    }
                    items(content.deals, key = { it.product.id }) { deal -> DealCardView(deal, onClick = { deal.forItemIds.firstOrNull()?.let(onOpenItem) }) }
                    if (content.upcoming.isNotEmpty()) {
                        item(key = "soon-header") { SectionHeader(stringResource(R.string.deals_coming_soon)) }
                        items(content.upcoming, key = { "soon-${it.product.id}-${it.startsOn}" }) { deal ->
                            DealCardView(deal, onClick = { deal.forItemIds.firstOrNull()?.let(onOpenItem) })
                        }
                    }
                    if (content.notOnOffer.isNotEmpty()) {
                        item {
                            NotOnOfferHeader(
                                count = content.notOnOffer.size,
                                expanded = showNotOnOffer,
                                onToggle = { showNotOnOffer = !showNotOnOffer },
                            )
                        }
                        if (showNotOnOffer) {
                            items(content.notOnOffer, key = { "not-${it.item.id}" }) { entry -> NotOnOfferRow(entry, onClick = { onOpenItem(entry.item.id) }) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun Loading(text: String) {
    Row(
        Modifier.fillMaxWidth().padding(24.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(text, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun StatusLines(state: DealsUiState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        state.generatedAt?.let { Text(updatedText(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        if (state.sparLoading) {
            Text(stringResource(R.string.deals_spar_loading), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.refreshFailed) {
            Text(stringResource(R.string.deals_refresh_failed), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        state.missingStores.forEach { store ->
            Text(stringResource(R.string.deals_store_missing, storeName(store)), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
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
 * Compact card, four lines: store + size + discount, name, price, and the
 * condition / end date. Many cards should fit on one screen.
 */
@Composable
private fun DealCardView(deal: DealCard, onClick: () -> Unit) {
    val p = deal.product
    val locale = displayLocale()
    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth(),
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
                deal.discountPercent?.let {
                    Text(
                        Formats.percent(-it, locale),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
            Text(
                displayName(p),
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            PriceRow(p)
            val datePattern = stringResource(R.string.date_pattern_short)
            val from = deal.startsOn?.let { stringResource(R.string.deal_from, Formats.shortDate(it, locale, datePattern)) }
            val end = deal.validUntil?.let { stringResource(R.string.deal_until, Formats.shortDate(it, locale, datePattern)) }
            // Upcoming: "from Thu, 17 Dec" in the accent colour, then the end date.
            val until = end
            val highlight = from ?: deal.condition
            if (highlight != null || until != null) {
                val accent = MaterialTheme.colorScheme.primary
                Text(
                    buildAnnotatedString {
                        highlight?.let { withStyle(SpanStyle(color = accent, fontWeight = FontWeight.SemiBold)) { append(it) } }
                        if (highlight != null && until != null) append(" · ")
                        until?.let { append(it) }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun PriceRow(p: Product) {
    val locale = displayLocale()
    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(Formats.price(p.price, locale), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        p.regularPrice?.let { regular ->
            val formatted = Formats.price(regular, locale)
            val spoken = stringResource(R.string.deal_instead_of, formatted)
            Text(
                formatted,
                style = MaterialTheme.typography.bodyLarge,
                textDecoration = TextDecoration.LineThrough,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.semantics { contentDescription = spoken },
            )
        }
    }
}

@Composable
private fun NotOnOfferHeader(count: Int, expanded: Boolean, onToggle: () -> Unit) {
    Column {
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable(onClickLabel = stringResource(if (expanded) R.string.action_hide else R.string.action_show), onClick = onToggle),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.deals_not_on_offer, count), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Icon(if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown, contentDescription = null)
        }
    }
}

@Composable
private fun NotOnOfferRow(entry: NotOnOffer, onClick: () -> Unit) {
    val locale = displayLocale()
    Column(Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick).padding(vertical = 4.dp)) {
        Text(entry.item.label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
        val cheapest = entry.cheapest
        Text(
            if (cheapest == null) {
                stringResource(R.string.deals_no_price)
            } else {
                stringResource(R.string.deals_price_at, Formats.price(cheapest.price, locale), storeName(cheapest.store))
            },
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The friendly question before Android's own permission dialog. */
@Composable
private fun NotificationPrompt(hour: Int, onYes: () -> Unit, onNo: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(R.string.notif_prompt_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Text(
                stringResource(R.string.notif_prompt_body, hourText(hour)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onYes, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.notif_prompt_yes))
                }
                OutlinedButton(onClick = onNo, modifier = Modifier.heightIn(min = 56.dp)) {
                    Text(stringResource(R.string.notif_prompt_no), color = MaterialTheme.colorScheme.onPrimaryContainer)
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(text: String) {
    Column {
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
    }
}
