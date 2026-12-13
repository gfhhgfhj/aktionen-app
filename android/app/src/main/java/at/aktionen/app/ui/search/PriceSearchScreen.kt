package at.aktionen.app.ui.search

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.add.SearchState
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.ProductImage
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.deals.discountPercent
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.groupShape
import at.aktionen.app.ui.deals.offerCondition
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.theme.AppTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PriceSearchScreen(viewModel: PriceSearchViewModel = viewModel(factory = PriceSearchViewModel.Factory)) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val watched by viewModel.watchedIds.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val bottomSpace = LocalBottomBarSpace.current
    var opened by remember { mutableStateOf<Product?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().imePadding()) {
            SearchField(query, viewModel::onQueryChange, onSearch = { keyboard?.hide() })
            when (val r = results) {
                SearchState.Loading -> Loading(stringResource(R.string.add_loading))
                SearchState.NoData -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(title = stringResource(R.string.data_error), body = null, icon = Icons.Filled.Info)
                    OutlinedButton(onClick = viewModel::retry, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                SearchState.TooShort -> EmptyState(
                    title = stringResource(R.string.search_start_title),
                    body = stringResource(R.string.search_start_body),
                    icon = Icons.Filled.Search,
                )
                SearchState.NoResults -> EmptyState(title = stringResource(R.string.add_no_results), body = null, icon = Icons.Filled.Search)
                is SearchState.Results -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottomSpace),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (r.sparLoading) item(key = "spar-loading") { SparStatus(stringResource(R.string.add_spar_loading), loading = true) }
                    if (r.sparFailed) item(key = "spar-failed") { SparStatus(stringResource(R.string.add_spar_failed), loading = false) }
                    r.groups.forEach { group ->
                        item(key = "h-${group.store}") {
                            StoreBadge(group.store, Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp).animateItem())
                        }
                        val last = group.products.lastIndex
                        itemsIndexed(group.products, key = { _, p -> p.id }) { i, p ->
                            PriceRow(
                                p,
                                onList = p.id in watched,
                                shape = groupShape(i, last),
                                onClick = { keyboard?.hide(); opened = p },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (group.more > 0) {
                            item(key = "m-${group.store}") {
                                Text(
                                    pluralStringResource(R.plurals.add_more_results, group.more, group.more),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomSpace))
    }

    opened?.let { product ->
        ModalBottomSheet(
            onDismissRequest = { opened = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = AppTheme.colors.card,
        ) {
            ProductSheet(
                product,
                onList = product.id in watched,
                onAdd = {
                    viewModel.addToList(product)
                    opened = null
                    scope.launch { snackbar.showSnackbar(context.getString(R.string.search_added, displayName(product))) }
                },
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, onSearch: () -> Unit) {
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = { Text(stringResource(R.string.search_placeholder)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.action_clear))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = AppTheme.colors.card,
            unfocusedContainerColor = AppTheme.colors.card,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        textStyle = MaterialTheme.typography.bodyLarge,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp),
    )
}

/** "€ 0,93 pro l": price per litre, kilo or piece, when the size is known. */
@Composable
private fun unitPriceText(p: Product): String? {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PriceRow(p: Product, onList: Boolean, shape: Shape, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    Surface(onClick = onClick, shape = shape, color = AppTheme.colors.card, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 68.dp).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProductImage(p.imageUrl, size = 48.dp)
            Column(Modifier.weight(1f)) {
                Text(displayName(p), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    sizeText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    unitPriceText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    if (onList) {
                        Icon(
                            Icons.Filled.Check,
                            contentDescription = stringResource(R.string.search_on_list),
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formats.price(p.price, locale), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                if (p.onOffer) OfferPill(p)
            }
        }
    }
}

@Composable
private fun OfferPill(p: Product) {
    val pct = discountPercent(p)
    Text(
        if (pct != null) Formats.percent(-pct, displayLocale()) else stringResource(R.string.add_on_offer),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.ExtraBold,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 8.dp, vertical = 1.dp),
    )
}

/** Big photo, price, price per unit, the offer, and "Auf meine Liste". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductSheet(p: Product, onList: Boolean, onAdd: () -> Unit) {
    val locale = displayLocale()
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProductImage(p.imageUrl, size = 160.dp)
        Text(displayName(p), style = MaterialTheme.typography.titleLarge)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            StoreBadge(p.store)
            sizeText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            unitPriceText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(Formats.price(p.price, locale), style = MaterialTheme.typography.headlineMedium)
            if (p.onOffer) {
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
                OfferPill(p)
            }
        }
        if (p.onOffer) {
            val until = p.offerValidUntil?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val extra = listOfNotNull(
                offerCondition(p.offerText),
                until?.let { stringResource(R.string.deal_until, Formats.shortDate(it, locale, stringResource(R.string.date_pattern_short))) },
            ).joinToString(" · ")
            if (extra.isNotEmpty()) {
                Text(extra, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            }
        }
        if (onList) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text(stringResource(R.string.search_on_list), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
            }
        } else {
            Button(onClick = onAdd, modifier = Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(min = 56.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(stringResource(R.string.search_add))
            }
        }
    }
}

@Composable
private fun SparStatus(text: String, loading: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StoreBadge(StoreId.SPAR)
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
