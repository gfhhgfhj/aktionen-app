package at.aktionen.app.data.flyer

import android.content.Context
import android.util.Log
import at.aktionen.app.data.CatalogRepository
import at.aktionen.app.data.WatchlistRepository
import at.aktionen.app.data.match.TextNorm
import at.aktionen.app.data.match.WatchMatcher
import at.aktionen.app.data.model.DataJson
import at.aktionen.app.work.FlyerRefreshWorker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.time.LocalDate
import java.time.ZoneId

/**
 * Flyer offers (current and upcoming) for the brands on "Meine Liste", from
 * marktguru. Only the brands are searched (a few requests), so the list
 * itself never leaves the phone. Kept on disk; refreshed at most every
 * [MAX_AGE_MS] and by the daily job.
 */
class FlyerRepository(
    private val context: Context,
    private val dir: File,
    private val watchlist: WatchlistRepository,
    private val catalogRepository: CatalogRepository,
) {
    private val client = MarktguruClient()
    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val file = File(dir, "flyer.json")
    private val atFile = File(dir, "flyer_fetched_at")
    /** The brands the saved offers were searched for; a new brand on the list makes them stale. */
    private val brandsFile = File(dir, "flyer_brands")
    private var loaded = false

    private val _offers = MutableStateFlow<List<FlyerOffer>>(emptyList())
    val offers: StateFlow<List<FlyerOffer>> = _offers.asStateFlow()

    /** Every offer of the last [HISTORY_DAYS] days, ended ones included, for the price curve. */
    private val _history = MutableStateFlow<List<FlyerOffer>>(emptyList())
    val history: StateFlow<List<FlyerOffer>> = _history.asStateFlow()
    private val historyFile = File(dir, "flyer_history.json")

    init {
        scope.launch { loadOnce() }
    }

    /**
     * For the screens and after the list changed: refresh in the background if
     * the data is old or was searched for other brands ([refreshNow] decides).
     */
    fun refresh(force: Boolean = false) {
        FlyerRefreshWorker.enqueue(context, if (force) FORCE_MIN_AGE_MS else MAX_AGE_MS)
    }

    /**
     * Fetches if older than [minAgeMs] or if the list's brands changed since
     * the last fetch. False if marktguru failed.
     */
    suspend fun refreshNow(minAgeMs: Long = FORCE_MIN_AGE_MS): Boolean = mutex.withLock {
        loadOnce()
        catalogRepository.loadCached()
        val catalog = catalogRepository.catalog.value ?: return@withLock false
        val queries = brandQueries(watchlist.all().flatMap { item ->
            val m = WatchMatcher(item)
            catalog.index.entries.filter { m.matches(it) }.map { it.product }
        })
        val brands = queries.map { TextNorm.normalize(it) }.sorted().joinToString("\n")
        val sameBrands = withContext(Dispatchers.IO) { brandsFile.takeIf { it.exists() }?.readText() } == brands
        if (sameBrands && age() < minAgeMs) return@withLock true
        try {
            val today = LocalDate.now(VIENNA).toString()
            val fetched = if (queries.isEmpty()) emptyList() else client.searchAll(queries)
            val current = fetched.filter { it.to >= today }
            withContext(Dispatchers.IO) {
                dir.mkdirs()
                file.writeText(DataJson.encodeToString(ListSerializer(FlyerOffer.serializer()), current))
                atFile.writeText(System.currentTimeMillis().toString())
                brandsFile.writeText(brands)
                val since = LocalDate.now(VIENNA).minusDays(HISTORY_DAYS).toString()
                val all = (_history.value + current).associateBy { it.id }.values.filter { it.to >= since }
                historyFile.writeText(DataJson.encodeToString(ListSerializer(FlyerOffer.serializer()), all))
                _history.value = all
            }
            _offers.value = current
            Log.i(TAG, "flyer: ${current.size} offers for ${queries.size} brands")
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "flyer fetch failed: ${e.javaClass.name}: ${e.message}")
            false
        }
    }

    private suspend fun loadOnce() = withContext(Dispatchers.IO) {
        if (loaded) return@withContext
        loaded = true
        if (file.exists()) {
            _offers.value = runCatching {
                DataJson.decodeFromString(ListSerializer(FlyerOffer.serializer()), file.readText())
            }.getOrDefault(emptyList())
        }
        val saved = if (historyFile.exists()) {
            runCatching { DataJson.decodeFromString(ListSerializer(FlyerOffer.serializer()), historyFile.readText()) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
        _history.value = (saved + _offers.value).associateBy { it.id }.values.toList()
    }

    private fun age(): Long =
        System.currentTimeMillis() - (atFile.takeIf { it.exists() }?.readText()?.trim()?.toLongOrNull() ?: 0L)

    companion object {
        const val HISTORY_DAYS = 90L
        private const val TAG = "FlyerRepository"
        const val MAX_AGE_MS = 12 * 60 * 60 * 1000L
        const val FORCE_MIN_AGE_MS = 60 * 60 * 1000L
        private const val MAX_QUERIES = 15
        private val VIENNA: ZoneId = ZoneId.of("Europe/Vienna")

        /** One search per brand ("Coca Cola"); without a brand, the first two words of the name. */
        fun brandQueries(products: List<at.aktionen.app.data.model.Product>): List<String> =
            products.map { p -> p.brand?.takeIf { it.isNotBlank() } ?: p.name.split(' ').take(2).joinToString(" ") }
                .distinctBy { TextNorm.normalize(it).replace(" ", "") }
                .take(MAX_QUERIES)
    }
}
