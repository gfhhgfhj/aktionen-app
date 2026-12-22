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
import at.aktionen.app.data.match.WatchMatcher
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.isIn
import at.aktionen.app.ui.container
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AddProductViewModel(
    private val catalogRepository: CatalogRepository,
    private val watchlist: WatchlistRepository,
    private val flyerRepository: FlyerRepository,
    /** Set to change the ticks of an existing list item; null adds a new one. */
    private val itemId: Long? = null,
) : ViewModel() {
    private val search = ProductSearch(viewModelScope, catalogRepository)
    val query: StateFlow<String> = search.query
    val results: StateFlow<SearchState> = search.results

    /** Ticked products by id (kept as objects, so SPAR search results can be remembered). */
    private val tickedProducts = MutableStateFlow<Map<String, Product?>>(emptyMap())
    val ticked: StateFlow<Set<String>> = tickedProducts.map { it.keys }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    /** While editing: the products ticked before, shown first. They stay there when unticked. */
    private val _pinned = MutableStateFlow<List<Product>>(emptyList())
    val pinned: StateFlow<List<Product>> = _pinned.asStateFlow()
    private var editing: WatchItem? = null

    init {
        catalogRepository.refresh()
        if (itemId != null) viewModelScope.launch { load(itemId) }
    }

    private suspend fun load(id: Long) {
        val item = watchlist.item(id).first() ?: return
        val catalog = catalogRepository.catalog.filterNotNull().first()
        val matcher = WatchMatcher(item)
        val products = withContext(Dispatchers.Default) { catalog.index.entries.filter { matcher.matches(it) }.map { it.product } }
        editing = item
        _pinned.value = products
        // Ticks the data doesn't list right now stay ticked (value null).
        tickedProducts.value = item.matchedProductIds.associateWith { null }.ifEmpty { products.associateBy { it.id } }
        search.onQueryChange(item.query)
    }

    fun onQueryChange(value: String) = search.onQueryChange(value)

    fun retry() = search.retry()

    fun toggle(product: Product) {
        tickedProducts.value = tickedProducts.value.let {
            if (product.isIn(it.keys)) it - product.aliases.toSet() - product.id else it + (product.id to product)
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
        val old = editing
        if (ticked.isEmpty() || saving || (if (itemId == null) text.length < 2 else old == null)) return
        saving = true
        viewModelScope.launch {
            catalogRepository.rememberPicked(ticked.values.filterNotNull())
            watchlist.save(
                old?.copy(matchedProductIds = ticked.keys.toList(), autoMatch = false) ?: WatchItem(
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
        fun factory(itemId: Long?): ViewModelProvider.Factory = viewModelFactory {
            initializer { AddProductViewModel(container.catalogRepository, container.watchlistRepository, container.flyerRepository, itemId) }
        }
    }
}
