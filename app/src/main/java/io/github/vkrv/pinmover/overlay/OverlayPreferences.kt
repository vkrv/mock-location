package io.github.vkrv.pinmover.overlay

import android.content.Context
import androidx.core.content.edit
import io.github.vkrv.pinmover.domain.RouteSpeed

class OverlayPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var showPlaybackWidget: Boolean
        get() = prefs.getBoolean(KEY_SHOW_WIDGET, true)
        set(value) = prefs.edit { putBoolean(KEY_SHOW_WIDGET, value) }

    var joystickEnabled: Boolean
        get() = prefs.getBoolean(KEY_JOYSTICK_ENABLED, false)
        set(value) = prefs.edit { putBoolean(KEY_JOYSTICK_ENABLED, value) }

    var joystickSizeDp: Int
        get() = prefs.getInt(KEY_JOYSTICK_SIZE, 120).coerceIn(96, 168)
        set(value) = prefs.edit { putInt(KEY_JOYSTICK_SIZE, value.coerceIn(96, 168)) }

    var joystickOpacity: Float
        get() = prefs.getFloat(KEY_JOYSTICK_OPACITY, 0.94f).coerceIn(0.45f, 1f)
        set(value) = prefs.edit { putFloat(KEY_JOYSTICK_OPACITY, value.coerceIn(0.45f, 1f)) }

    var defaultSpeedMps: Double
        get() = prefs.getFloat(KEY_DEFAULT_SPEED, RouteSpeed.WALK_MPS.toFloat()).toDouble()
            .let(RouteSpeed::clamp)
        set(value) = prefs.edit { putFloat(KEY_DEFAULT_SPEED, RouteSpeed.clamp(value).toFloat()) }

    var widgetClosed: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_CLOSED, false)
        set(value) = prefs.edit { putBoolean(KEY_WIDGET_CLOSED, value) }

    var widgetCollapsed: Boolean
        get() = prefs.getBoolean(KEY_WIDGET_COLLAPSED, false)
        set(value) = prefs.edit { putBoolean(KEY_WIDGET_COLLAPSED, value) }

    var joystickCollapsed: Boolean
        get() = prefs.getBoolean(KEY_JOYSTICK_COLLAPSED, false)
        set(value) = prefs.edit { putBoolean(KEY_JOYSTICK_COLLAPSED, value) }

    fun widgetPosition(): OverlayPosition? = readPosition(KEY_WIDGET_X, KEY_WIDGET_Y, KEY_WIDGET_EDGE)

    fun saveWidgetPosition(position: OverlayPosition) =
        writePosition(KEY_WIDGET_X, KEY_WIDGET_Y, KEY_WIDGET_EDGE, position)

    fun joystickPosition(): OverlayPosition? = readPosition(KEY_JOY_X, KEY_JOY_Y, KEY_JOY_EDGE)

    fun saveJoystickPosition(position: OverlayPosition) =
        writePosition(KEY_JOY_X, KEY_JOY_Y, KEY_JOY_EDGE, position)

    fun clearSessionUi() {
        prefs.edit {
            putBoolean(KEY_WIDGET_CLOSED, false)
            putBoolean(KEY_WIDGET_COLLAPSED, false)
            putBoolean(KEY_JOYSTICK_ENABLED, false)
            putBoolean(KEY_JOYSTICK_COLLAPSED, false)
        }
    }

    private fun readPosition(xKey: String, yKey: String, edgeKey: String): OverlayPosition? {
        if (!prefs.contains(xKey) || !prefs.contains(yKey)) return null
        return OverlayPosition(
            x = prefs.getInt(xKey, 0),
            y = prefs.getInt(yKey, 0),
            edge = prefs.getString(edgeKey, OverlayEdge.End.name) ?: OverlayEdge.End.name,
        )
    }

    private fun writePosition(xKey: String, yKey: String, edgeKey: String, position: OverlayPosition) {
        prefs.edit {
            putInt(xKey, position.x)
            putInt(yKey, position.y)
            putString(edgeKey, position.edge)
        }
    }

    companion object {
        private const val PREFS = "pinmover_overlay"
        private const val KEY_SHOW_WIDGET = "show_playback_widget"
        private const val KEY_JOYSTICK_ENABLED = "joystick_enabled"
        private const val KEY_JOYSTICK_SIZE = "joystick_size_dp"
        private const val KEY_JOYSTICK_OPACITY = "joystick_opacity"
        private const val KEY_DEFAULT_SPEED = "default_speed_mps"
        private const val KEY_WIDGET_CLOSED = "widget_closed"
        private const val KEY_WIDGET_COLLAPSED = "widget_collapsed"
        private const val KEY_JOYSTICK_COLLAPSED = "joystick_collapsed"
        private const val KEY_WIDGET_X = "widget_x"
        private const val KEY_WIDGET_Y = "widget_y"
        private const val KEY_WIDGET_EDGE = "widget_edge"
        private const val KEY_JOY_X = "joystick_x"
        private const val KEY_JOY_Y = "joystick_y"
        private const val KEY_JOY_EDGE = "joystick_edge"
    }
}

data class OverlayPosition(
    val x: Int,
    val y: Int,
    val edge: String,
)

enum class OverlayEdge {
    Start,
    End,
}
