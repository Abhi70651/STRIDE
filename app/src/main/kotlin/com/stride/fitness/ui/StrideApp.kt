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
import androidx.compose.runtime.LaunchedEffect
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
import com.stride.fitness.feature.tracking.navigation.LiveWorkoutDestination
import com.stride.fitness.feature.tracking.navigation.liveWorkoutScreen
import com.stride.fitness.feature.tracking.navigation.navigateToLiveWorkout
import com.stride.fitness.feature.tracking.navigation.navigateToWorkoutSummary
import com.stride.fitness.feature.tracking.navigation.workoutSummaryScreen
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

/**
 * @param openLiveWorkout set when the app was opened from the workout notification; the live
 * screen is shown once and [onLiveWorkoutOpened] is called.
 */
@Composable
fun StrideApp(
    appVersion: String,
    openLiveWorkout: Boolean = false,
    onLiveWorkoutOpened: () -> Unit = {},
    navController: NavHostController = rememberNavController(),
) {
    LaunchedEffect(openLiveWorkout) {
        if (openLiveWorkout) {
            navController.navigateToLiveWorkout()
            onLiveWorkoutOpened()
        }
    }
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
                onOpenWorkout = { navController.navigateToWorkoutSummary(it) },
            )
            trackScreen(
                onStartWorkout = { navController.navigateToLiveWorkout(startActivityType = it) },
                onOpenLiveWorkout = { navController.navigateToLiveWorkout() },
                onOpenWorkoutSummary = { navController.navigateToWorkoutSummary(it) },
            )
            historyScreen(
                onStartActivity = { navController.navigateToTopLevel(TopLevelDestination.TRACK) },
                onOpenWorkout = { navController.navigateToWorkoutSummary(it) },
            )
            liveWorkoutScreen(
                onClose = navController::popBackStack,
                // The summary replaces the live screen, so Back does not return to a finished session.
                onWorkoutSaved = { id ->
                    navController.navigateToWorkoutSummary(id) { popUpTo<LiveWorkoutDestination> { inclusive = true } }
                },
            )
            workoutSummaryScreen(onBack = navController::popBackStack)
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
