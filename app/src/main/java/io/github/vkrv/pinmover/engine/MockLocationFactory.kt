package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate

fun interface WallClock {
    fun nowMillis(): Long
}

fun interface ElapsedRealtimeClock {
    fun elapsedRealtimeNanos(): Long
}

/**
 * Builds successive mock samples for a fixed coordinate.
 *
 * Wall-clock time and elapsed realtime both advance so fused location and
 * client apps do not drop the fix as stale.
 */
class MockLocationFactory(
    private val wallClock: WallClock,
    private val elapsedRealtimeClock: ElapsedRealtimeClock,
    private val spec: MockFixSpec = MockFixSpec,
) {
    private var lastTimeMillis: Long? = null
    private var lastElapsedRealtimeNanos: Long? = null

    fun sample(coordinate: GeoCoordinate): MockLocationSample =
        sample(coordinate, spec.SPEED_MPS, spec.BEARING_DEGREES)

    fun sample(
        coordinate: GeoCoordinate,
        speedMps: Float,
        bearingDegrees: Float,
    ): MockLocationSample {
        val timeMillis = strictlyIncreasing(wallClock.nowMillis(), lastTimeMillis)
        val elapsedRealtimeNanos = strictlyIncreasing(
            elapsedRealtimeClock.elapsedRealtimeNanos(),
            lastElapsedRealtimeNanos,
        )
        lastTimeMillis = timeMillis
        lastElapsedRealtimeNanos = elapsedRealtimeNanos
        return MockLocationSample(
            latitude = coordinate.latitude,
            longitude = coordinate.longitude,
            accuracyMeters = spec.ACCURACY_METERS,
            altitudeMeters = spec.ALTITUDE_METERS,
            bearingDegrees = bearingDegrees,
            speedMps = speedMps,
            timeMillis = timeMillis,
            elapsedRealtimeNanos = elapsedRealtimeNanos,
            verticalAccuracyMeters = spec.VERTICAL_ACCURACY_METERS,
            speedAccuracyMps = spec.SPEED_ACCURACY_MPS,
            bearingAccuracyDegrees = spec.BEARING_ACCURACY_DEGREES,
        )
    }

    private fun strictlyIncreasing(now: Long, previous: Long?): Long {
        if (previous == null || now > previous) return now
        return previous + 1L
    }
}
