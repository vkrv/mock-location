package com.rzr2.pinmover

import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.rzr2.pinmover.debug.DebugLaunch
import com.rzr2.pinmover.domain.MapEndpoints
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.engine.MockEngineStore
import com.rzr2.pinmover.engine.SessionRestorer
import com.rzr2.pinmover.settings.AppearanceStore
import com.rzr2.pinmover.settings.ThemePreference
import com.rzr2.pinmover.ui.PinMoverApp
import com.rzr2.pinmover.ui.theme.PinMoverTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyDebugEndpointOverrides()
        applyDebugLaunchHooks()
        val nightOverride = debugNightOverride()
        setContent {
            val appearance by AppearanceStore.state.collectAsStateWithLifecycle()
            val systemDark = isSystemInDarkTheme()
            val darkTheme = nightOverride ?: when (appearance.theme) {
                ThemePreference.Light -> false
                ThemePreference.Dark -> true
                ThemePreference.System -> systemDark
            }
            PinMoverTheme(darkTheme = darkTheme, dynamicColor = appearance.dynamicColor) {
                PinMoverApp(darkTheme = darkTheme)
            }
        }
        // The mock service updates status off the main thread. Request a frame so
        // Stop returns the sheet, and the accessibility tree UiAutomator dumps,
        // to Idle even when the window would otherwise stay on the last frame.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var previous = MockEngineStore.current()
                MockEngineStore.status.collect { status ->
                    val decor = window.decorView
                    decor.postInvalidateOnAnimation()
                    val leftSession = previous is MockEngineStatus.Running ||
                        previous is MockEngineStatus.Starting ||
                        previous is MockEngineStatus.Stopping
                    previous = status
                    // API 37 dumps can keep the running sheet after Stop unless
                    // the accessibility tree is told the window content changed.
                    // requestLayout is omitted: it stalled API 29 Compose idle.
                    if (leftSession && status is MockEngineStatus.Idle) {
                        decor.post {
                            decor.sendAccessibilityEvent(
                                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED,
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        lifecycleScope.launch(Dispatchers.IO) {
            SessionRestorer.onVisibleLaunch(this@MainActivity)
        }
    }

    /**
     * Debug-only capture hook. The API 29 emulator image ignores
     * `cmd uimode night yes`, so design-QA launches with this extra.
     */
    private fun debugNightOverride(): Boolean? {
        if (!debugHooksEnabled()) return null
        val override = when (intent.getStringExtra(EXTRA_NIGHT_MODE)) {
            "yes" -> true
            "no" -> false
            else -> null
        }
        DebugLaunch.nightMode = override
        return override
    }

    private fun applyDebugEndpointOverrides() {
        if (!debugHooksEnabled()) return
        MapEndpoints.override(
            styleLightUrl = intent.getStringExtra(EXTRA_MAP_STYLE_URL),
            styleDarkUrl = intent.getStringExtra(EXTRA_MAP_STYLE_URL),
            photonBaseUrl = intent.getStringExtra(EXTRA_PHOTON_BASE_URL),
        )
    }

    private fun applyDebugLaunchHooks() {
        DebugLaunch.clear()
        tileStart = intent.getBooleanExtra(EXTRA_TILE_START, false)
        if (!debugHooksEnabled()) return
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
        DebugLaunch.overlayRationale = intent.getBooleanExtra(DebugLaunch.EXTRA_OVERLAY_RATIONALE, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_OVERLAY_RATIONALE) == "true"
        DebugLaunch.startJoystick = intent.getBooleanExtra(DebugLaunch.EXTRA_START_JOYSTICK, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_START_JOYSTICK) == "true"
        DebugLaunch.widgetCollapsed = intent.getBooleanExtra(DebugLaunch.EXTRA_WIDGET_COLLAPSED, false) ||
            intent.getStringExtra(DebugLaunch.EXTRA_WIDGET_COLLAPSED) == "true"
    }

    private fun debugHooksEnabled(): Boolean = BuildConfig.ENABLE_DEBUG_HOOKS

    companion object {
        const val EXTRA_NIGHT_MODE = "pinmover_night_mode"
        const val EXTRA_MAP_STYLE_URL = "pinmover_map_style_url"
        const val EXTRA_PHOTON_BASE_URL = "pinmover_photon_base_url"
        const val EXTRA_OPEN_ROUTES = DebugLaunch.EXTRA_OPEN_ROUTES
        const val EXTRA_SEED_ROUTE = DebugLaunch.EXTRA_SEED_ROUTE
        const val EXTRA_START_ROUTE = DebugLaunch.EXTRA_START_ROUTE
        const val EXTRA_GPX_ERROR = DebugLaunch.EXTRA_GPX_ERROR
        const val EXTRA_TILE_START = "pinmover_tile_start"
    }

    var tileStart: Boolean = false
        private set
}
