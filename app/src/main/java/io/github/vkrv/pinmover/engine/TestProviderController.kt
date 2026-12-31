package io.github.vkrv.pinmover.engine

import android.annotation.SuppressLint
import android.location.Criteria
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build

/**
 * Installs official [LocationManager] test providers and feeds them mock fixes.
 *
 * gps and network are always mocked. The platform fused provider is included
 * on API 31+, where [LocationManager.FUSED_PROVIDER] exists.
 */
class TestProviderController(
    private val locationManager: LocationManager,
) {
    fun start() {
        providers().forEach { provider ->
            removeQuietly(provider)
            addProvider(provider)
            locationManager.setTestProviderEnabled(provider, true)
        }
    }

    fun push(locationForProvider: (provider: String) -> Location) {
        providers().forEach { provider ->
            locationManager.setTestProviderLocation(provider, locationForProvider(provider))
        }
    }

    fun stop() {
        providers().forEach { provider ->
            try {
                locationManager.setTestProviderEnabled(provider, false)
            } catch (_: Exception) {
                // Provider may already be gone after a failed start.
            }
            removeQuietly(provider)
        }
    }

    fun activeProviders(): List<String> = providers()

    private fun providers(): List<String> = buildList {
        add(LocationManager.GPS_PROVIDER)
        add(LocationManager.NETWORK_PROVIDER)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(LocationManager.FUSED_PROVIDER)
        }
    }

    private fun addProvider(provider: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            locationManager.addTestProvider(
                provider,
                ProviderProperties.Builder()
                    .setHasNetworkRequirement(provider == LocationManager.NETWORK_PROVIDER)
                    .setHasSatelliteRequirement(provider == LocationManager.GPS_PROVIDER)
                    .setHasCellRequirement(provider == LocationManager.NETWORK_PROVIDER)
                    .setHasMonetaryCost(false)
                    .setHasAltitudeSupport(true)
                    .setHasSpeedSupport(true)
                    .setHasBearingSupport(true)
                    .setPowerUsage(ProviderProperties.POWER_USAGE_LOW)
                    .setAccuracy(ProviderProperties.ACCURACY_FINE)
                    .build(),
            )
        } else {
            @Suppress("DEPRECATION")
            @SuppressLint("WrongConstant")
            locationManager.addTestProvider(
                provider,
                provider == LocationManager.NETWORK_PROVIDER,
                provider == LocationManager.GPS_PROVIDER,
                provider == LocationManager.NETWORK_PROVIDER,
                false,
                true,
                true,
                true,
                Criteria.POWER_LOW,
                Criteria.ACCURACY_FINE,
            )
        }
    }

    private fun removeQuietly(provider: String) {
        try {
            locationManager.removeTestProvider(provider)
        } catch (_: Exception) {
            // No test provider is installed yet, or this process cannot remove it.
        }
    }
}
