package io.github.vkrv.pinmover

import android.content.pm.ApplicationInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import io.github.vkrv.pinmover.ui.PinMoverApp
import io.github.vkrv.pinmover.ui.theme.PinMoverTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val nightOverride = debugNightOverride()
        setContent {
            PinMoverTheme(darkTheme = nightOverride ?: isSystemInDarkTheme()) {
                PinMoverApp()
            }
        }
    }

    /**
     * Debug-only capture hook. The API 29 emulator image ignores
     * `cmd uimode night yes`, so design-QA launches with this extra.
     */
    private fun debugNightOverride(): Boolean? {
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (!debuggable) return null
        return when (intent.getStringExtra(EXTRA_NIGHT_MODE)) {
            "yes" -> true
            "no" -> false
            else -> null
        }
    }

    companion object {
        const val EXTRA_NIGHT_MODE = "pinmover_night_mode"
    }
}
