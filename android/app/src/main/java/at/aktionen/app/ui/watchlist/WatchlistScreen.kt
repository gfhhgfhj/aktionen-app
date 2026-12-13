package at.aktionen.app.ui.watchlist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.ui.LocalBottomBarSpace
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.ProductImage
import at.aktionen.app.ui.deals.groupShape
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = bottomSpace),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            item(key = "add") {
                Button(
                    onClick = onAdd,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 13.dp).heightIn(min = 56.dp),
                    contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(stringResource(R.string.watchlist_add))
                }
            }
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
                val last = list.lastIndex
                itemsIndexed(list, key = { _, row -> row.item.id }) { i, row ->
                    SwipeToDelete(
                        shape = groupShape(i, last),
                        onDelete = { onDelete(row.item) },
                        modifier = Modifier.animateItem(),
                    ) {
                        WatchItemRow(row, shape = groupShape(i, last), onOpen = { onOpenItem(row.item.id) }, onDelete = { onDelete(row.item) })
                    }
                }
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = bottomSpace))
    }
}

/** Swipe a row to the left to delete it (the bin button does the same). */
@Composable
private fun SwipeToDelete(shape: Shape, onDelete: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState()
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
private fun WatchItemRow(row: WatchRow, shape: Shape, onOpen: () -> Unit, onDelete: () -> Unit) {
    val item = row.item
    Surface(onClick = onOpen, shape = shape, color = AppTheme.colors.card, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.heightIn(min = 76.dp).padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ProductImage(row.imageUrl, size = 52.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f, fill = false))
                    if (row.onOffer) {
                        Text(
                            stringResource(R.string.add_on_offer),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .background(MaterialTheme.colorScheme.primary, CircleShape)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    if (item.matchedProductIds.isEmpty()) {
                        stringResource(R.string.watchlist_item_all, item.query)
                    } else {
                        pluralStringResource(R.plurals.watchlist_item_products, item.matchedProductIds.size, item.matchedProductIds.size)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.watchlist_delete, item.label),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
