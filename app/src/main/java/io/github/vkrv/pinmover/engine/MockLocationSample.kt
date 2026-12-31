package io.github.vkrv.pinmover.engine

/**
 * One mock fix, independent of Android [android.location.Location].
 *
 * The mock flag is intentionally absent here: Android marks test-provider and
 * fused mock locations as mock, and PinMover never tries to hide that.
 */
data class MockLocationSample(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val altitudeMeters: Double,
    val bearingDegrees: Float,
    val speedMps: Float,
    val timeMillis: Long,
    val elapsedRealtimeNanos: Long,
    val verticalAccuracyMeters: Float,
    val speedAccuracyMps: Float,
    val bearingAccuracyDegrees: Float,
)
