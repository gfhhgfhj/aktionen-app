package at.aktionen.app.ui.add

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.aktionen.app.data.CatalogRepository
import at.aktionen.app.data.WatchlistRepository
import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.flyer.FlyerRepository
import at.aktionen.app.data.model.Product
import at.aktionen.app.ui.container
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AddProductViewModel(
    private val catalogRepository: CatalogRepository,
    private val watchlist: WatchlistRepository,
    private val flyerRepository: FlyerRepository,
) : ViewModel() {
    private val search = ProductSearch(viewModelScope, catalogRepository)
    val query: StateFlow<String> = search.query
    val results: StateFlow<SearchState> = search.results

    /** Ticked products by id (kept as objects, so SPAR search results can be remembered). */
    private val tickedProducts = MutableStateFlow<Map<String, Product>>(emptyMap())
    val ticked: StateFlow<Set<String>> = tickedProducts.map { it.keys }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    init {
        catalogRepository.refresh()
    }

    fun onQueryChange(value: String) = search.onQueryChange(value)

    fun retry() = search.retry()

    fun toggle(product: Product) {
        tickedProducts.value = tickedProducts.value.let {
            if (product.id in it) it - product.id else it + (product.id to product)
        }
    }

    private var saving = false

    /**
     * Saves the search as a watch item that tracks exactly the ticked
     * products, nothing else (no auto-match; owner's decision, see
     * DECISIONS.md). At least one product must be ticked.
     */
    fun save(onSaved: () -> Unit) {
        val text = query.value.trim()
        val ticked = tickedProducts.value
        if (text.length < 2 || ticked.isEmpty() || saving) return
        saving = true
        viewModelScope.launch {
            catalogRepository.rememberPicked(ticked.values.toList())
            watchlist.save(
                WatchItem(
                    label = text.replaceFirstChar { it.uppercase() },
                    query = text,
                    matchedProductIds = ticked.keys.toList(),
                    autoMatch = false,
                ),
            )
            // New brands on the list: fetch their flyer offers (end dates, upcoming).
            flyerRepository.refresh()
            onSaved()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { AddProductViewModel(container.catalogRepository, container.watchlistRepository, container.flyerRepository) }
        }
    }
}
