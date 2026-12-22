package at.aktionen.app.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe Navigation Compose routes. */
@Serializable data object DealsRoute
@Serializable data object WatchlistRoute
@Serializable data object PriceSearchRoute
@Serializable data object SettingsRoute
@Serializable data object AddProductRoute
@Serializable data class EditProductsRoute(val itemId: Long)
@Serializable data class ItemDetailRoute(val itemId: Long)
