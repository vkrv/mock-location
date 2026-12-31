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
        testProviders.start()
        val sample = factory.sample(coordinate)
        testProviders.push { provider -> AndroidLocationMapper.toLocation(sample, provider) }
        fusedMockActive = enableFusedMock(sample)
    }

    fun pushOnce(coordinate: GeoCoordinate) {
        val sample = factory.sample(coordinate)
        testProviders.push { provider -> AndroidLocationMapper.toLocation(sample, provider) }
        if (fusedMockActive) {
            try {
                fusedMock.push(AndroidLocationMapper.toLocation(sample, FUSED_PROVIDER_NAME))
            } catch (error: Exception) {
                Log.w(TAG, "Fused mock update failed", error)
            }
        }
    }

    fun stop() {
        if (fusedMockActive) {
            fusedMock.stop()
            fusedMockActive = false
        } else if (fusedMock.isPlayServicesAvailable()) {
            // Best-effort cleanup if a previous session left mock mode on.
            fusedMock.stop()
        }
        testProviders.stop()
    }

    private fun enableFusedMock(sample: MockLocationSample): Boolean {
        if (!fusedMock.isPlayServicesAvailable()) {
            return false
        }
        return try {
            fusedMock.start(AndroidLocationMapper.toLocation(sample, FUSED_PROVIDER_NAME))
            true
        } catch (error: Exception) {
            Log.w(TAG, "Fused mock mode unavailable", error)
            fusedMock.stop()
            false
        }
    }

    companion object {
        private const val TAG = "PinMoverEngine"
        const val FUSED_PROVIDER_NAME = "fused"
    }
}
