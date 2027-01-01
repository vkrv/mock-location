package io.github.vkrv.pinmover.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionHealthTest {
    @Test
    fun healthyWhenMockAppLocationAndDeviceLocationAreReady() {
        assertEquals(
            SessionHealthIssue.Healthy,
            SessionHealth.evaluate(
                mockAppSelected = true,
                coarseLocationGranted = true,
                deviceLocationEnabled = true,
            ),
        )
    }

    @Test
    fun mockAppRevokeWinsOverOtherFailures() {
        assertEquals(
            SessionHealthIssue.MockAppRevoked,
            SessionHealth.evaluate(
                mockAppSelected = false,
                coarseLocationGranted = false,
                deviceLocationEnabled = false,
            ),
        )
    }

    @Test
    fun missingLocationPermissionStopsTheSession() {
        assertEquals(
            SessionHealthIssue.LocationPermissionLost,
            SessionHealth.evaluate(
                mockAppSelected = true,
                coarseLocationGranted = false,
                deviceLocationEnabled = true,
            ),
        )
    }

    @Test
    fun deviceLocationOffStopsTheSession() {
        assertEquals(
            SessionHealthIssue.DeviceLocationOff,
            SessionHealth.evaluate(
                mockAppSelected = true,
                coarseLocationGranted = true,
                deviceLocationEnabled = false,
            ),
        )
    }
}
