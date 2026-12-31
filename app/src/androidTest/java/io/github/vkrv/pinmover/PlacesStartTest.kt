package io.github.vkrv.pinmover

import android.Manifest
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlacesStartTest {
    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_COARSE_LOCATION,
        Manifest.permission.ACCESS_FINE_LOCATION,
    )

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun prepareReadyDevice() {
        DeviceSetup.makeReady()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }

    @After
    fun stopLeftoverSession() {
        DeviceSetup.stopMockSession()
    }

    @Test
    fun tappingFavoriteSelectsPinWithoutStartingThenOverflowStartUpdatesGps() {
        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextReplacement("48.8584")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextReplacement("2.2945")
        composeRule.onNodeWithTag(PinMoverTestTags.CONFIRM_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.FAVORITE).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag(PinMoverTestTags.NAV_PLACES).performClick()
        composeRule.waitUntil(8_000) {
            composeRule.onAllNodesWithTag(PinMoverTestTags.PLACE_ROW).fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithTag(PinMoverTestTags.PLACE_ROW)[0].performClick()
        composeRule.waitUntil(8_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.PIN_COORDINATE).assertIsDisplayed()
                composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Idle. Real location is unchanged.").assertIsDisplayed()

        composeRule.onNodeWithTag(PinMoverTestTags.NAV_PLACES).performClick()
        composeRule.onAllNodesWithTag(PinMoverTestTags.PLACE_OVERFLOW)[0].performClick()
        composeRule.onNodeWithTag(PinMoverTestTags.PLACE_START).performClick()
        composeRule.waitUntil(15_000) {
            runCatching {
                composeRule.onNodeWithText("Mock location on", substring = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        val mock = waitForMockGps(48.8584, 2.2945, 20_000)
        assertNotNull("Starting from a favorite should update GPS with the saved coordinate", mock)
        composeRule.onNodeWithTag(PinMoverTestTags.STOP).performClick()
    }

    private fun waitForMockGps(latitude: Double, longitude: Double, timeoutMs: Long): Location? {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.getSystemService(LocationManager::class.java)
        val fixes = mutableListOf<Location>()
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                fixes.add(Location(location))
            }

            override fun onProviderEnabled(provider: String) = Unit

            override fun onProviderDisabled(provider: String) = Unit

            @Deprecated("Deprecated in API")
            override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) = Unit
        }
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 200L, 0f, listener, Looper.getMainLooper())
        val deadline = SystemClock.elapsedRealtime() + timeoutMs
        var match: Location? = null
        while (SystemClock.elapsedRealtime() < deadline) {
            match = fixes.lastOrNull {
                kotlin.math.abs(it.latitude - latitude) < 0.0002 &&
                    kotlin.math.abs(it.longitude - longitude) < 0.0002
            }
            if (match != null) break
            SystemClock.sleep(200)
        }
        manager.removeUpdates(listener)
        return match
    }
}
