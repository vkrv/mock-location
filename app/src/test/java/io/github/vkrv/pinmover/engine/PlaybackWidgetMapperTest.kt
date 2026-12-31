package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackWidgetMapperTest {
    private val session = PlaybackSessionState(
        routeId = 1L,
        routeName = "Seine loop",
        fix = PlaybackFix(
            coordinate = GeoCoordinate(48.8584, 2.2945),
            bearingDegrees = 90f,
            speedMps = 26f,
            distanceAlongMeters = 420.0,
            distanceRemainingMeters = 671.0,
            totalDistanceMeters = 1091.0,
            waypointIndex = 2,
            waypointCount = 4,
            progress = 0.42f,
            loopCount = 0,
            paused = false,
            playing = true,
            rate = 2.0,
            scanning = false,
            finished = false,
        ),
    )

    @Test
    fun hiddenWithoutPermissionOrWhenClosed() {
        assertFalse(
            PlaybackWidgetMapper.map(session, overlayGranted = false, settingEnabled = true, widgetClosed = false, collapsed = false, joystickActive = false).visible,
        )
        assertFalse(
            PlaybackWidgetMapper.map(session, overlayGranted = true, settingEnabled = true, widgetClosed = true, collapsed = false, joystickActive = false).visible,
        )
        assertFalse(
            PlaybackWidgetMapper.map(null, overlayGranted = true, settingEnabled = true, widgetClosed = false, collapsed = false, joystickActive = false).visible,
        )
    }

    @Test
    fun playingMapsRateProgressAndPuckGlyph() {
        val state = PlaybackWidgetMapper.map(
            session = session,
            overlayGranted = true,
            settingEnabled = true,
            widgetClosed = false,
            collapsed = true,
            joystickActive = false,
        )
        assertTrue(state.visible)
        assertTrue(state.collapsed)
        assertTrue(state.playing)
        assertFalse(state.paused)
        assertEquals(2.0, state.rate, 0.0)
        assertEquals(0.42f, state.progress, 0.0f)
        assertTrue(state.showRateLabel)
        assertTrue(state.puckShowsPauseGlyph)
        assertEquals("Seine loop", state.routeName)
    }

    @Test
    fun joystickTakeoverShowsResumeRoute() {
        val paused = session.copy(fix = session.fix.copy(paused = true, speedMps = 0f))
        val state = PlaybackWidgetMapper.map(
            session = paused,
            overlayGranted = true,
            settingEnabled = true,
            widgetClosed = false,
            collapsed = false,
            joystickActive = true,
        )
        assertTrue(state.visible)
        assertTrue(state.paused)
        assertTrue(state.joystickTakeover)
        assertTrue(state.showResumeRoute)
        assertFalse(state.puckShowsPauseGlyph)
    }
}
