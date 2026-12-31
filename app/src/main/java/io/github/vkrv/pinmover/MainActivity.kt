package io.github.vkrv.pinmover

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import io.github.vkrv.pinmover.debug.DebugLaunch
import io.github.vkrv.pinmover.domain.MapEndpoints
import io.github.vkrv.pinmover.ui.PinMoverApp
import io.github.vkrv.pinmover.ui.theme.PinMoverTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyDebugEndpointOverrides()
        applyDebugLaunchHooks()
        val nightOverride = debugNightOverride()
        setContent {
            val darkTheme = nightOverride ?: isSystemInDarkTheme()
            PinMoverTheme(darkTheme = darkTheme) {
                PinMoverApp(darkTheme = darkTheme)
            }
        }
    }

    /**
     * Debug-only capture hook. The API 29 emulator image ignores
     * `cmd uimode night yes`, so design-QA launches with this extra.
     */
    private fun debugNightOverride(): Boolean? {
        if (!isDebuggable()) return null
        return when (intent.getStringExtra(EXTRA_NIGHT_MODE)) {
            "yes" -> true
            "no" -> false
            else -> null
        }
    }

    private fun applyDebugEndpointOverrides() {
        if (!isDebuggable()) return
        MapEndpoints.override(
            styleLightUrl = intent.getStringExtra(EXTRA_MAP_STYLE_URL),
            styleDarkUrl = intent.getStringExtra(EXTRA_MAP_STYLE_URL),
            photonBaseUrl = intent.getStringExtra(EXTRA_PHOTON_BASE_URL),
        )
    }

    private fun applyDebugLaunchHooks() {
        DebugLaunch.clear()
        if (!isDebuggable()) return
        DebugLaunch.openRoutes = intent.getBooleanExtra(DebugLaunch.EXTRA_OPEN_ROUTES, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_OPEN_ROUTES) == "true"
        DebugLaunch.seedRoute = intent.getBooleanExtra(DebugLaunch.EXTRA_SEED_ROUTE, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_SEED_ROUTE) == "true"
        DebugLaunch.startRoute = intent.getBooleanExtra(DebugLaunch.EXTRA_START_ROUTE, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_START_ROUTE) == "true"
        DebugLaunch.gpxError = intent.getStringExtra(DebugLaunch.EXTRA_GPX_ERROR)
        DebugLaunch.playbackPaused = intent.getBooleanExtra(DebugLaunch.EXTRA_PLAYBACK_PAUSED, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_PLAYBACK_PAUSED) == "true"
        DebugLaunch.playbackRate = intent.getStringExtra(DebugLaunch.EXTRA_PLAYBACK_RATE)?.toDoubleOrNull()
            ?: intent.getDoubleExtra(DebugLaunch.EXTRA_PLAYBACK_RATE, Double.NaN).takeIf { !it.isNaN() }
    }

    private fun isDebuggable(): Boolean =
        applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

    companion object {
        const val EXTRA_NIGHT_MODE = "pinmover_night_mode"
        const val EXTRA_MAP_STYLE_URL = "pinmover_map_style_url"
        const val EXTRA_PHOTON_BASE_URL = "pinmover_photon_base_url"
        const val EXTRA_OPEN_ROUTES = DebugLaunch.EXTRA_OPEN_ROUTES
        const val EXTRA_SEED_ROUTE = DebugLaunch.EXTRA_SEED_ROUTE
        const val EXTRA_START_ROUTE = DebugLaunch.EXTRA_START_ROUTE
        const val EXTRA_GPX_ERROR = DebugLaunch.EXTRA_GPX_ERROR
    }
}
