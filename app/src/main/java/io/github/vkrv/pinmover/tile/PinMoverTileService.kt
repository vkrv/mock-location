package io.github.vkrv.pinmover.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import io.github.vkrv.pinmover.MainActivity
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.SetupEvaluator
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.engine.TileAction
import io.github.vkrv.pinmover.engine.TileCommand
import io.github.vkrv.pinmover.map.MapPreferences
import io.github.vkrv.pinmover.service.MockLocationService
import io.github.vkrv.pinmover.setup.AndroidSetupChecker

/**
 * Quick Settings tile. Stop talks to the running foreground service. Start
 * obeys location FGS rules: direct start only when legal, otherwise open Map.
 */
class PinMoverTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        val running = isRunning()
        val lastPin = MapPreferences(this).lastPin()
        val setupReady = SetupEvaluator.evaluate(AndroidSetupChecker(this).snapshot(null)).ready
        when (
            TileAction.decide(
                running = running,
                lastPinPresent = lastPin != null,
                setupReady = setupReady,
                directStartAllowed = TileAction.directStartAllowed(Build.VERSION.SDK_INT),
            )
        ) {
            TileCommand.Stop -> MockLocationService.stop(this)
            TileCommand.StartDirect -> {
                try {
                    MockLocationService.start(this, lastPin!!)
                } catch (_: Exception) {
                    openApp(startWhenVisible = true)
                }
            }
            TileCommand.OpenAppToStart -> openApp(startWhenVisible = true)
            TileCommand.OpenApp -> openApp(startWhenVisible = false)
        }
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val running = isRunning()
        tile.label = getString(R.string.app_name)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = TileAction.subtitle(running)
        }
        tile.state = if (running) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.contentDescription = getString(
            if (running) R.string.tile_content_on else R.string.tile_content_off,
        )
        tile.updateTile()
    }

    private fun isRunning(): Boolean {
        val status = MockEngineStore.current()
        return status is MockEngineStatus.Running || status is MockEngineStatus.Starting
    }

    private fun openApp(startWhenVisible: Boolean) {
        val intent = Intent(this, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .putExtra(MainActivity.EXTRA_TILE_START, startWhenVisible)
        val pending = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION", "StartActivityAndCollapseDeprecated")
            startActivityAndCollapse(intent)
        }
    }
}
