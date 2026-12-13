package at.aktionen.app.ui.add

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import at.aktionen.app.ui.common.StoreBadge
import at.aktionen.app.ui.common.sizeText
import at.aktionen.app.ui.deals.Loading
import at.aktionen.app.ui.deals.displayName
import at.aktionen.app.ui.format.Formats
import at.aktionen.app.ui.format.displayLocale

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

    Column(Modifier.fillMaxSize().imePadding()) {
        OutlinedTextField(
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
            textStyle = MaterialTheme.typography.bodyLarge,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
        )

        Column(Modifier.weight(1f)) {
            when (val r = results) {
                SearchState.Loading -> Loading(stringResource(R.string.add_loading))
                SearchState.NoData -> Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(stringResource(R.string.data_error), style = MaterialTheme.typography.bodyLarge)
                    OutlinedButton(onClick = viewModel::retry, modifier = Modifier.heightIn(min = 56.dp)) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                SearchState.TooShort -> Hint(stringResource(R.string.add_start_hint))
                SearchState.NoResults -> Hint(stringResource(R.string.add_no_results))
                is SearchState.Results -> LazyColumn(Modifier.fillMaxSize()) {
                    if (r.sparLoading) item(key = "spar-loading") { SparStatus(stringResource(R.string.add_spar_loading), loading = true) }
                    if (r.sparFailed) item(key = "spar-failed") { SparStatus(stringResource(R.string.add_spar_failed), loading = false) }
                    item { Hint(stringResource(R.string.add_pick_hint)) }
                    r.groups.forEach { group ->
                        item(key = "h-${group.store}") {
                            StoreBadge(group.store, Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
                        }
                        items(group.products, key = { it.id }) { p ->
                            ResultRow(p, checked = p.id in ticked, onToggle = { viewModel.toggle(p) })
                            HorizontalDivider()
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
        if (!WindowInsets.isImeVisible) Surface(tonalElevation = 3.dp) {
            Button(
                onClick = { keyboard?.hide(); viewModel.save(onDone) },
                enabled = query.trim().length >= 2 && ticked.isNotEmpty(),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 56.dp),
            ) {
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
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
    )
}

@Composable
private fun ResultRow(p: Product, checked: Boolean, onToggle: () -> Unit) {
    val locale = displayLocale()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(horizontal = 8.dp))
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(displayName(p), style = MaterialTheme.typography.bodyLarge)
            sizeText(p)?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(start = 8.dp, end = 8.dp)) {
            Text(Formats.price(p.price, locale), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            if (p.onOffer) {
                Text(
                    stringResource(R.string.add_on_offer),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

/** "Suche bei SPAR …" while SPAR's whole range is searched, or why it failed. */
@Composable
private fun SparStatus(text: String, loading: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StoreBadge(StoreId.SPAR)
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
