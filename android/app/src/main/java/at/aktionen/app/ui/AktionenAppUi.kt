package at.aktionen.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import at.aktionen.app.R
import at.aktionen.app.ui.add.AddProductScreen
import at.aktionen.app.ui.common.BandBar
import at.aktionen.app.ui.common.BandButton
import at.aktionen.app.ui.deals.DealsScreen
import at.aktionen.app.ui.detail.ItemDetailScreen
import at.aktionen.app.ui.navigation.AddProductRoute
import at.aktionen.app.ui.navigation.DealsRoute
import at.aktionen.app.ui.navigation.ItemDetailRoute
import at.aktionen.app.ui.navigation.PriceSearchRoute
import at.aktionen.app.ui.navigation.SettingsRoute
import at.aktionen.app.ui.navigation.WatchlistRoute
import at.aktionen.app.ui.search.PriceSearchScreen
import at.aktionen.app.ui.settings.SettingsScreen
import at.aktionen.app.ui.theme.AppTheme
import at.aktionen.app.ui.watchlist.WatchlistScreen
import kotlin.reflect.KClass

private data class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @StringRes val label: Int,
    @DrawableRes val icon: Int,
)

private val topLevelDestinations = listOf(
    TopLevelDestination(DealsRoute, DealsRoute::class, R.string.nav_deals, R.drawable.ic_tag),
    TopLevelDestination(PriceSearchRoute, PriceSearchRoute::class, R.string.nav_search, R.drawable.ic_search),
    TopLevelDestination(WatchlistRoute, WatchlistRoute::class, R.string.nav_watchlist, R.drawable.ic_checklist),
)

/** Space below the last item of a list. */
val LocalBottomBarSpace = compositionLocalOf { 16.dp }

private fun NavDestination?.isOn(routeClass: KClass<*>): Boolean =
    this?.hierarchy?.any { it.hasRoute(routeClass) } == true

@StringRes
private fun titleFor(destination: NavDestination?): Int = when {
    destination.isOn(SettingsRoute::class) -> R.string.settings_title
    destination.isOn(AddProductRoute::class) -> R.string.watchlist_add
    destination.isOn(ItemDetailRoute::class) -> R.string.detail_title
    destination.isOn(WatchlistRoute::class) -> R.string.nav_watchlist
    destination.isOn(PriceSearchRoute::class) -> R.string.nav_search
    else -> R.string.nav_deals
}

@Composable
fun AktionenAppUi(openItemId: Long? = null, onOpenedItem: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // Sub-screens get a back button and no navigation bar.
    val onSubScreen = destination.isOn(AddProductRoute::class) || destination.isOn(ItemDetailRoute::class) ||
        destination.isOn(SettingsRoute::class)
    val openItem: (Long) -> Unit = { id -> navController.navigate(ItemDetailRoute(id)) { launchSingleTop = true } }

    // The product page shows the list item's name once it is loaded.
    // Saved, so it survives a switch between light and dark.
    var itemTitle by rememberSaveable { mutableStateOf<String?>(null) }

    // A tapped notification for one offer opens that list item.
    LaunchedEffect(openItemId) {
        if (openItemId != null) {
            openItem(openItemId)
            onOpenedItem()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            BandBar(
                title = itemTitle?.takeIf { destination.isOn(ItemDetailRoute::class) } ?: stringResource(titleFor(destination)),
                large = !onSubScreen,
                start = if (onSubScreen) {
                    { BandButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back)) { navController.popBackStack() } }
                } else {
                    null
                },
                end = if (!onSubScreen) {
                    { BandButton(Icons.Filled.Settings, stringResource(R.string.settings_title)) { navController.navigate(SettingsRoute) { launchSingleTop = true } } }
                } else {
                    null
                },
            )
        },
        bottomBar = {
            if (!onSubScreen) {
                BottomBar(
                    isSelected = { destination.isOn(it.routeClass) },
                    onSelect = { item ->
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                )
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            NavHost(navController = navController, startDestination = DealsRoute, modifier = Modifier.fillMaxSize()) {
                composable<DealsRoute> { DealsScreen(onOpenItem = openItem) }
                composable<WatchlistRoute> {
                    WatchlistScreen(
                        onAdd = { navController.navigate(AddProductRoute) { launchSingleTop = true } },
                        onOpenItem = openItem,
                    )
                }
                composable<AddProductRoute> { AddProductScreen(onDone = { navController.popBackStack() }) }
                composable<SettingsRoute> { SettingsScreen() }
                composable<PriceSearchRoute> { PriceSearchScreen() }
                composable<ItemDetailRoute> { entry ->
                    ItemDetailScreen(
                        entry.toRoute<ItemDetailRoute>().itemId,
                        onTitle = { itemTitle = it },
                        onDone = { navController.popBackStack() },
                    )
                }
            }
        }
    }
}

/** The three main screens; every item keeps its label. */
@Composable
private fun BottomBar(isSelected: (TopLevelDestination) -> Boolean, onSelect: (TopLevelDestination) -> Unit) {
    Column(Modifier.background(AppTheme.colors.navBar)) {
        HorizontalDivider(color = AppTheme.colors.hairline)
        Row(Modifier.fillMaxWidth().navigationBarsPadding().selectableGroup()) {
            topLevelDestinations.forEach { item ->
                val selected = isSelected(item)
                val color by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "nav",
                )
                Column(
                    Modifier
                        .weight(1f)
                        .selectable(selected = selected, onClick = { onSelect(item) }, role = Role.Tab)
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Icon(ImageVector.vectorResource(item.icon), contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
                    Text(
                        stringResource(item.label),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
                        color = color,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
