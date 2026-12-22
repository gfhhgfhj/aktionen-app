package at.aktionen.app.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import at.aktionen.app.R
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.model.runsOn
import at.aktionen.app.data.model.startsAfter
import at.aktionen.app.ui.add.SearchState

/**
 * Search results in the order that matters: on offer now, on offer soon,
 * then everything else. The store pills narrow it down to one chain.
 */
@Composable
fun SearchResults(
    results: SearchState.Results,
    bottomSpace: Dp,
    hint: String? = null,
    /** Shown first, in their own section, and not again below. */
    pinned: List<Product> = emptyList(),
    row: @Composable (Product, Modifier) -> Unit,
) {
    var chosen by rememberSaveable { mutableStateOf<StoreId?>(null) }
    val today = viennaToday()
    val shown = results.groups.filter { chosen == null || it.store == chosen }
    val onList = pinned.filter { chosen == null || it.store == chosen }
    val pinnedIds = pinned.mapTo(HashSet()) { it.id }
    val products = shown.flatMap { it.products }.filter { it.id !in pinnedIds }
    val now = products.filter { it.runsOn(today) }
    val soon = products.filter { it.startsAfter(today) }.sortedBy { it.offerValidFrom }
    val rest = products.filter { !it.runsOn(today) && !it.startsAfter(today) }
    val more = shown.sumOf { it.more }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomSpace),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "filter") { StoreFilter(StoreId.entries, chosen, onSelect = { chosen = it }) }
        if (results.sparLoading) item(key = "spar-loading") { SparStatus(stringResource(R.string.add_spar_loading), loading = true) }
        if (results.sparFailed) item(key = "spar-failed") { SparStatus(stringResource(R.string.add_spar_failed), loading = false) }
        if (hint != null) item(key = "hint") { Note(hint) }
        val only = chosen
        if (products.isEmpty() && onList.isEmpty() && only != null && !(only == StoreId.SPAR && results.sparLoading)) {
            item(key = "none") { Note(stringResource(R.string.search_none_in_store, storeName(only))) }
        }
        listOf(R.string.search_on_list to onList, R.string.section_now to now, R.string.section_soon to soon, R.string.section_not to rest).forEach { (title, list) ->
            if (list.isNotEmpty()) {
                item(key = "h-$title") { SectionTitle(stringResource(title), Modifier.animateItem()) }
                items(list, key = { it.id }) { p -> row(p, Modifier.animateItem()) }
            }
        }
        if (more > 0) item(key = "more") { Note(pluralStringResource(R.plurals.add_more_results, more, more)) }
    }
}

@Composable
private fun Note(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 4.dp),
    )
}

/** "Suche bei SPAR …" while SPAR's whole range is searched, or why it failed. */
@Composable
private fun SparStatus(text: String, loading: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        StoreBadge(StoreId.SPAR)
        if (loading) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
    }
}
