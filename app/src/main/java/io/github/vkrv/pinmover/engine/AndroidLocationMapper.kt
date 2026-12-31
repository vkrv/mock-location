package io.github.vkrv.pinmover.engine

import android.location.Location
import android.os.Build

/**
 * Maps a pure sample onto an Android [Location] for a named provider.
 *
 * On API 31+ the mock flag is set true so it stays visible to client apps.
 */
object AndroidLocationMapper {
    fun toLocation(sample: MockLocationSample, provider: String): Location =
        Location(provider).apply {
            latitude = sample.latitude
            longitude = sample.longitude
            accuracy = sample.accuracyMeters
            altitude = sample.altitudeMeters
            bearing = sample.bearingDegrees
            speed = sample.speedMps
            time = sample.timeMillis
            elapsedRealtimeNanos = sample.elapsedRealtimeNanos
            verticalAccuracyMeters = sample.verticalAccuracyMeters
            speedAccuracyMetersPerSecond = sample.speedAccuracyMps
            bearingAccuracyDegrees = sample.bearingAccuracyDegrees
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                isMock = true
            }
        }
}
