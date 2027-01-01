package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRecordCodecTest {
    @Test
    fun roundTripKeepsRouteProgressAndJoystickState() {
        val original = SessionRecord(
            state = SessionState.Running,
            mode = SessionMode.Route,
            coordinate = GeoCoordinate(48.8584, 2.2945),
            fusedMockExpected = true,
            startedAtElapsedRealtime = 12_345L,
            bootCount = 7,
            routeId = 3L,
            routeName = "Seine loop",
            routeLatitudes = listOf(48.8584, 48.8602),
            routeLongitudes = listOf(2.2945, 2.2978),
            routeSpeedMps = 4.5,
            routeLoop = true,
            routeReverse = true,
            routeDistanceAlongMeters = 120.0,
            routePaused = true,
            routeRate = 2.0,
            routeLoopCount = 1,
            routePlaying = true,
            joystickEnabled = true,
            joystickSpeedMps = 1.4,
        )

        val decoded = MockSessionStore.decode(MockSessionStore.encode(original))
        assertEquals(original, decoded)
        assertTrue(decoded!!.isLive)
        assertEquals(2, decoded.routeWaypoints().size)
    }

    @Test
    fun interruptedRecordIsNotLive() {
        val decoded = MockSessionStore.decode(
            MockSessionStore.encode(
                SessionRecord(
                    interrupted = true,
                    interruptReason = InterruptReason.Reboot,
                ),
            ),
        )
        assertFalse(decoded!!.isLive)
        assertEquals(InterruptReason.Reboot, decoded.interruptReason)
    }
}
