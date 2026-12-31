package io.github.vkrv.pinmover.engine

import android.content.Context
import android.location.LocationManager
import android.os.SystemClock
import android.util.Log
import io.github.vkrv.pinmover.domain.GeoCoordinate

/**
 * Starts, updates, and stops official mock providers for one fixed coordinate.
 *
 * Call [start], [pushOnce], and [stop] off the main thread because fused mock
 * mode waits on Play services tasks.
 */
class MockLocationEngine(
    context: Context,
    private val factory: MockLocationFactory = MockLocationFactory(
        wallClock = { System.currentTimeMillis() },
        elapsedRealtimeClock = { SystemClock.elapsedRealtimeNanos() },
    ),
) {
    private val appContext = context.applicationContext
    private val testProviders = TestProviderController(
        appContext.getSystemService(LocationManager::class.java),
    )
    private val fusedMock = FusedMockController(appContext)

    @Volatile
    var fusedMockActive: Boolean = false
        private set

    fun start(coordinate: GeoCoordinate) {
        start(coordinate, MockFixSpec.SPEED_MPS, MockFixSpec.BEARING_DEGREES)
    }

    fun start(coordinate: GeoCoordinate, speedMps: Float, bearingDegrees: Float) {
        testProviders.start()
        val sample = factory.sample(coordinate, speedMps, bearingDegrees)
        testProviders.push { provider -> AndroidLocationMapper.toLocation(sample, provider) }
        fusedMockActive = enableFusedMock(sample)
    }

    fun pushOnce(coordinate: GeoCoordinate) {
        pushOnce(coordinate, MockFixSpec.SPEED_MPS, MockFixSpec.BEARING_DEGREES)
    }

    fun pushOnce(coordinate: GeoCoordinate, speedMps: Float, bearingDegrees: Float) {
        val sample = factory.sample(coordinate, speedMps, bearingDegrees)
        testProviders.push { provider -> AndroidLocationMapper.toLocation(sample, provider) }
        pushFused(sample)
    }

    fun stop() {
        // Disable fused mock mode whenever Play services is present, even if
        // this process did not think fused mode was active.
        if (fusedMock.isPlayServicesAvailable()) {
            fusedMock.stop()
        }
        fusedMockActive = false
        testProviders.stop()
    }

    private fun pushFused(sample: MockLocationSample) {
        if (!fusedMock.isPlayServicesAvailable()) {
            fusedMockActive = false
            return
        }
        val location = AndroidLocationMapper.toLocation(sample, FUSED_PROVIDER_NAME)
        try {
            if (fusedMockActive) {
                fusedMock.push(location)
            } else {
                fusedMock.start(location)
                fusedMockActive = true
            }
        } catch (error: SecurityException) {
            throw error
        } catch (error: Exception) {
            Log.w(TAG, "Fused mock update failed; will retry on the next tick", error)
            fusedMockActive = false
        }
    }

    private fun enableFusedMock(sample: MockLocationSample): Boolean {
        pushFused(sample)
        return fusedMockActive
    }

    companion object {
        private const val TAG = "PinMoverEngine"
        const val FUSED_PROVIDER_NAME = "fused"
    }
}
