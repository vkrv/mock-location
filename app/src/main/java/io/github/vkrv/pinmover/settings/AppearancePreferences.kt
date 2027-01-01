package io.github.vkrv.pinmover.settings

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemePreference {
    System,
    Light,
    Dark,
}

enum class DistanceUnits {
    Metric,
    Imperial,
}

class AppearancePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var theme: ThemePreference
        get() = runCatching {
            ThemePreference.valueOf(prefs.getString(KEY_THEME, ThemePreference.System.name)!!)
        }.getOrDefault(ThemePreference.System)
        set(value) {
            prefs.edit { putString(KEY_THEME, value.name) }
            AppearanceStore.publish(snapshot())
        }

    var dynamicColor: Boolean
        get() = prefs.getBoolean(KEY_DYNAMIC, true)
        set(value) {
            prefs.edit { putBoolean(KEY_DYNAMIC, value) }
            AppearanceStore.publish(snapshot())
        }

    var units: DistanceUnits
        get() = runCatching {
            DistanceUnits.valueOf(prefs.getString(KEY_UNITS, DistanceUnits.Metric.name)!!)
        }.getOrDefault(DistanceUnits.Metric)
        set(value) {
            prefs.edit { putString(KEY_UNITS, value.name) }
            AppearanceStore.publish(snapshot())
        }

    var keepLastPin: Boolean
        get() = prefs.getBoolean(KEY_KEEP_LAST_PIN, true)
        set(value) {
            prefs.edit { putBoolean(KEY_KEEP_LAST_PIN, value) }
            AppearanceStore.publish(snapshot())
        }

    var notificationNoteSeen: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATION_NOTE, false)
        set(value) = prefs.edit { putBoolean(KEY_NOTIFICATION_NOTE, value) }

    fun snapshot(): AppearanceSnapshot = AppearanceSnapshot(
        theme = theme,
        dynamicColor = dynamicColor,
        units = units,
        keepLastPin = keepLastPin,
    )

    companion object {
        private const val PREFS = "pinmover_appearance"
        private const val KEY_THEME = "theme"
        private const val KEY_DYNAMIC = "dynamic_color"
        private const val KEY_UNITS = "units"
        private const val KEY_KEEP_LAST_PIN = "keep_last_pin"
        private const val KEY_NOTIFICATION_NOTE = "notification_note_seen"
    }
}

data class AppearanceSnapshot(
    val theme: ThemePreference = ThemePreference.System,
    val dynamicColor: Boolean = true,
    val units: DistanceUnits = DistanceUnits.Metric,
    val keepLastPin: Boolean = true,
)

object AppearanceStore {
    private val mutable = MutableStateFlow(AppearanceSnapshot())
    val state: StateFlow<AppearanceSnapshot> = mutable.asStateFlow()

    fun bind(context: Context) {
        mutable.value = AppearancePreferences(context).snapshot()
    }

    fun publish(snapshot: AppearanceSnapshot) {
        mutable.value = snapshot
    }
}
