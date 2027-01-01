package io.github.vkrv.pinmover.setup

import android.Manifest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartPermissionsTest {
    @Test
    fun startAsksOnlyForMissingLocation() {
        assertEquals(
            listOf(Manifest.permission.ACCESS_COARSE_LOCATION),
            StartPermissions.neededToStart(locationGranted = false),
        )
        assertTrue(StartPermissions.neededToStart(locationGranted = true).isEmpty())
    }

    @Test
    fun notificationDenialDoesNotBlockStart() {
        val needed = StartPermissions.neededToStart(locationGranted = true)
        assertFalse(needed.contains(Manifest.permission.POST_NOTIFICATIONS))
        assertFalse(
            StartPermissions.neededToStart(locationGranted = false)
                .contains(Manifest.permission.POST_NOTIFICATIONS),
        )
    }
}
