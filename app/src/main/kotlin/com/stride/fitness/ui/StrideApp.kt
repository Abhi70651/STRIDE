package com.stride.fitness.ui

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.stride.fitness.R
import com.stride.fitness.core.designsystem.icon.StrideIcon
import com.stride.fitness.core.designsystem.icon.StrideIcons
import com.stride.fitness.feature.activityselection.navigation.TrackDestination
import com.stride.fitness.feature.activityselection.navigation.trackScreen
import com.stride.fitness.feature.dashboard.navigation.HomeDestination
import com.stride.fitness.feature.dashboard.navigation.homeScreen
import com.stride.fitness.feature.history.navigation.HistoryDestination
import com.stride.fitness.feature.history.navigation.historyScreen
import com.stride.fitness.feature.profile.navigation.ProfileDestination
import com.stride.fitness.feature.profile.navigation.profileScreen
import com.stride.fitness.feature.progress.navigation.ProgressDestination
import com.stride.fitness.feature.progress.navigation.progressScreen
import com.stride.fitness.feature.settings.navigation.navigateToSettings
import com.stride.fitness.feature.settings.navigation.settingsScreen
import kotlin.reflect.KClass

/** The five bottom-navigation tabs. */
enum class TopLevelDestination(
    val route: Any,
    val routeClass: KClass<*>,
    @DrawableRes val icon: Int,
    @StringRes val label: Int,
) {
    HOME(HomeDestination, HomeDestination::class, StrideIcons.Home, R.string.nav_home),
    TRACK(TrackDestination, TrackDestination::class, StrideIcons.Track, R.string.nav_track),
    HISTORY(HistoryDestination, HistoryDestination::class, StrideIcons.History, R.string.nav_history),
    PROGRESS(ProgressDestination, ProgressDestination::class, StrideIcons.Progress, R.string.nav_progress),
    PROFILE(ProfileDestination, ProfileDestination::class, StrideIcons.Profile, R.string.nav_profile),
}

@Composable
fun StrideApp(appVersion: String, navController: NavHostController = rememberNavController()) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = TopLevelDestination.entries.any { currentDestination.isOn(it) }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                StrideBottomBar(currentDestination) { navController.navigateToTopLevel(it) }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = HomeDestination,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            homeScreen(
                onStartActivity = { navController.navigateToTopLevel(TopLevelDestination.TRACK) },
                onSetGoal = { navController.navigateToTopLevel(TopLevelDestination.PROFILE) },
            )
            trackScreen()
            historyScreen(onStartActivity = { navController.navigateToTopLevel(TopLevelDestination.TRACK) })
            progressScreen()
            profileScreen(onOpenSettings = navController::navigateToSettings)
            settingsScreen(appVersion = appVersion, onBack = navController::popBackStack)
        }
    }
}

@Composable
private fun StrideBottomBar(currentDestination: NavDestination?, onNavigate: (TopLevelDestination) -> Unit) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        TopLevelDestination.entries.forEach { destination ->
            NavigationBarItem(
                selected = currentDestination.isOn(destination),
                onClick = { onNavigate(destination) },
                icon = { StrideIcon(destination.icon, contentDescription = null) },
                label = { Text(stringResource(destination.label)) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    indicatorColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            )
        }
    }
}

private fun NavDestination?.isOn(destination: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(destination.routeClass) } == true

/** Standard tab behaviour: one copy per tab, tab state saved and restored, back returns to Home. */
private fun NavHostController.navigateToTopLevel(destination: TopLevelDestination) {
    navigate(destination.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
