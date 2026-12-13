package at.aktionen.app.ui

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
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
import at.aktionen.app.ui.deals.DealsScreen
import at.aktionen.app.ui.detail.ItemDetailScreen
import at.aktionen.app.ui.navigation.AddProductRoute
import at.aktionen.app.ui.navigation.DealsRoute
import at.aktionen.app.ui.navigation.ItemDetailRoute
import at.aktionen.app.ui.navigation.SettingsRoute
import at.aktionen.app.ui.navigation.PriceSearchRoute
import at.aktionen.app.ui.search.PriceSearchScreen
import at.aktionen.app.ui.navigation.WatchlistRoute
import at.aktionen.app.ui.settings.SettingsScreen
import at.aktionen.app.ui.theme.AppTheme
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
    TopLevelDestination(PriceSearchRoute, PriceSearchRoute::class, R.string.nav_search, Icons.Filled.Search),
    TopLevelDestination(WatchlistRoute, WatchlistRoute::class, R.string.nav_watchlist, Icons.AutoMirrored.Filled.List),
)

/** Space the floating navigation bar covers; lists add it below their last item. */
private val NavBarSpace = 92.dp

/** Bottom padding for scrolling content so nothing ends up under the floating bar. */
val LocalBottomBarSpace = compositionLocalOf { 0.dp }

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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AktionenAppUi(openItemId: Long? = null, onOpenedItem: () -> Unit = {}) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val destination = backStackEntry?.destination
    // Sub-screens get a back button and no navigation bar.
    val onSubScreen = destination.isOn(AddProductRoute::class) || destination.isOn(ItemDetailRoute::class) ||
        destination.isOn(SettingsRoute::class)
    val openItem: (Long) -> Unit = { id -> navController.navigate(ItemDetailRoute(id)) { launchSingleTop = true } }

    // A tapped notification for one offer opens that list item.
    LaunchedEffect(openItemId) {
        if (openItemId != null) {
            openItem(openItemId)
            onOpenedItem()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(titleFor(destination)),
                        style = if (onSubScreen) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                    )
                },
                navigationIcon = {
                    if (onSubScreen) {
                        FilledTonalIconButton(
                            onClick = { navController.popBackStack() },
                            colors = neutralIconButton(),
                            modifier = Modifier.padding(start = 8.dp, end = 4.dp).size(48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                        }
                    }
                },
                actions = {
                    if (!onSubScreen) {
                        FilledTonalIconButton(
                            onClick = { navController.navigate(SettingsRoute) { launchSingleTop = true } },
                            colors = neutralIconButton(),
                            modifier = Modifier.padding(end = 12.dp).size(48.dp),
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings_title))
                        }
                    }
                },
                expandedHeight = if (onSubScreen) TopAppBarDefaults.TopAppBarExpandedHeight else 64.dp,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)) {
            CompositionLocalProvider(LocalBottomBarSpace provides if (onSubScreen) 16.dp else NavBarSpace) {
                NavHost(
                    navController = navController,
                    startDestination = DealsRoute,
                    modifier = Modifier.fillMaxSize(),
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
                    composable<PriceSearchRoute> { PriceSearchScreen() }
                    composable<ItemDetailRoute> { entry -> ItemDetailScreen(entry.toRoute<ItemDetailRoute>().itemId) }
                }
            }
            AnimatedVisibility(
                visible = !onSubScreen,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingNavBar(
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
        }
    }
}

/** A floating pill with the three main screens; every item keeps its label. */
@Composable
private fun FloatingNavBar(
    isSelected: (TopLevelDestination) -> Boolean,
    onSelect: (TopLevelDestination) -> Unit,
) {
    Surface(
        shape = CircleShape,
        color = AppTheme.colors.navBar,
        shadowElevation = 8.dp,
        modifier = Modifier.navigationBarsPadding().padding(bottom = 12.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 6.dp, vertical = 4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            topLevelDestinations.forEach { item ->
                NavItem(item, selected = isSelected(item), onClick = { onSelect(item) })
            }
        }
    }
}

@Composable
private fun NavItem(item: TopLevelDestination, selected: Boolean, onClick: () -> Unit) {
    val indicator by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0f),
        label = "indicator",
    )
    val content by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "content",
    )
    Column(
        Modifier
            .widthIn(min = 84.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 6.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Box(
            Modifier.background(indicator, CircleShape).padding(PaddingValues(horizontal = 16.dp, vertical = 2.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(item.icon, contentDescription = null, tint = content, modifier = Modifier.size(24.dp))
        }
        Text(
            stringResource(item.label),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = content,
            maxLines = 1,
        )
    }
}


/** Back and settings buttons: a quiet grey circle, so they don't compete with the content. */
@Composable
private fun neutralIconButton(): IconButtonColors = IconButtonDefaults.filledTonalIconButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
)
