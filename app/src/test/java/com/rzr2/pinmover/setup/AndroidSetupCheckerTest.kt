package com.rzr2.pinmover.setup

import android.content.Context
import android.location.LocationManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class AndroidSetupCheckerTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val checker = AndroidSetupChecker(context)
    private val locationManager = context.getSystemService(LocationManager::class.java)

    @Test
    @Config(sdk = [26])
    fun api26LocationModeOffBlocksEvenIfProvidersStayEnabled() {
        shadowOf(locationManager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        shadowOf(locationManager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, true)
        Settings.Secure.putInt(
            context.contentResolver,
            Settings.Secure.LOCATION_MODE,
            Settings.Secure.LOCATION_MODE_OFF,
        )

        assertFalse(checker.isDeviceLocationEnabled())
    }

    @Test
    @Config(sdk = [26])
    fun api26HighAccuracyWithGpsEnabledCountsAsLocationOn() {
        shadowOf(locationManager).setProviderEnabled(LocationManager.GPS_PROVIDER, true)
        shadowOf(locationManager).setProviderEnabled(LocationManager.NETWORK_PROVIDER, false)
        Settings.Secure.putInt(
            context.contentResolver,
            Settings.Secure.LOCATION_MODE,
            Settings.Secure.LOCATION_MODE_HIGH_ACCURACY,
        )

        assertTrue(checker.isDeviceLocationEnabled())
    }
}
