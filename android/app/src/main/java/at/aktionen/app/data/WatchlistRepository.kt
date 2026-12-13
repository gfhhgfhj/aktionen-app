package at.aktionen.app.data

import at.aktionen.app.data.db.WatchItem
import at.aktionen.app.data.db.WatchItemDao
import kotlinx.coroutines.flow.Flow

class WatchlistRepository(private val dao: WatchItemDao) {
    val items: Flow<List<WatchItem>> = dao.observeAll()

    suspend fun all(): List<WatchItem> = dao.getAll()

    fun item(id: Long): Flow<WatchItem?> = dao.observe(id)

    suspend fun save(item: WatchItem): Long = dao.upsert(item)

    suspend fun delete(item: WatchItem) = dao.delete(item)
}
