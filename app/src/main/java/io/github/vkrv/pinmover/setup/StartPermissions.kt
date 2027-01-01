package io.github.vkrv.pinmover.setup

import android.Manifest

/**
 * Permissions Start may request. Notification denial is a warning, so
 * POST_NOTIFICATIONS is asked during setup and is never a Start gate.
 */
object StartPermissions {
    fun neededToStart(locationGranted: Boolean): List<String> = buildList {
        if (!locationGranted) {
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }
}
