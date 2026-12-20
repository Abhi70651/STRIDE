package com.stride.fitness

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stride.fitness.core.designsystem.theme.StrideTheme
import com.stride.fitness.core.tracking.TrackingIntents
import com.stride.fitness.domain.model.ThemePreference
import com.stride.fitness.ui.StrideApp
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainActivityViewModel by viewModels()

    /** True when opened from the workout notification; consumed once by [StrideApp]. */
    private var openLiveWorkout by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        // Hold the splash until the theme preference is known, avoiding a light/dark flash.
        splashScreen.setKeepOnScreenCondition { viewModel.uiState.value is MainActivityUiState.Loading }
        enableEdgeToEdge()
        // On recreation the request was already handled (and the back stack restored).
        if (savedInstanceState == null) handleIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val darkTheme = when ((state as? MainActivityUiState.Ready)?.theme ?: ThemePreference.SYSTEM) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }
            // Status/navigation bar icons follow the in-app theme, not just the system setting.
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
                onDispose {}
            }
            StrideTheme(darkTheme = darkTheme) {
                StrideApp(
                    appVersion = BuildConfig.VERSION_NAME,
                    openLiveWorkout = openLiveWorkout,
                    onLiveWorkoutOpened = { openLiveWorkout = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(TrackingIntents.EXTRA_OPEN_LIVE_WORKOUT, false) == true) {
            openLiveWorkout = true
            intent.removeExtra(TrackingIntents.EXTRA_OPEN_LIVE_WORKOUT)
        }
    }
}
