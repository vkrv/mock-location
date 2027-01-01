package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationCopyTest {
    @Test
    fun playingAndPausedStatusLines() {
        val playing = sample(paused = false, rate = 2.0, remaining = 671.0, progress = 0.42f)
        assertEquals("Seine loop", NotificationCopy.routeTitle("Seine loop"))
        assertEquals("Playing 2x · 42% · 671 m left", NotificationCopy.routeStatus(playing))
        val paused = sample(paused = true, rate = 2.0, remaining = 671.0, progress = 0.42f)
        assertEquals("Paused · 42% · 671 m left", NotificationCopy.routeStatus(paused))
    }

    private fun sample(paused: Boolean, rate: Double, remaining: Double, progress: Float) = PlaybackFix(
        coordinate = GeoCoordinate(48.8584, 2.2945),
        bearingDegrees = 0f,
        speedMps = if (paused) 0f else 26f,
        distanceAlongMeters = 420.0,
        distanceRemainingMeters = remaining,
        totalDistanceMeters = 1091.0,
        waypointIndex = 2,
        waypointCount = 4,
        progress = progress,
        loopCount = 0,
        paused = paused,
        playing = true,
        rate = rate,
        scanning = false,
        finished = false,
    )
}
