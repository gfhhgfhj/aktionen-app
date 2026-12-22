package at.aktionen.app.ui.deals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import at.aktionen.app.data.CatalogRepository
import at.aktionen.app.data.WatchlistRepository
import at.aktionen.app.data.flyer.FlyerRepository
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.settings.AppSettings
import at.aktionen.app.data.update.UpdateRepository
import at.aktionen.app.data.update.UpdateState
import at.aktionen.app.ui.container
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

data class DealsUiState(
    /** True until the first data (cached or downloaded) is there. */
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val refreshFailed: Boolean = false,
    val hasWatchItems: Boolean = false,
    val content: DealsContent? = null,
    val generatedAt: Instant? = null,
    /** Stores whose data is missing today (scraper failed). */
    val missingStores: List<StoreId> = emptyList(),
    val sparLoading: Boolean = false,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DealsViewModel(
    watchlist: WatchlistRepository,
    private val catalogRepository: CatalogRepository,
    private val settings: AppSettings,
    private val flyerRepository: FlyerRepository,
    private val updateRepository: UpdateRepository,
) : ViewModel() {

    val update: StateFlow<UpdateState> = updateRepository.state

    fun installUpdate() = updateRepository.downloadAndInstall()

    val state: StateFlow<DealsUiState> = combine(
        watchlist.items,
        catalogRepository.catalog,
        catalogRepository.status,
        flyerRepository.offers,
    ) { items, catalog, status, flyer -> Input(items, catalog, status, flyer) }
        .mapLatest { (items, catalog, status, flyer) ->
            val today = LocalDate.now(VIENNA)
            DealsUiState(
                loading = catalog == null && !status.checked,
                refreshing = status.refreshing,
                refreshFailed = status.failed,
                hasWatchItems = items.isNotEmpty(),
                content = catalog?.let { buildDeals(items, it.index, today, flyer) },
                generatedAt = catalog?.meta?.generatedAt?.let { runCatching { Instant.parse(it) }.getOrNull() },
                // SPAR is fetched by the app, so its scraper status is not ours to show.
                missingStores = catalog?.meta?.stores.orEmpty()
                    .filter { (store, s) -> store != StoreId.SPAR && s.status != "ok" }
                    .keys.toList() + listOfNotNull(StoreId.SPAR.takeIf { status.sparFailed }),
                sparLoading = status.sparLoading,
            )
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DealsUiState())

    private data class Input(
        val items: List<at.aktionen.app.data.db.WatchItem>,
        val catalog: at.aktionen.app.data.Catalog?,
        val status: at.aktionen.app.data.RefreshStatus,
        val flyer: List<at.aktionen.app.data.flyer.FlyerOffer>,
    )

    init {
        catalogRepository.refresh()
        flyerRepository.refresh()
        updateRepository.check()
    }

    fun refresh() {
        catalogRepository.refresh(force = true)
        flyerRepository.refresh(force = true)
    }

    /** Show the "Soll dir die App Bescheid sagen?" card (if notifications are not allowed yet). */
    val askForNotifications: StateFlow<Boolean> = combine(settings.notificationsEnabled, settings.permissionPromptDismissed) { on, dismissed -> on && !dismissed }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val notifyHour: StateFlow<Int> = settings.notifyHour

    /** "Nein, danke": no messages, and the card does not come back (Settings can turn them on). */
    fun declineNotifications() {
        settings.setNotificationsEnabled(false)
        settings.dismissPermissionPrompt()
    }

    fun dismissNotificationPrompt() = settings.dismissPermissionPrompt()

    companion object {
        private val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer { DealsViewModel(container.watchlistRepository, container.catalogRepository, container.settings, container.flyerRepository, container.updateRepository) }
        }
    }
}
