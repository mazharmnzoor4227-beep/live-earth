package com.liveearth.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.activity.viewModels
import com.liveearth.app.ui.AppScreen
import com.liveearth.app.ui.AppViewModel
import com.liveearth.app.ui.CreditsScreen
import com.liveearth.app.ui.MapScreen
import com.liveearth.app.ui.SettingsScreen
import com.liveearth.app.ui.theme.LiveEarthTheme

/**
 * Single-activity app (spec §Tech stack). Screen changes use shared-element
 * style transitions, 300–450 ms ease-out cubic — no hard cuts.
 */
class MainActivity : ComponentActivity() {

    private val vm: AppViewModel by viewModels()

    private val locationPermissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            // Denying never blocks the app — the Karachi fallback applies.
            vm.locateInitialPosition()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        askLocationPermissionOnce()

        setContent {
            LiveEarthTheme {
                LiveEarthApp(vm)
            }
        }
    }

    /** Location permission is asked once, with a clear reason (spec §4). */
    private fun askLocationPermissionOnce() {
        val prefs = getSharedPreferences("live_earth_settings", MODE_PRIVATE)
        if (prefs.getBoolean("location_asked", false)) return
        prefs.edit().putBoolean("location_asked", true).apply()

        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) {
            locationPermissionRequest.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                )
            )
        }
    }
}

@Composable
private fun LiveEarthApp(vm: AppViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()

    // Back works on Settings and Credits; the map screen has no back button (spec §2).
    BackHandler(enabled = state.screen != AppScreen.Map) {
        vm.backToMap()
    }

    AnimatedContent(
        targetState = state.screen,
        transitionSpec = {
            // 350 ms ease-out cubic, directional slide — spec §Motion.
            val direction = if (targetState == AppScreen.Map) -1 else 1
            (slideInHorizontally(tween(350, easing = EaseOutCubic)) { it / 4 * direction } +
                fadeIn(tween(350, easing = EaseOutCubic)))
                .togetherWith(
                    slideOutHorizontally(tween(350, easing = EaseOutCubic)) { -it / 4 * direction } +
                        fadeOut(tween(350, easing = EaseOutCubic))
                )
        },
        label = "screenTransition",
        modifier = Modifier,
    ) { screen ->
        when (screen) {
            AppScreen.Map -> MapScreen(vm)
            AppScreen.Settings -> SettingsScreen(
                onBack = vm::backToMap,
                onOpenCredits = vm::openCredits,
                showCameraKeyHint = state.showCameraKeyHint,
                onConsumeCameraKeyHint = vm::consumeCameraKeyHint,
            )
            AppScreen.Credits -> CreditsScreen(onBack = vm::backToMap)
        }
    }
}
