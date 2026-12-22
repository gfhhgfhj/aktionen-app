package at.aktionen.app.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.isIn
import at.aktionen.app.data.model.startsAfter
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.add.SearchState
import at.aktionen.app.ui.common.BandSearch
import at.aktionen.app.ui.common.CardLine
import at.aktionen.app.ui.common.DiscountPill
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.OldPrice
import at.aktionen.app.ui.common.PriceText
import at.aktionen.app.ui.common.ProductCard
import at.aktionen.app.ui.common.ProductTile
import at.aktionen.app.ui.common.SearchResults
import at.aktionen.app.ui.common.shortDate
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.common.unitPriceText
import at.aktionen.app.ui.common.viennaToday
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.offerCondition
import at.aktionen.app.ui.theme.AppTheme
import kotlinx.coroutines.launch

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
            BandSearch(query, viewModel::onQueryChange, stringResource(R.string.search_placeholder), onSearch = { keyboard?.hide() })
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
                is SearchState.Results -> SearchResults(r, bottomSpace) { p, modifier ->
                    PriceRow(p, onList = p.isIn(watched), onClick = { keyboard?.hide(); opened = p }, modifier = modifier)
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
                onList = product.isIn(watched),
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
private fun PriceRow(p: Product, onList: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ProductCard(p, displayName(p), modifier, subtitle = sizeText(p), interaction = Modifier.clickable(role = Role.Button, onClick = onClick), showOldPrice = false) {
        if (p.lastOffered != null) {
            CardLine(stringResource(R.string.price_last_until, shortDate(p.lastOffered).orEmpty()))
        } else {
            val condition = if (p.onOffer) offerCondition(p.offerText) else null
            if (condition != null) CardLine(condition, strong = true, color = MaterialTheme.colorScheme.primary)
            unitPriceText(p)?.let { CardLine(it) }
        }
        if (onList) CardLine("✓ " + stringResource(R.string.search_on_list), strong = true, color = MaterialTheme.colorScheme.secondary)
    }
}

/** Big photo, price, price per unit, the offer, and "Auf meine Liste". */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductSheet(p: Product, onList: Boolean, onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 24.dp, end = 24.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProductTile(p.imageUrl, p.store, size = 170.dp)
        Text(displayName(p), style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            sizeText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            unitPriceText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PriceText(p.price, 64.sp, if (p.lastOffered != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
            if (p.onOffer) {
                p.regularPrice?.let { OldPrice(it) }
                DiscountPill(p)
            }
        }
        val extra = if (p.lastOffered != null) {
            stringResource(R.string.price_last_until, shortDate(p.lastOffered).orEmpty())
        } else if (p.onOffer) {
            val from = if (p.startsAfter(viennaToday())) shortDate(p.offerValidFrom)?.let { stringResource(R.string.deal_from, it) } else null
            val until = shortDate(p.offerValidUntil)?.let { stringResource(R.string.deal_until, it) }
            listOfNotNull(offerCondition(p.offerText), from, until).joinToString(" · ")
        } else {
            ""
        }
        if (extra.isNotEmpty()) CardLine(extra, strong = true, color = if (p.lastOffered != null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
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

