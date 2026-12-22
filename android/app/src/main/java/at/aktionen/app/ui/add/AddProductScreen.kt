package at.aktionen.app.ui.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.isIn
import at.aktionen.app.ui.common.BandSearch
import at.aktionen.app.ui.common.CardLine
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.ProductCard
import at.aktionen.app.ui.common.SearchResults
import at.aktionen.app.ui.common.shortDate
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.theme.AppTheme

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun AddProductScreen(
    onDone: () -> Unit,
    /** The list item whose products to change; null adds a new one. */
    itemId: Long? = null,
    viewModel: AddProductViewModel = viewModel(factory = AddProductViewModel.factory(itemId)),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val ticked by viewModel.ticked.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val pinned by viewModel.pinned.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { if (itemId == null) focus.requestFocus() }
    val showSave = !WindowInsets.isImeVisible

    Box(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxSize()) {
            BandSearch(
                query,
                viewModel::onQueryChange,
                stringResource(R.string.add_search_label),
                onSearch = { keyboard?.hide() },
                modifier = Modifier.focusRequester(focus),
            )

            // While editing, the ticked products stay in view whatever the search finds.
            val found = results
            val shown = if (pinned.isNotEmpty() && (found == SearchState.TooShort || found == SearchState.NoResults)) SearchState.Results(emptyList()) else found
            when (val r = shown) {
                SearchState.Loading -> Loading(stringResource(R.string.add_loading))
                SearchState.NoData -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(title = stringResource(R.string.data_error), body = null, icon = Icons.Filled.Info)
                    OutlinedButton(onClick = viewModel::retry, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                SearchState.TooShort -> EmptyState(title = stringResource(R.string.add_start_hint), body = null, icon = Icons.Filled.Search)
                SearchState.NoResults -> EmptyState(title = stringResource(R.string.add_no_results), body = null, icon = Icons.Filled.Search)
                is SearchState.Results -> SearchResults(
                    r,
                    bottomSpace = if (showSave) 96.dp else 16.dp,
                    hint = stringResource(if (found == SearchState.NoResults) R.string.add_no_results else R.string.add_pick_hint),
                    pinned = pinned,
                ) { p, modifier -> ResultRow(p, checked = p.isIn(ticked), onToggle = { viewModel.toggle(p) }, modifier = modifier) }
            }
        }

        // While typing, the keyboard needs the room: Save appears once it closes.
        AnimatedVisibility(
            visible = showSave,
            enter = scaleIn(initialScale = 0.9f),
            exit = scaleOut(targetScale = 0.9f),
            modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp),
        ) {
            Button(
                onClick = { keyboard?.hide(); viewModel.save(onDone) },
                enabled = (itemId != null || query.trim().length >= 2) && ticked.isNotEmpty(),
                elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth().heightIn(min = 60.dp),
            ) {
                if (ticked.isNotEmpty()) Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                Text(
                    if (ticked.isEmpty()) stringResource(R.string.add_save_none)
                    else pluralStringResource(R.plurals.add_save_count, ticked.size, ticked.size),
                )
            }
        }
    }
}

/** Tapping anywhere ticks it; the tick sits on the photo. */
@Composable
private fun ResultRow(p: Product, checked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val bg by animateColorAsState(if (checked) MaterialTheme.colorScheme.primaryContainer else AppTheme.colors.card, label = "row")
    ProductCard(
        p,
        displayName(p),
        modifier,
        subtitle = sizeText(p),
        interaction = Modifier.toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() }),
        color = bg,
        border = if (checked) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        showOldPrice = false,
        onPhoto = { TickCircle(checked) },
    ) {
        p.lastOffered?.let { CardLine(stringResource(R.string.price_last_until, shortDate(it).orEmpty())) }
    }
}

@Composable
private fun TickCircle(checked: Boolean) {
    val fill by animateColorAsState(if (checked) MaterialTheme.colorScheme.primary else Color.White, label = "tick")
    Box(
        Modifier
            .size(30.dp)
            .background(fill, CircleShape)
            .border(2.dp, if (checked) MaterialTheme.colorScheme.primary else Color(0xFF81736F), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(checked, enter = scaleIn(), exit = scaleOut()) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

