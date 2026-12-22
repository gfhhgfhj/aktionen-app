package at.aktionen.app.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.aktionen.app.data.CatalogRepository
import at.aktionen.app.data.WatchlistRepository
import at.aktionen.app.data.flyer.FlyerRepository
import at.aktionen.app.ui.container
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetailState {
    data object Loading : DetailState
    /** The item was deleted (e.g. an old notification). */
    data object Gone : DetailState
    data class Ready(val detail: ItemDetail, val today: LocalDate) : DetailState
}

class ItemDetailViewModel(
    itemId: Long,
    private val watchlist: WatchlistRepository,
    catalogRepository: CatalogRepository,
    flyerRepository: FlyerRepository,
) : ViewModel() {

    val state: StateFlow<DetailState> = combine(watchlist.item(itemId), catalogRepository.catalog, flyerRepository.offers, flyerRepository.history) { item, catalog, flyer, history ->
        when {
            item == null -> DetailState.Gone
            catalog == null -> DetailState.Loading
            else -> LocalDate.now(VIENNA).let { today -> DetailState.Ready(buildDetail(item, catalog.index, today, flyer, history), today) }
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailState.Loading)

    init {
        catalogRepository.refresh()
    }

    /** Takes the item off the list, then calls [onDone]. */
    fun remove(onDone: () -> Unit) {
        val item = (state.value as? DetailState.Ready)?.detail?.item ?: return
        viewModelScope.launch {
            watchlist.delete(item)
            onDone()
        }
    }

    companion object {
        private val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")

        fun factory(itemId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer { ItemDetailViewModel(itemId, container.watchlistRepository, container.catalogRepository, container.flyerRepository) }
        }
    }
}
