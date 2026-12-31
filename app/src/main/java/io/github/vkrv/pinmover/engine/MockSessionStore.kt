package io.github.vkrv.pinmover.engine

import android.content.Context
import io.github.vkrv.pinmover.domain.GeoCoordinate

/**
 * Remembers whether a mock session was active so a later process start can
 * clean leftover test providers after the system killed PinMover.
 *
 * This is not a restore-and-resume path. Full recovery UX is step 8.
 */
class MockSessionStore(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun markActive(coordinate: GeoCoordinate) {
        prefs.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putLong(KEY_LAT, coordinate.latitude.toBits())
            .putLong(KEY_LON, coordinate.longitude.toBits())
            .apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun wasActive(): Boolean = prefs.getBoolean(KEY_ACTIVE, false)

    companion object {
        private const val PREFS = "pinmover_mock_session"
        private const val KEY_ACTIVE = "active"
        private const val KEY_LAT = "lat_bits"
        private const val KEY_LON = "lon_bits"
    }
}
