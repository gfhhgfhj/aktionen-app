package at.aktionen.app.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [WatchItem::class, SeenOffer::class],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2)], // 2: WatchItem.excludedProductIds
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun watchItemDao(): WatchItemDao
    abstract fun seenOfferDao(): SeenOfferDao

    companion object {
        /** 3: items with ticked products track exactly those (auto-match off). */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("UPDATE watch_items SET autoMatch = 0 WHERE matchedProductIds != '[]'")
            }
        }

        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "aktionen.db")
                .addMigrations(MIGRATION_2_3)
                .build()
    }
}
