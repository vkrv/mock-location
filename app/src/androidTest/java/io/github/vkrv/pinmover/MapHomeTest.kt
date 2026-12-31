package io.github.vkrv.pinmover

import android.Manifest
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MapHomeTest {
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
    fun coordinateEntryThenStartUpdatesGps() {
        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextReplacement("48.8584")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextReplacement("2.2945")
        composeRule.onNodeWithTag(PinMoverTestTags.CONFIRM_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.PIN_COORDINATE).assertIsDisplayed()
        composeRule.waitUntil(25_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.MAP_PIN).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PinMoverTestTags.START).performClick()
        composeRule.waitUntil(15_000) {
            runCatching {
                composeRule.onNodeWithText("Mock location on", substring = true).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PinMoverTestTags.STOP).assertIsDisplayed()

        val mock = waitForMockGps(48.8584, 2.2945, 20_000)
        assertNotNull("GPS did not receive the mock after Start from the map sheet", mock)
        assertTrue(isMock(mock!!))

        composeRule.onNodeWithTag(PinMoverTestTags.STOP).performClick()
        composeRule.waitUntil(15_000) {
            runCatching {
                composeRule.onNodeWithText("Idle. Real location is unchanged.").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }

    private fun waitForMockGps(latitude: Double, longitude: Double, timeoutMs: Long): Location? {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val manager = context.getSystemService(LocationManager::class.java)
        val fixes = mutableListOf<Location>()
        val listener = LocationListener { location -> fixes.add(Location(location)) }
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

    private fun isMock(location: Location): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) location.isMock else {
            @Suppress("DEPRECATION")
            location.isFromMockProvider
        }
}
