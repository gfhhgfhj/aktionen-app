package at.aktionen.app.ui.add

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.ui.common.EmptyState
import at.aktionen.app.ui.common.Loading
import at.aktionen.app.ui.common.ProductImage
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.deals.groupShape
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale
import at.aktionen.app.ui.theme.AppTheme

@Composable
@OptIn(ExperimentalLayoutApi::class)
fun AddProductScreen(
    onDone: () -> Unit,
    viewModel: AddProductViewModel = viewModel(factory = AddProductViewModel.Factory),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val ticked by viewModel.ticked.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    val showSave = !WindowInsets.isImeVisible

    Box(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxSize()) {
            TextField(
                value = query,
                onValueChange = viewModel::onQueryChange,
                placeholder = { Text(stringResource(R.string.add_search_label)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onQueryChange("") }) {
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
                keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .heightIn(min = 56.dp)
                    .focusRequester(focus),
            )

            when (val r = results) {
                SearchState.Loading -> Loading(stringResource(R.string.add_loading))
                SearchState.NoData -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    EmptyState(title = stringResource(R.string.data_error), body = null, icon = Icons.Filled.Info)
                    OutlinedButton(onClick = viewModel::retry, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                SearchState.TooShort -> EmptyState(title = stringResource(R.string.add_start_hint), body = null, icon = Icons.Filled.Search)
                SearchState.NoResults -> EmptyState(title = stringResource(R.string.add_no_results), body = null, icon = Icons.Filled.Search)
                is SearchState.Results -> LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = if (showSave) 96.dp else 16.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    if (r.sparLoading) item(key = "spar-loading") { SparStatus(stringResource(R.string.add_spar_loading), loading = true) }
                    if (r.sparFailed) item(key = "spar-failed") { SparStatus(stringResource(R.string.add_spar_failed), loading = false) }
                    item(key = "hint") { Hint(stringResource(R.string.add_pick_hint)) }
                    r.groups.forEach { group ->
                        item(key = "h-${group.store}") {
                            StoreBadge(group.store, Modifier.padding(start = 4.dp, top = 14.dp, bottom = 6.dp).animateItem())
                        }
                        val last = group.products.lastIndex
                        itemsIndexed(group.products, key = { _, p -> p.id }) { i, p ->
                            ResultRow(
                                p,
                                checked = p.id in ticked,
                                shape = groupShape(i, last),
                                onToggle = { viewModel.toggle(p) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                        if (group.more > 0) {
                            item(key = "m-${group.store}") {
                                Hint(pluralStringResource(R.plurals.add_more_results, group.more, group.more))
                            }
                        }
                    }
                }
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
                enabled = query.trim().length >= 2 && ticked.isNotEmpty(),
                elevation = androidx.compose.material3.ButtonDefaults.buttonElevation(defaultElevation = 6.dp),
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

@Composable
private fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
    )
}

/** Photo, name and size, price; tapping anywhere ticks it (round tick on the right). */
@Composable
private fun ResultRow(p: Product, checked: Boolean, shape: Shape, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val locale = displayLocale()
    val bg by animateColorAsState(if (checked) MaterialTheme.colorScheme.primaryContainer else AppTheme.colors.card, label = "row")
    Surface(shape = shape, color = bg, modifier = modifier.fillMaxWidth()) {
        Row(
            Modifier
                .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
                .heightIn(min = 68.dp)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProductImage(p.imageUrl, size = 48.dp)
            Column(Modifier.weight(1f)) {
                Text(displayName(p), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                sizeText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Formats.price(p.price, locale), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
                if (p.onOffer) {
                    Text(
                        stringResource(R.string.add_on_offer),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.background(MaterialTheme.colorScheme.primary, CircleShape).padding(horizontal = 8.dp, vertical = 1.dp),
                    )
                }
            }
            TickCircle(checked)
        }
    }
}

@Composable
private fun TickCircle(checked: Boolean) {
    val fill by animateColorAsState(if (checked) MaterialTheme.colorScheme.primary else Color.Transparent, label = "tick")
    Box(
        Modifier
            .size(30.dp)
            .background(fill, CircleShape)
            .border(2.dp, if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(checked, enter = scaleIn(), exit = scaleOut()) {
            Icon(Icons.Filled.Check, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
        }
    }
}

/** "Suche bei SPAR …" while SPAR's whole range is searched, or why it failed. */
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
