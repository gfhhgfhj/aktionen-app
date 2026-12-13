package at.aktionen.app.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import at.aktionen.app.R
import at.aktionen.app.ui.add.AddProductScreen
import at.aktionen.app.ui.deals.DealsScreen
import at.aktionen.app.ui.navigation.AddProductRoute
import at.aktionen.app.ui.navigation.DealsRoute
import at.aktionen.app.ui.navigation.ItemDetailRoute
import at.aktionen.app.ui.detail.ItemDetailScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.toRoute
import at.aktionen.app.ui.navigation.SettingsRoute
import at.aktionen.app.ui.navigation.WatchlistRoute
import at.aktionen.app.ui.settings.SettingsScreen
import at.aktionen.app.ui.watchlist.WatchlistScreen
import kotlin.reflect.KClass

private data class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    val icon: ImageVector,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(DealsRoute, DealsRoute::class, R.string.nav_deals, Icons.Filled.ShoppingCart),
    TopLevelDestination(WatchlistRoute, WatchlistRoute::class, R.string.nav_watchlist, Icons.AutoMirrored.Filled.List),
)

private fun NavDestination?.isOn(routeClass: KClass<*>): Boolean =
    this?.hierarchy?.any { it.hasRoute(routeClass) } == true

@Composable
@StringRes
private fun titleFor(destination: NavDestination?): Int = when {
    destination.isOn(SettingsRoute::class) -> R.string.settings_title
    destination.isOn(AddProductRoute::class) -> R.string.watchlist_add
    destination.isOn(ItemDetailRoute::class) -> R.string.detail_title
    destination.isOn(WatchlistRoute::class) -> R.string.nav_watchlist
    else -> R.string.nav_deals
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AktionenAppUi(openItemId: Long? = null, onOpenedItem: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // Sub-screens get a back arrow and no bottom bar.
    val onSubScreen = destination.isOn(SettingsRoute::class) || destination.isOn(AddProductRoute::class) ||
        destination.isOn(ItemDetailRoute::class)
    val openItem: (Long) -> Unit = { id -> navController.navigate(ItemDetailRoute(id)) { launchSingleTop = true } }

    // A tapped notification for one offer opens that list item.
    LaunchedEffect(openItemId) {
        if (openItemId != null) {
            openItem(openItemId)
            onOpenedItem()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(titleFor(destination))) },
                navigationIcon = {
                    if (onSubScreen) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (!onSubScreen) {
                        IconButton(onClick = { navController.navigate(SettingsRoute) { launchSingleTop = true } }) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (!onSubScreen) {
                NavigationBar {
                    topLevelDestinations.forEach { item ->
                        NavigationBarItem(
                            selected = destination.isOn(item.routeClass),
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = null) },
                            label = { Text(stringResource(item.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = DealsRoute,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        ) {
            composable<DealsRoute> { DealsScreen(onOpenItem = openItem) }
            composable<WatchlistRoute> {
                WatchlistScreen(
                    onAdd = { navController.navigate(AddProductRoute) { launchSingleTop = true } },
                    onOpenItem = openItem,
                )
            }
            composable<AddProductRoute> { AddProductScreen(onDone = { navController.popBackStack() }) }
            composable<SettingsRoute> { SettingsScreen() }
            composable<ItemDetailRoute> { entry -> ItemDetailScreen(entry.toRoute<ItemDetailRoute>().itemId) }
        }
    }
}
