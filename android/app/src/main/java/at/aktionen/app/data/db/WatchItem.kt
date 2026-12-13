package at.aktionen.app.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * A product on "Meine Liste": a label plus the store products picked in the
 * add flow; exactly those are watched. [autoMatch] (only for old items saved
 * without ticks) also counts products whose name contains all words of
 * [query], except [excludedProductIds]. New items always use autoMatch = false.
 */
@Entity(tableName = "watch_items")
data class WatchItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val query: String,
    val matchedProductIds: List<String> = emptyList(),
    val autoMatch: Boolean = false,
    @ColumnInfo(defaultValue = "[]")
    val excludedProductIds: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
)
