package io.github.vkrv.pinmover.setup

import android.content.Context
import androidx.core.content.edit

class SetupPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var welcomeSeen: Boolean
        get() = prefs.getBoolean(KEY_WELCOME_SEEN, false)
        set(value) {
            prefs.edit { putBoolean(KEY_WELCOME_SEEN, value) }
        }

    var flowFinished: Boolean
        get() = prefs.getBoolean(KEY_FLOW_FINISHED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_FLOW_FINISHED, value) }
        }

    var locationPermissionRequested: Boolean
        get() = prefs.getBoolean(KEY_LOCATION_REQUESTED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_LOCATION_REQUESTED, value) }
        }

    var notificationPermissionRequested: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATION_REQUESTED, false)
        set(value) {
            prefs.edit { putBoolean(KEY_NOTIFICATION_REQUESTED, value) }
        }

    fun markWelcomeSeen() {
        welcomeSeen = true
    }

    fun markFlowFinished() {
        welcomeSeen = true
        flowFinished = true
    }

    fun clear() {
        prefs.edit { clear() }
    }

    companion object {
        const val PREFS = "pinmover_setup"
        private const val KEY_WELCOME_SEEN = "welcome_seen"
        private const val KEY_FLOW_FINISHED = "flow_finished"
        private const val KEY_LOCATION_REQUESTED = "location_permission_requested"
        private const val KEY_NOTIFICATION_REQUESTED = "notification_permission_requested"
    }
}
