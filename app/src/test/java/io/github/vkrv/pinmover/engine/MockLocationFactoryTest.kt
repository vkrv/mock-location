package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MockLocationFactoryTest {
    @Test
    fun copiesCoordinateAndFixedMotionFields() {
        val factory = MockLocationFactory(
            wallClock = { 1_700_000_000_000L },
            elapsedRealtimeClock = { 42_000_000_000L },
        )
        val sample = factory.sample(GeoCoordinate(48.8584, 2.2945))

        assertEquals(48.8584, sample.latitude, 0.0)
        assertEquals(2.2945, sample.longitude, 0.0)
        assertEquals(MockFixSpec.ACCURACY_METERS, sample.accuracyMeters)
        assertEquals(MockFixSpec.ALTITUDE_METERS, sample.altitudeMeters, 0.0)
        assertEquals(MockFixSpec.BEARING_DEGREES, sample.bearingDegrees)
        assertEquals(MockFixSpec.SPEED_MPS, sample.speedMps)
        assertEquals(1_700_000_000_000L, sample.timeMillis)
        assertEquals(42_000_000_000L, sample.elapsedRealtimeNanos)
        assertEquals(MockFixSpec.VERTICAL_ACCURACY_METERS, sample.verticalAccuracyMeters)
        assertEquals(MockFixSpec.SPEED_ACCURACY_MPS, sample.speedAccuracyMps)
        assertEquals(MockFixSpec.BEARING_ACCURACY_DEGREES, sample.bearingAccuracyDegrees)
    }

    @Test
    fun successiveSamplesAdvanceBothClocks() {
        var wall = 1_000L
        var elapsed = 5_000_000L
        val factory = MockLocationFactory(
            wallClock = { wall },
            elapsedRealtimeClock = { elapsed },
        )
        val first = factory.sample(GeoCoordinate(0.0, 0.0))
        wall += MockFixSpec.UPDATE_INTERVAL_MS
        elapsed += MockFixSpec.UPDATE_INTERVAL_MS * 1_000_000L
        val second = factory.sample(GeoCoordinate(0.0, 0.0))

        assertTrue(second.timeMillis > first.timeMillis)
        assertTrue(second.elapsedRealtimeNanos > first.elapsedRealtimeNanos)
        assertEquals(first.latitude, second.latitude, 0.0)
        assertEquals(first.longitude, second.longitude, 0.0)
    }

    @Test
    fun stalledOrBackwardClocksStillAdvanceTimestamps() {
        var wall = 5_000L
        var elapsed = 9_000L
        val factory = MockLocationFactory(
            wallClock = { wall },
            elapsedRealtimeClock = { elapsed },
        )
        val first = factory.sample(GeoCoordinate(1.0, 2.0))
        val stalled = factory.sample(GeoCoordinate(1.0, 2.0))
        wall = 4_000L
        elapsed = 8_000L
        val backward = factory.sample(GeoCoordinate(1.0, 2.0))

        assertTrue(stalled.timeMillis > first.timeMillis)
        assertTrue(stalled.elapsedRealtimeNanos > first.elapsedRealtimeNanos)
        assertTrue(backward.timeMillis > stalled.timeMillis)
        assertTrue(backward.elapsedRealtimeNanos > stalled.elapsedRealtimeNanos)
    }
}
