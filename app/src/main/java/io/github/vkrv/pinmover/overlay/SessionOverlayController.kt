package io.github.vkrv.pinmover.overlay

import android.content.Context
import android.content.res.Configuration
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.vkrv.pinmover.debug.DebugLaunch
import io.github.vkrv.pinmover.engine.PlaybackStore
import io.github.vkrv.pinmover.engine.PlaybackWidgetMapper
import io.github.vkrv.pinmover.engine.ScanDirection
import io.github.vkrv.pinmover.service.MockLocationService
import io.github.vkrv.pinmover.settings.AppearancePreferences
import io.github.vkrv.pinmover.settings.ThemePreference
import io.github.vkrv.pinmover.ui.overlay.JoystickOverlay
import io.github.vkrv.pinmover.ui.overlay.PlaybackWidgetOverlay
import io.github.vkrv.pinmover.ui.theme.PinMoverTheme

/**
 * Hosts the playback widget and joystick as WindowManager overlays from the
 * mock foreground service. The overlays never talk to mock providers.
 */
class SessionOverlayController(
    private val context: Context,
) {
    private val main = Handler(Looper.getMainLooper())
    private val preferences = OverlayPreferences(context)
    private val widgetHost = OverlayWindowHost(context)
    private val joystickHost = OverlayWindowHost(context)
    private var widgetX = 0
    private var widgetY = 0
    private var joystickX = 0
    private var joystickY = 0
    private var widgetCollapsedShown: Boolean? = null
    private var joystickCollapsedShown: Boolean? = null

    fun refresh() {
        main.post { render() }
    }

    fun rebuild() {
        main.post {
            widgetHost.hide()
            joystickHost.hide()
            widgetCollapsedShown = null
            joystickCollapsedShown = null
            render()
        }
    }

    fun onConfigurationChanged() {
        main.post {
            widgetHost.hide()
            joystickHost.hide()
            widgetCollapsedShown = null
            joystickCollapsedShown = null
            render()
        }
    }

    fun destroy() {
        main.post {
            widgetHost.hide()
            joystickHost.hide()
            widgetCollapsedShown = null
            joystickCollapsedShown = null
        }
    }

    private fun render() {
        if (!OverlayPermission.canDraw(context)) {
            widgetHost.hide()
            joystickHost.hide()
            widgetCollapsedShown = null
            joystickCollapsedShown = null
            return
        }
        renderWidget()
        renderJoystick()
    }

    private fun renderWidget() {
        val session = PlaybackStore.current()
        val joystickActive = preferences.joystickEnabled && io.github.vkrv.pinmover.engine.JoystickStore.current() != null
        val state = PlaybackWidgetMapper.map(
            session = session,
            overlayGranted = true,
            settingEnabled = preferences.showPlaybackWidget,
            widgetClosed = preferences.widgetClosed,
            collapsed = preferences.widgetCollapsed,
            joystickActive = joystickActive,
        )
        if (!state.visible) {
            widgetHost.hide()
            widgetCollapsedShown = null
            return
        }
        if (widgetHost.isShowing && widgetCollapsedShown == state.collapsed) {
            return
        }
        widgetHost.hide()
        val position = currentWidgetPosition(state.collapsed)
        widgetX = position.x
        widgetY = position.y
        widgetCollapsedShown = state.collapsed
        widgetHost.show(position) {
            val playback by PlaybackStore.state.collectAsState()
            val joystick by io.github.vkrv.pinmover.engine.JoystickStore.state.collectAsState()
            val live = PlaybackWidgetMapper.map(
                session = playback,
                overlayGranted = OverlayPermission.canDraw(context),
                settingEnabled = preferences.showPlaybackWidget,
                widgetClosed = preferences.widgetClosed,
                collapsed = preferences.widgetCollapsed,
                joystickActive = preferences.joystickEnabled && joystick != null,
            )
            if (!live.visible) return@show
            PinMoverTheme(darkTheme = isDark(), dynamicColor = dynamicColor()) {
                PlaybackWidgetOverlay(
                    state = live,
                    onRewind = { MockLocationService.rewind(context) },
                    onPauseResume = {
                        if (live.paused) MockLocationService.resume(context) else MockLocationService.pause(context)
                    },
                    onFastForward = { MockLocationService.fastForward(context) },
                    onRate = { MockLocationService.setRate(context, it) },
                    onHoldScan = { MockLocationService.holdScan(context, it) },
                    onCollapse = {
                        preferences.widgetCollapsed = true
                        widgetHost.hide()
                        refresh()
                    },
                    onExpand = {
                        preferences.widgetCollapsed = false
                        widgetHost.hide()
                        refresh()
                    },
                    onClose = {
                        preferences.widgetClosed = true
                        MockLocationService.notifyOverlaysChanged(context)
                    },
                    onResumeRoute = { MockLocationService.resumeRouteFromJoystick(context) },
                    onStopAndRestore = { MockLocationService.stop(context) },
                    onDrag = { dx, dy ->
                        widgetX += dx.toInt()
                        widgetY += dy.toInt()
                        widgetHost.moveTo(OverlayPosition(widgetX, widgetY, OverlayEdge.End.name))
                    },
                    onDragEnd = {
                        val snapped = snap(widgetX, widgetY, if (live.collapsed) 48 else 320, if (live.collapsed) 48 else 140)
                        widgetX = snapped.x
                        widgetY = snapped.y
                        widgetHost.moveTo(snapped)
                        preferences.saveWidgetPosition(snapped)
                    },
                )
            }
        }
    }

    private fun renderJoystick() {
        if (!preferences.joystickEnabled) {
            joystickHost.hide()
            joystickCollapsedShown = null
            return
        }
        val collapsed = preferences.joystickCollapsed
        if (joystickHost.isShowing && joystickCollapsedShown == collapsed) {
            return
        }
        joystickHost.hide()
        val position = currentJoystickPosition(collapsed)
        joystickX = position.x
        joystickY = position.y
        joystickCollapsedShown = collapsed
        joystickHost.show(position) {
            val joystick by io.github.vkrv.pinmover.engine.JoystickStore.state.collectAsState()
            val speed = joystick?.fix?.selectedSpeedMps ?: preferences.defaultSpeedMps
            PinMoverTheme(darkTheme = isDark(), dynamicColor = dynamicColor()) {
                JoystickOverlay(
                    collapsed = preferences.joystickCollapsed,
                    padSizeDp = preferences.joystickSizeDp,
                    opacity = preferences.joystickOpacity,
                    speedMps = speed,
                    onVector = { x, y -> MockLocationService.joystickVector(context, x, y) },
                    onSpeed = { MockLocationService.joystickSpeed(context, it) },
                    onCollapse = {
                        preferences.joystickCollapsed = true
                        joystickHost.hide()
                        refresh()
                    },
                    onExpand = {
                        preferences.joystickCollapsed = false
                        joystickHost.hide()
                        refresh()
                    },
                    onClose = { MockLocationService.closeJoystick(context) },
                    onDragWindow = { dx, dy ->
                        joystickX += dx.toInt()
                        joystickY += dy.toInt()
                        joystickHost.moveTo(OverlayPosition(joystickX, joystickY, OverlayEdge.End.name))
                    },
                    onDragWindowEnd = {
                        val width = if (preferences.joystickCollapsed) 48 else preferences.joystickSizeDp + 48
                        val height = if (preferences.joystickCollapsed) 48 else preferences.joystickSizeDp + 160
                        val snapped = snap(joystickX, joystickY, width, height)
                        joystickX = snapped.x
                        joystickY = snapped.y
                        joystickHost.moveTo(snapped)
                        preferences.saveJoystickPosition(snapped)
                    },
                )
            }
        }
    }

    private fun currentWidgetPosition(collapsed: Boolean): OverlayPosition {
        val saved = preferences.widgetPosition()
        val width = if (collapsed) dp(48) else dp(320)
        val height = if (collapsed) dp(48) else dp(140)
        return if (saved != null) {
            OverlaySnap.clamp(saved, width, height, screenWidth(), screenHeight(), dp(12))
        } else {
            OverlaySnap.snapToEdge(
                x = screenWidth(),
                y = screenHeight() / 3,
                viewWidth = width,
                viewHeight = height,
                screenWidth = screenWidth(),
                screenHeight = screenHeight(),
                margin = dp(12),
            )
        }
    }

    private fun currentJoystickPosition(collapsed: Boolean): OverlayPosition {
        val saved = preferences.joystickPosition()
        val width = if (collapsed) dp(48) else dp(preferences.joystickSizeDp + 48)
        val height = if (collapsed) dp(48) else dp(preferences.joystickSizeDp + 160)
        return if (saved != null) {
            OverlaySnap.clamp(saved, width, height, screenWidth(), screenHeight(), dp(12))
        } else {
            OverlaySnap.snapToEdge(
                x = 0,
                y = screenHeight() / 2,
                viewWidth = width,
                viewHeight = height,
                screenWidth = screenWidth(),
                screenHeight = screenHeight(),
                margin = dp(12),
            )
        }
    }

    private fun snap(x: Int, y: Int, widthDp: Int, heightDp: Int): OverlayPosition =
        OverlaySnap.snapToEdge(
            x = x,
            y = y,
            viewWidth = dp(widthDp),
            viewHeight = dp(heightDp),
            screenWidth = screenWidth(),
            screenHeight = screenHeight(),
            margin = dp(12),
        )

    private fun isDark(): Boolean {
        DebugLaunch.nightMode?.let { return it }
        return when (AppearancePreferences(context).theme) {
            ThemePreference.Light -> false
            ThemePreference.Dark -> true
            ThemePreference.System -> {
                val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
                night == Configuration.UI_MODE_NIGHT_YES
            }
        }
    }

    private fun dynamicColor(): Boolean = AppearancePreferences(context).dynamicColor

    private fun screenWidth(): Int = metrics().widthPixels

    private fun screenHeight(): Int = metrics().heightPixels

    private fun metrics(): DisplayMetrics {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        context.getSystemService(WindowManager::class.java).defaultDisplay.getMetrics(metrics)
        return metrics
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()
}
