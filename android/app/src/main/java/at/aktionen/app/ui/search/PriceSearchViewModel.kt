package at.aktionen.app.ui.search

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
import at.aktionen.app.ui.add.ProductSearch
import at.aktionen.app.ui.add.SearchState
import at.aktionen.app.ui.container
import at.aktionen.app.ui.deals.displayName
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * "Preise": look up any product's current price at BILLA, SPAR and PENNY
 * without putting it on the list first. One tap adds it to the list.
 */
class PriceSearchViewModel(
    private val catalogRepository: CatalogRepository,
    private val watchlist: WatchlistRepository,
    private val flyerRepository: FlyerRepository,
) : ViewModel() {
    private val search = ProductSearch(viewModelScope, catalogRepository)
    val query: StateFlow<String> = search.query
    val results: StateFlow<SearchState> = search.results

    /** Ids of products already watched, to show "Schon auf deiner Liste". */
    val watchedIds: StateFlow<Set<String>> = watchlist.items
        .map { items -> items.flatMapTo(HashSet()) { it.matchedProductIds } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        catalogRepository.refresh()
    }

    fun onQueryChange(value: String) = search.onQueryChange(value)

    fun retry() = search.retry()

    /** Puts exactly this product on the list, named as the store names it. */
    fun addToList(product: Product) {
        viewModelScope.launch {
            catalogRepository.rememberPicked(listOf(product))
            val name = displayName(product)
            watchlist.save(
                WatchItem(label = name, query = name, matchedProductIds = listOf(product.id), autoMatch = false),
            )
            flyerRepository.refresh()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { PriceSearchViewModel(container.catalogRepository, container.watchlistRepository, container.flyerRepository) }
        }
    }
}
