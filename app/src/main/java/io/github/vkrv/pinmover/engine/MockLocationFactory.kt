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
    fun sample(coordinate: GeoCoordinate): MockLocationSample =
        MockLocationSample(
            latitude = coordinate.latitude,
            longitude = coordinate.longitude,
            accuracyMeters = spec.ACCURACY_METERS,
            altitudeMeters = spec.ALTITUDE_METERS,
            bearingDegrees = spec.BEARING_DEGREES,
            speedMps = spec.SPEED_MPS,
            timeMillis = wallClock.nowMillis(),
            elapsedRealtimeNanos = elapsedRealtimeClock.elapsedRealtimeNanos(),
            verticalAccuracyMeters = spec.VERTICAL_ACCURACY_METERS,
            speedAccuracyMps = spec.SPEED_ACCURACY_MPS,
            bearingAccuracyDegrees = spec.BEARING_ACCURACY_DEGREES,
        )
}
