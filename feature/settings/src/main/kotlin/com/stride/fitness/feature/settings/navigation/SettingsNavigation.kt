package com.stride.fitness.feature.settings.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.stride.fitness.feature.settings.SettingsRoute
import kotlinx.serialization.Serializable

@Serializable
data object SettingsDestination

fun NavController.navigateToSettings() = navigate(SettingsDestination) { launchSingleTop = true }

fun NavGraphBuilder.settingsScreen(appVersion: String, onBack: () -> Unit) {
    composable<SettingsDestination> { SettingsRoute(appVersion = appVersion, onBack = onBack) }
}
