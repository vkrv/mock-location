package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.RouteGeometry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackControllerTest {
    private val start = GeoCoordinate(48.8584, 2.2945)
    private val mid = GeoCoordinate(48.8584, 2.3045)
    private val end = GeoCoordinate(48.8684, 2.3045)
    private val points = listOf(start, mid, end)

    @Test
    fun playInterpolatesAndSetsSpeedAndBearing() {
        val controller = controller()
        controller.play()
        val first = controller.tick(0L)
        val second = controller.tick(1_000L)

        assertEquals(start.latitude, first.coordinate.latitude, 0.00001)
        assertTrue(second.distanceAlongMeters > first.distanceAlongMeters)
        assertEquals(10f, second.speedMps, 0.01f)
        assertEquals(90f, second.bearingDegrees, 5f)
        assertFalse(second.paused)
    }

    @Test
    fun pauseHoldsTheCoordinateAndZeroSpeed() {
        val controller = controller()
        controller.play()
        controller.tick(0L)
        val moving = controller.tick(2_000L)
        controller.pause()
        val held = controller.tick(3_000L)
        val heldAgain = controller.tick(4_000L)

        assertEquals(moving.coordinate.latitude, held.coordinate.latitude, 0.0)
        assertEquals(moving.coordinate.longitude, held.coordinate.longitude, 0.0)
        assertEquals(held.coordinate.latitude, heldAgain.coordinate.latitude, 0.0)
        assertEquals(held.coordinate.longitude, heldAgain.coordinate.longitude, 0.0)
        assertEquals(0f, held.speedMps)
        assertEquals(0f, heldAgain.speedMps)
        assertTrue(held.paused)
    }

    @Test
    fun seekByThirtySecondsMovesAlongThePolylineAndClamps() {
        val controller = controller()
        controller.play()
        controller.tick(0L)
        controller.seekBy(30.0)
        val afterSeek = controller.snapshot()
        val expected = 30.0 * 10.0
        assertEquals(expected, afterSeek.distanceAlongMeters, 0.5)

        controller.seekBy(-120.0)
        assertEquals(0.0, controller.snapshot().distanceAlongMeters, 0.01)

        controller.seekBy(10_000.0)
        assertEquals(
            RouteGeometry.totalDistanceMeters(points),
            controller.snapshot().distanceAlongMeters,
            0.5,
        )
    }

    @Test
    fun loopWrapsPastTheEnd() {
        val controller = PlaybackController(points, speedMps = 10.0, loop = true)
        controller.play()
        val total = RouteGeometry.totalDistanceMeters(points)
        controller.seekToProgress(0.99f)
        controller.seekBy(30.0)
        val wrapped = controller.snapshot()
        assertTrue(wrapped.distanceAlongMeters < total)
        assertTrue(wrapped.loopCount >= 1)
    }

    @Test
    fun reverseStartsAtTheLastWaypoint() {
        val controller = PlaybackController(points, speedMps = 10.0, loop = false, reverse = true)
        controller.play()
        val first = controller.tick(0L)
        assertEquals(end.latitude, first.coordinate.latitude, 0.00001)
        assertEquals(end.longitude, first.coordinate.longitude, 0.00001)
        val next = controller.tick(1_000L)
        assertTrue(next.coordinate.latitude < end.latitude || next.coordinate.longitude < end.longitude)
    }

    @Test
    fun rateChangesScaleTravelDistance() {
        val controller = controller()
        controller.play()
        controller.setRate(2.0)
        controller.tick(0L)
        val after = controller.tick(1_000L)
        assertEquals(20.0, after.distanceAlongMeters, 0.5)
        assertEquals(20f, after.speedMps, 0.01f)
    }

    @Test
    fun holdScanMovesAtFourTimesThenRestoresPause() {
        val controller = controller()
        controller.play()
        controller.tick(0L)
        controller.pause()
        controller.holdScan(ScanDirection.Forward)
        controller.tick(1_000L)
        val scanned = controller.tick(2_000L)
        assertEquals(40.0, scanned.distanceAlongMeters, 1.0)
        controller.holdScan(null)
        val restored = controller.snapshot()
        assertTrue(restored.paused)
        val held = controller.tick(3_000L)
        assertEquals(scanned.coordinate.latitude, held.coordinate.latitude, 0.0)
        assertEquals(0f, held.speedMps)
    }

    @Test
    fun restoreKeepsDistancePauseAndRate() {
        val controller = controller()
        controller.restore(
            distanceAlongMeters = 40.0,
            paused = true,
            rate = 2.0,
            loopCount = 1,
            playing = true,
        )
        val snapshot = controller.snapshot()
        assertEquals(40.0, snapshot.distanceAlongMeters, 0.5)
        assertTrue(snapshot.paused)
        assertEquals(2.0, snapshot.rate, 0.0)
        assertEquals(1, snapshot.loopCount)
        val held = controller.tick(1_000L)
        assertEquals(snapshot.coordinate.latitude, held.coordinate.latitude, 0.0)
        assertEquals(0f, held.speedMps)
    }

    @Test
    fun distanceTimeMappingUsesBaseSpeedAndRate() {
        val controller = controller()
        controller.play()
        controller.setRate(0.5)
        controller.tick(0L)
        controller.seekBy(30.0)
        assertEquals(150.0, controller.snapshot().distanceAlongMeters, 0.5)
    }

    private fun controller() = PlaybackController(points, speedMps = 10.0, loop = false)
}
