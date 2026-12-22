package at.aktionen.app.ui.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxDefaults
import androidx.compose.material3.SwipeToDismissBoxState
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.model.runsOn
import at.aktionen.app.data.model.startsAfter
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.BandEnd
import at.aktionen.app.ui.common.CardLine
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.ProductCard
import at.aktionen.app.ui.common.shortDate
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.common.viennaToday
import at.aktionen.app.ui.theme.AppTheme
import kotlinx.coroutines.launch

@Composable
fun WatchlistScreen(
    onAdd: () -> Unit,
    onOpenItem: (Long) -> Unit,
    viewModel: WatchlistViewModel = viewModel(factory = WatchlistViewModel.Factory),
) {
    val rows by viewModel.rows.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val bottomSpace = LocalBottomBarSpace.current

    // Delete at once, with "Rückgängig" in a snackbar: no confirm dialog to get stuck in.
    val onDelete: (WatchItem) -> Unit = { item ->
        viewModel.delete(item)
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            val result = snackbar.showSnackbar(
                message = context.getString(R.string.watchlist_deleted, item.label),
                actionLabel = context.getString(R.string.action_undo),
                duration = SnackbarDuration.Long,
            )
            if (result == SnackbarResult.ActionPerformed) viewModel.restore(item)
        }
    }

    Box(Modifier.fillMaxSize()) {
        val list = rows
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = bottomSpace + 76.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(key = "band") { BandEnd(Modifier.padding(bottom = 6.dp)) }
            if (list != null && list.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        title = stringResource(R.string.watchlist_empty_title),
                        body = stringResource(R.string.watchlist_empty_body),
                        icon = Icons.AutoMirrored.Filled.List,
                    )
                }
            }
            if (list != null) {
                items(list, key = { it.item.id }) { row ->
                    SwipeToDelete(onDelete = { onDelete(row.item) }, modifier = Modifier.padding(horizontal = 16.dp).animateItem()) {
                        WatchItemRow(row, onOpen = { onOpenItem(row.item.id) })
                    }
                }
            }
        }
        Button(
            onClick = onAdd,
            shape = MaterialTheme.shapes.medium,
            elevation = ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = 16.dp, vertical = bottomSpace).fillMaxWidth().heightIn(min = 60.dp),
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(stringResource(R.string.watchlist_add), style = MaterialTheme.typography.titleMedium)
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomSpace + 68.dp))
    }
}

/** Swipe a row to the left to delete it (the product page has a button for it). */
@Composable
private fun SwipeToDelete(onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    // Not rememberSwipeToDismissBoxState: that one is saved per list item, so an
    // item brought back with "Rückgängig" would still be swiped away and be deleted again.
    val threshold = SwipeToDismissBoxDefaults.positionalThreshold
    val state = remember { SwipeToDismissBoxState(SwipeToDismissBoxValue.Settled, threshold) }
    val shape = MaterialTheme.shapes.large
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        onDismiss = { value -> if (value == SwipeToDismissBoxValue.EndToStart) onDelete() },
        backgroundContent = {
            // Only while swiping: at rest the red would show at the rounded corners.
            if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) {
                Box(
                    Modifier.fillMaxSize().clip(shape).background(MaterialTheme.colorScheme.primary).padding(end = 24.dp),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                }
            }
        },
        modifier = modifier,
    ) { content() }
}

@Composable
private fun WatchItemRow(row: WatchRow, onOpen: () -> Unit) {
    val item = row.item
    val p = row.product
    val count = if (item.matchedProductIds.isEmpty()) {
        stringResource(R.string.watchlist_item_all, item.query)
    } else {
        pluralStringResource(R.plurals.watchlist_products, item.matchedProductIds.size, item.matchedProductIds.size)
    }
    if (p == null) {
        Surface(onClick = onOpen, shape = MaterialTheme.shapes.large, color = AppTheme.colors.card, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp)) {
                Text(item.label, style = MaterialTheme.typography.titleMedium)
                CardLine(count)
            }
        }
        return
    }
    val today = viennaToday()
    ProductCard(p, item.label, subtitle = count, interaction = Modifier.clickable(role = Role.Button, onClick = onOpen), showOldPrice = false) {
        val until = shortDate(p.offerValidUntil)?.let { stringResource(R.string.deal_until, it) }
        val line = when {
            p.lastOffered != null -> stringResource(R.string.price_last_until, shortDate(p.lastOffered).orEmpty())
            p.runsOn(today) -> listOfNotNull(sizeText(p), until).joinToString(" · ")
            p.startsAfter(today) -> sizeText(p)
            else -> listOfNotNull(sizeText(p), stringResource(R.string.detail_normal_price)).joinToString(" · ")
        }
        line?.takeIf { it.isNotEmpty() }?.let { CardLine(it) }
    }
}
