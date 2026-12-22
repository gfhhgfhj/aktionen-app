package at.aktionen.app.data

import android.content.Context
import android.util.Log
import at.aktionen.app.data.match.SearchIndex
import at.aktionen.app.data.model.DataJson
import at.aktionen.app.data.model.Meta
import at.aktionen.app.data.model.Product
import at.aktionen.app.data.model.StoreId
import at.aktionen.app.data.remote.DataDownloader
import at.aktionen.app.data.spar.SparFetcher
import at.aktionen.app.work.SparRefreshWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.decodeFromStream
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/** BILLA + PENNY from the daily download, plus SPAR fetched by the phone. */
class Catalog(val products: List<Product>, val meta: Meta?) {
    val index: SearchIndex by lazy { SearchIndex(products) }
}

data class RefreshStatus(
    val refreshing: Boolean = false,
    val failed: Boolean = false,
    /** At least one load (cache or download) has finished. */
    val checked: Boolean = false,
    val sparLoading: Boolean = false,
    /** The last SPAR fetch failed (SPAR then shows its older offers, or none). */
    val sparFailed: Boolean = false,
)

/**
 * The store data the app works with. Keeps the last download on disk, so
 * the app opens instantly and works offline.
 *
 * - BILLA + PENNY: products.json, penny.json and meta.json from the repo (about 0.7 MB
 *   gzipped), re-checked when older than [MAX_AGE_MS] or on pull-to-refresh.
 * - SPAR: fetched from SPAR's API by the phone (about 80 s, see SparFetcher),
 *   at most every [SPAR_MAX_AGE_MS], and by the daily background job.
 */
class CatalogRepository(private val context: Context, private val dir: File) {
    private val downloader = DataDownloader(dir)
    private val sparFetcher = SparFetcher()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mainMutex = Mutex()
    private val sparMutex = Mutex()
    private val cacheMutex = Mutex()
    private var cacheLoaded = false

    private val checkedAtFile = File(dir, "checked_at")
    private val sparFile = File(dir, "spar.json")
    private val sparAtFile = File(dir, "spar_fetched_at")
    private val pickedFile = File(dir, "picked.json")
    private val oldPickedFile = File(dir, "spar_picked.json")
    private val sparHistoryFile = File(dir, "spar_history.json")
    private val pickedMutex = Mutex()

    @Volatile private var scraped: List<Product>? = null
    @Volatile private var meta: Meta? = null
    @Volatile private var penny: PennyFile = PennyFile()
    @Volatile private var spar: List<Product> = emptyList()

    /**
     * Ticked SPAR and PENNY products, as they were when ticked. Both stores
     * only list offers daily, so without this a ticked product would vanish
     * from the app whenever it is not on offer.
     */
    @Volatile private var picked: List<Product> = emptyList()

    /** SPAR price history, recorded by the phone at every SPAR fetch. */
    @Volatile private var sparHistory: Map<String, HistoryEntry> = emptyMap()

    private val _catalog = MutableStateFlow<Catalog?>(null)
    val catalog: StateFlow<Catalog?> = _catalog.asStateFlow()

    private val _status = MutableStateFlow(RefreshStatus())
    val status: StateFlow<RefreshStatus> = _status.asStateFlow()

    /** For the screens: loads the cache, then updates what is stale. Never blocks. */
    fun refresh(force: Boolean = false) {
        scope.launch { refreshMain(force) }
        // SPAR takes ~80 s: run it as WorkManager work, so it finishes even if
        // the user switches to another app meanwhile.
        val minAge = if (force) SPAR_FORCE_MIN_AGE_MS else SPAR_MAX_AGE_MS
        scope.launch {
            if (System.currentTimeMillis() - readLong(sparAtFile) >= minAge) SparRefreshWorker.enqueue(context, minAge)
        }
    }

