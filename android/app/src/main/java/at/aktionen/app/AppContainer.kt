package at.aktionen.app

import android.content.Context
import at.aktionen.app.data.CatalogRepository
import at.aktionen.app.data.WatchlistRepository
import at.aktionen.app.data.db.AppDatabase
import at.aktionen.app.data.settings.AppSettings
import at.aktionen.app.data.flyer.FlyerRepository
import java.io.File

/** Manual dependency injection: one place that builds the app's singletons. */
class AppContainer(context: Context) {
    val database: AppDatabase by lazy { AppDatabase.create(context) }

    val watchlistRepository: WatchlistRepository by lazy { WatchlistRepository(database.watchItemDao()) }

    val catalogRepository: CatalogRepository by lazy { CatalogRepository(context, File(context.filesDir, "data")) }

    val settings: AppSettings by lazy { AppSettings(context) }
    val flyerRepository: FlyerRepository by lazy {
        FlyerRepository(context, File(context.filesDir, "data"), watchlistRepository, catalogRepository)
    }
}
