package at.aktionen.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchItemDao {
    @Query("SELECT * FROM watch_items ORDER BY label COLLATE NOCASE")
    fun observeAll(): Flow<List<WatchItem>>

    @Query("SELECT * FROM watch_items WHERE id = :id")
    fun observe(id: Long): Flow<WatchItem?>

    @Query("SELECT * FROM watch_items")
    suspend fun getAll(): List<WatchItem>

    @Upsert
    suspend fun upsert(item: WatchItem): Long

    @Delete
    suspend fun delete(item: WatchItem)
}

@Dao
interface SeenOfferDao {
    // The column is still called firstSeen, from before it moved on (no migration needed).
    @Query("SELECT firstSeen FROM seen_offers WHERE productId = :productId AND price = :price")
    suspend fun lastSeen(productId: String, price: Double): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(offer: SeenOffer)

    @Query("UPDATE seen_offers SET firstSeen = :now")
    suspend fun touchAll(now: Long)

    @Query("DELETE FROM seen_offers WHERE firstSeen < :before")
    suspend fun deleteOlderThan(before: Long)
}
