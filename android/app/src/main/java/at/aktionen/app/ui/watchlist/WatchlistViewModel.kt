package at.aktionen.app.ui.watchlist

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
import at.aktionen.app.ui.deals.representative
import at.aktionen.app.ui.deals.withFlyerPrice
import at.aktionen.app.ui.container
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

/** A list item with the product that stands for it (best offer or cheapest price). */
data class WatchRow(val item: WatchItem, val product: Product?)

class WatchlistViewModel(
    private val repository: WatchlistRepository,
    catalogRepository: CatalogRepository,
    flyerRepository: FlyerRepository,
) : ViewModel() {
    val rows: StateFlow<List<WatchRow>?> = combine(repository.items, catalogRepository.catalog, flyerRepository.offers) { items, catalog, flyer ->
        val today = LocalDate.now(VIENNA)
        items.map { item ->
            val matcher = WatchMatcher(item)
            val products = catalog?.index?.entries.orEmpty()
                .filter { matcher.matches(it) }
                .map { it.product.withFlyerPrice(flyer, today) }
            WatchRow(item, representative(products, today))
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun delete(item: WatchItem) {
        viewModelScope.launch { repository.delete(item) }
    }

    /** Puts a deleted item back, with its old id. */
    fun restore(item: WatchItem) {
        viewModelScope.launch { repository.save(item) }
    }

    companion object {
        private val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { WatchlistViewModel(container.watchlistRepository, container.catalogRepository, container.flyerRepository) }
        }
    }
}
