package at.aktionen.app.ui.add

import at.aktionen.app.data.Catalog
import at.aktionen.app.data.CatalogRepository
import at.aktionen.app.data.match.IndexedProduct
import at.aktionen.app.data.match.QuantityParser
import at.aktionen.app.data.match.SearchQuery
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.spar.SparFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

/** Search results of one store; [more] = matches not shown (list is capped). */
data class StoreResults(val store: StoreId, val products: List<Product>, val more: Int)

/** The live SPAR search (SPAR's whole range, asked from the phone). */
sealed interface SparSearch {
    data object Idle : SparSearch
    data object Loading : SparSearch
    data object Failed : SparSearch
    data class Done(val query: String, val products: List<Product>) : SparSearch
}

sealed interface SearchState {
    data object Loading : SearchState
    data object NoData : SearchState
    data object TooShort : SearchState
    data object NoResults : SearchState
    data class Results(
        val groups: List<StoreResults>,
        val sparLoading: Boolean = false,
        val sparFailed: Boolean = false,
    ) : SearchState
}

/**
 * Product search over BILLA and PENNY (the daily data) and SPAR's whole range
 * (asked live). Shared by "Produkt hinzufügen" and the price search tab.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class ProductSearch(
    scope: CoroutineScope,
    private val catalogRepository: CatalogRepository,
    private val sparFetcher: SparFetcher = SparFetcher(),
) {
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    fun onQueryChange(value: String) {
        _query.value = value
    }

    fun retry() = catalogRepository.refresh(force = true)

    /**
     * SPAR is searched live, a bit after typing stops, so a word typed letter
     * by letter costs one request, not one per letter.
     */
    private val sparSearch: StateFlow<SparSearch> = _query
        .map { it.trim() }
        .debounce(600)
        .distinctUntilChanged()
        .transformLatest { q ->
            if (q.length < 3) {
                emit(SparSearch.Idle)
                return@transformLatest
            }
            emit(SparSearch.Loading)
            emit(
                try {
                    SparSearch.Done(q, sparSearchResults(q))
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    SparSearch.Failed
                },
            )
        }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), SparSearch.Idle)

    /**
     * SPAR gets the words (it ranks by its own relevance); a size like
     * "1,5l" is checked here, because SPAR's search doesn't understand it.
     */
    private suspend fun sparSearchResults(q: String): List<Product> {
        val size = QuantityParser.parse(q)
        val words = if (size != null) q.replace(QuantityParser.pattern, " ").trim() else q
        val found = sparFetcher.search(words.ifBlank { q })
        return if (size == null) found else found.filter { IndexedProduct(it).quantity?.sameAs(size) == true }
    }

    val results: StateFlow<SearchState> = combine(
        _query.debounce(250),
        catalogRepository.catalog,
        catalogRepository.status,
        sparSearch,
    ) { q, catalog, status, spar -> Input(q, catalog, status.checked && !status.refreshing, spar) }
        .mapLatest { input -> search(input) }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), SearchState.Loading)

    private data class Input(
        val query: String,
        val catalog: Catalog?,
        val loadFinished: Boolean,
        val spar: SparSearch,
    )

    private fun search(input: Input): SearchState {
        val catalog = input.catalog
            ?: return if (input.loadFinished) SearchState.NoData else SearchState.Loading
        val q = input.query.trim()
        if (q.length < 2) return SearchState.TooShort

        val local = catalog.index.search(SearchQuery.parse(q))
        val spar = input.spar
        // Live SPAR results replace the local SPAR offers once they are there
        // (they include the offers, with the same ids).
        val sparProducts = if (spar is SparSearch.Done && spar.query == q) spar.products else local.filter { it.store == StoreId.SPAR }
        val groups = StoreId.entries.mapNotNull { store ->
            val list = if (store == StoreId.SPAR) sparProducts else local.filter { it.store == store }
            if (list.isEmpty()) null else StoreResults(store, list.take(MAX_PER_STORE), (list.size - MAX_PER_STORE).coerceAtLeast(0))
        }
        val sparLoading = spar is SparSearch.Loading || (q.length >= 3 && spar !is SparSearch.Failed && !(spar is SparSearch.Done && spar.query == q))
        if (groups.isEmpty() && !sparLoading) return SearchState.NoResults
        return SearchState.Results(groups, sparLoading = sparLoading, sparFailed = spar is SparSearch.Failed)
    }

    private companion object {
        const val MAX_PER_STORE = 40
    }
}