    /** For the daily job: updates everything and waits. True if there is data to work with. */
    suspend fun refreshNow(): Boolean {
        refreshMain(force = true)
        refreshSpar(minAgeMs = SPAR_FORCE_MIN_AGE_MS)
        return _catalog.value != null
    }

    /** Loads the data saved on the phone (no download). */
    suspend fun loadCached() = loadCacheOnce()

    private suspend fun loadCacheOnce() = cacheMutex.withLock {
        if (cacheLoaded) return@withLock
        cacheLoaded = true
        withContext(Dispatchers.IO) {
            runCatching { readScraped() }.onFailure { Log.w(TAG, "Cached data unreadable", it) }
            runCatching { readSpar() }.onFailure { Log.w(TAG, "Cached SPAR data unreadable", it) }
        }
        publish()
    }

    private suspend fun refreshMain(force: Boolean) = mainMutex.withLock {
        loadCacheOnce()
        val checkedAt = readLong(checkedAtFile)
        if (!force && scraped != null && downloader.file(PENNY).exists() && System.currentTimeMillis() - checkedAt < MAX_AGE_MS) {
            _status.update { it.copy(checked = true) }
            return@withLock
        }
        _status.update { it.copy(refreshing = true) }
        var failed = false
        try {
            withContext(Dispatchers.IO) {
                val metaChanged = downloader.fetch(META)
                val productsChanged = downloader.fetch(PRODUCTS)
                // An extra: without it, the app still knows today's offers.
                val pennyChanged = try {
                    downloader.fetch(PENNY)
                } catch (e: java.io.IOException) {
                    Log.w(TAG, "penny.json not loaded: ${e.message}")
                    false
                }
                if (metaChanged || productsChanged || pennyChanged || scraped == null) readScraped()
                checkedAtFile.writeText(System.currentTimeMillis().toString())
            }
            publish()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Refresh failed", e)
            if (e is kotlinx.serialization.SerializationException) {
                downloader.forget(META)
                downloader.forget(PRODUCTS)
                downloader.forget(PENNY)
            }
            failed = true
        } finally {
            _status.update { it.copy(refreshing = false, failed = failed, checked = true) }
        }
    }

