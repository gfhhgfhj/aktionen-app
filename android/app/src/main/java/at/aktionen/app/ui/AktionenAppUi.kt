package at.aktionen.app.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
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
import at.aktionen.app.ui.navigation.EditProductsRoute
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

private const val SLIDE_MS = 280
private const val FADE_MS = 140

@Composable
fun AktionenAppUi(openItemId: Long? = null, onOpenedItem: () -> Unit = {}) {
    val navController = rememberNavController()
    val openItem: (Long) -> Unit = { id -> navController.navigate(ItemDetailRoute(id)) { launchSingleTop = true } }

    // A tapped notification for one offer opens that list item.
    LaunchedEffect(openItemId) {
        if (openItemId != null) {
            openItem(openItemId)
            onOpenedItem()
        }
    }

    val main: @Composable (TopLevelDestination, @Composable () -> Unit) -> Unit = { tab, content ->
        MainPage(
            tab = tab,
            onSelect = { item ->
                navController.navigate(item.route) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            },
            onSettings = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
            content = content,
        )
    }

    // Header and bottom bar belong to each page, so a page moves as one piece.
    // Sub-pages slide in over the page before and out again; tabs change with a
    // short fade in place (the old tab stays underneath, so nothing flickers).
    NavHost(
        navController = navController,
        startDestination = DealsRoute,
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        enterTransition = { if (targetState.destination.isSubPage()) slideInHorizontally(tween(SLIDE_MS)) { it } else fadeIn(tween(FADE_MS)) },
        exitTransition = {
            if (targetState.destination.isSubPage()) slideOutHorizontally(tween(SLIDE_MS)) { -it / 4 } else ExitTransition.KeepUntilTransitionsFinished
        },
        popEnterTransition = { if (initialState.destination.isSubPage()) slideInHorizontally(tween(SLIDE_MS)) { -it / 4 } else fadeIn(tween(FADE_MS)) },
        popExitTransition = { if (initialState.destination.isSubPage()) slideOutHorizontally(tween(SLIDE_MS)) { it } else fadeOut(tween(FADE_MS)) },
    ) {
        composable<DealsRoute> { main(topLevelDestinations[0]) { DealsScreen(onOpenItem = openItem) } }
        composable<PriceSearchRoute> { main(topLevelDestinations[1]) { PriceSearchScreen() } }
        composable<WatchlistRoute> {
            main(topLevelDestinations[2]) {
                WatchlistScreen(
                    onAdd = { navController.navigate(AddProductRoute) { launchSingleTop = true } },
                    onOpenItem = openItem,
                )
            }
        }
        composable<AddProductRoute> { entry ->
            val back = { navController.backFrom(entry) }
            SubPage(stringResource(R.string.watchlist_add), back) { AddProductScreen(onDone = back) }
        }
        composable<EditProductsRoute> { entry ->
            val back = { navController.backFrom(entry) }
            SubPage(stringResource(R.string.watchlist_edit), back) {
                AddProductScreen(onDone = back, itemId = entry.toRoute<EditProductsRoute>().itemId)
            }
        }
        composable<SettingsRoute> { entry ->
            SubPage(stringResource(R.string.settings_title), { navController.backFrom(entry) }) { SettingsScreen() }
        }
        composable<ItemDetailRoute> { entry ->
            val back = { navController.backFrom(entry) }
            // The list item's name, once it is loaded.
            var title by rememberSaveable { mutableStateOf("") }
            SubPage(title, back) {
                val itemId = entry.toRoute<ItemDetailRoute>().itemId
                ItemDetailScreen(
                    itemId,
                    onTitle = { title = it },
                    onEdit = { navController.navigate(EditProductsRoute(itemId)) { launchSingleTop = true } },
                    onDone = back,
                )
            }
        }
    }
}

private fun NavDestination.isSubPage(): Boolean =
    hasRoute(ItemDetailRoute::class) || hasRoute(AddProductRoute::class) || hasRoute(EditProductsRoute::class) || hasRoute(SettingsRoute::class)

/** Goes back once: a second tap while the page is already leaving does nothing. */
private fun NavController.backFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}

/** One of the three tabs: big title, gear button, bottom bar. */
@Composable
private fun MainPage(tab: TopLevelDestination, onSelect: (TopLevelDestination) -> Unit, onSettings: () -> Unit, content: @Composable () -> Unit) {
    Page(
        topBar = {
            BandBar(stringResource(tab.label), large = true, end = { BandButton(Icons.Filled.Settings, stringResource(R.string.settings_title), onSettings) })
        },
        bottomBar = { BottomBar(isSelected = { it == tab }, onSelect = onSelect) },
        content = content,
    )
}

/** A page opened from a tab: back button, no bottom bar. */
@Composable
private fun SubPage(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Page(
        topBar = {
            BandBar(title, large = false, start = { BandButton(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.action_back), onBack) })
        },
        bottomBar = {},
        content = content,
    )
}

@Composable
private fun Page(topBar: @Composable () -> Unit, bottomBar: @Composable () -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = topBar,
        bottomBar = bottomBar,
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) { content() }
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