    /** Fetches SPAR if the last fetch is older than [minAgeMs]. False if SPAR failed. */
    suspend fun refreshSpar(minAgeMs: Long): Boolean = sparMutex.withLock {
        loadCacheOnce()
        if (System.currentTimeMillis() - readLong(sparAtFile) < minAgeMs) return@withLock true
        _status.update { it.copy(sparLoading = true) }
        var failed = false
        try {
            val offers = sparFetcher.fetchOffers()
            if (offers.isEmpty()) throw java.io.IOException("SPAR returned no offers")
            withContext(Dispatchers.IO) {
                sparFile.writeText(DataJson.encodeToString(ListSerializer(Product.serializer()), offers))
                sparAtFile.writeText(System.currentTimeMillis().toString())
            }
            spar = offers
            recordSparHistory(offers)
            publish()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "SPAR fetch failed: ${e.javaClass.name}: ${e.message}", e)
            failed = true
        } finally {
            _status.update { it.copy(sparLoading = false, sparFailed = failed) }
        }
        !failed
    }

    /**
     * Keeps ticked SPAR and PENNY products, so a watched product that is not
     * on offer still shows up ("Nicht in Aktion", with its last known normal
     * price). SPAR products are found again by their id, PENNY's by brand,
     * name and size (see [mergePenny]).
     */
    suspend fun rememberPicked(products: List<Product>) {
        val new = products.filter { it.store != StoreId.BILLA }
        if (new.isEmpty()) return
        loadCacheOnce()
        pickedMutex.withLock {
            val merged = (picked.associateBy { it.id } + new.associateBy { it.id }).values.toList()
            withContext(Dispatchers.IO) {
                pickedFile.writeText(DataJson.encodeToString(ListSerializer(Product.serializer()), merged))
            }
            picked = merged
        }
        if (new.any { it.store == StoreId.SPAR }) recordSparHistory(new.filter { it.store == StoreId.SPAR })
        publish()
    }

    private suspend fun recordSparHistory(products: List<Product>) = pickedMutex.withLock {
        val today = LocalDate.now(VIENNA)
        val next = PriceHistory.prune(PriceHistory.record(sparHistory, products, today), today)
        withContext(Dispatchers.IO) {
            sparHistoryFile.writeText(DataJson.encodeToString(HISTORY_SERIALIZER, next))
        }
        sparHistory = next
    }

    private fun publish() {
        val base = scraped ?: return
        // Old SPAR offers are worse than none: drop them after a few days without a fetch.
        val sparFresh = System.currentTimeMillis() - readLong(sparAtFile) < SPAR_DROP_AFTER_MS
        val history = sparHistory
        fun Product.withSparHistory() = if (store == StoreId.SPAR) copy(history = history[id]?.points.orEmpty()) else this
        val offers = if (sparFresh) spar else emptyList()
        val (pennyListed, others) = base.partition { it.store == StoreId.PENNY }
        val pennyProducts = mergePenny(LocalDate.now(VIENNA), pennyListed, penny, picked)
        val listed = offers.mapTo(HashSet()) { it.id }
        val notOnOffer = picked
            .filter { it.store == StoreId.SPAR && it.id !in listed }
            .map { it.copy(price = it.regularPrice ?: it.price, onOffer = false, regularPrice = null, offerText = null, offerValidUntil = null) }
        _catalog.value = Catalog(others + pennyProducts + (offers + notOnOffer).map { it.withSparHistory() }, meta)
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun readScraped() {
        val productsFile = downloader.file(PRODUCTS)
        if (!productsFile.exists()) return
        scraped = productsFile.inputStream().buffered().use { DataJson.decodeFromStream<List<Product>>(it) }
        val pennyFile = downloader.file(PENNY)
        if (pennyFile.exists()) {
            penny = runCatching { pennyFile.inputStream().buffered().use { DataJson.decodeFromStream<PennyFile>(it) } }
                .onFailure { Log.w(TAG, "penny.json unreadable", it); downloader.forget(PENNY) }
                .getOrDefault(PennyFile())
        }
        val metaFile = downloader.file(META)
        meta = if (metaFile.exists()) {
            runCatching { metaFile.inputStream().use { DataJson.decodeFromStream<Meta>(it) } }.getOrNull()
        } else {
            null
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    private fun readSpar() {
        val pickedSource = if (pickedFile.exists()) pickedFile else oldPickedFile
        if (pickedSource.exists()) {
            picked = pickedSource.inputStream().buffered().use { DataJson.decodeFromStream<List<Product>>(it) }
        }
        if (sparHistoryFile.exists()) {
            sparHistory = runCatching {
                sparHistoryFile.inputStream().buffered().use { DataJson.decodeFromStream(HISTORY_SERIALIZER, it) }
            }.getOrDefault(emptyMap())
        }
        if (!sparFile.exists()) return
        spar = sparFile.inputStream().buffered().use { DataJson.decodeFromStream<List<Product>>(it) }
    }

    private fun readLong(file: File): Long =
        file.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L

    private companion object {
        const val TAG = "CatalogRepository"
        const val META = "meta.json"
        const val PRODUCTS = "products.json"
        const val PENNY = "penny.json"
        const val MAX_AGE_MS = 3 * 60 * 60 * 1000L
        const val SPAR_MAX_AGE_MS = 12 * 60 * 60 * 1000L
        const val SPAR_FORCE_MIN_AGE_MS = 60 * 60 * 1000L
        const val SPAR_DROP_AFTER_MS = 3 * 24 * 60 * 60 * 1000L
        val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")
        val HISTORY_SERIALIZER = MapSerializer(String.serializer(), HistoryEntry.serializer())
    }
}
