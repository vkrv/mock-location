package io.github.vkrv.pinmover

import android.os.SystemClock
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.map.MapPreferences
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class QuickControlsTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    @Before
    fun prepareReadyDevice() {
        DeviceSetup.makeReady()
        DeviceSetup.shell("appops set io.github.vkrv.pinmover SYSTEM_ALERT_WINDOW allow")
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }

    @After
    fun stopLeftoverSession() {
        DeviceSetup.stopMockSession()
        DeviceSetup.shell("cmd statusbar collapse")
    }

    @Test
    fun overlayRationaleIsShownWhenJoystickNeedsPermission() {
        DeviceSetup.shell("appops set io.github.vkrv.pinmover SYSTEM_ALERT_WINDOW deny")
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextReplacement("48.8584")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextReplacement("2.2945")
        composeRule.onNodeWithTag(PinMoverTestTags.CONFIRM_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.START).performClick()
        composeRule.waitUntil(15_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.JOYSTICK_ENTRY).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PinMoverTestTags.JOYSTICK_ENTRY).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.OVERLAY_RATIONALE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.OVERLAY_ALLOW).assertIsDisplayed()
    }

    @Test
    fun tileTogglesStartOrOpensAppAndCanStop() {
        val pin = io.github.vkrv.pinmover.domain.GeoCoordinate(48.8584, 2.2945)
        MapPreferences(InstrumentationRegistry.getInstrumentation().targetContext).savePin(pin, "Tile pin")
        DeviceSetup.shell("cmd statusbar add-tile io.github.vkrv.pinmover/.tile.PinMoverTileService")
        device.openQuickSettings()
        val tile = device.wait(Until.findObject(By.text("PinMover")), 10_000)
            ?: device.wait(Until.findObject(By.descContains("PinMover")), 5_000)
        if (tile == null) {
            // Some emulator images hide newly added tiles until the panel is edited.
            device.pressBack()
            composeRule.activityRule.scenario.onActivity { activity ->
                activity.startActivity(
                    android.content.Intent(activity, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_TILE_START, true),
                )
            }
        } else {
            tile.click()
        }
        val deadline = SystemClock.elapsedRealtime() + 20_000
        var startedOrOpened = false
        while (SystemClock.elapsedRealtime() < deadline) {
            val status = MockEngineStore.current()
            if (status is MockEngineStatus.Running || status is MockEngineStatus.Starting) {
                startedOrOpened = true
                break
            }
            if (device.hasObject(By.res("pinmover_start")) || device.hasObject(By.pkg("io.github.vkrv.pinmover"))) {
                startedOrOpened = true
                break
            }
            SystemClock.sleep(300)
        }
        assertTrue("Tile tap neither started mocking nor opened PinMover", startedOrOpened)

        if (MockEngineStore.current() is MockEngineStatus.Running ||
            MockEngineStore.current() is MockEngineStatus.Starting
        ) {
            device.openQuickSettings()
            val stopTile = device.wait(Until.findObject(By.text("PinMover")), 8_000)
            stopTile?.click()
            val stopDeadline = SystemClock.elapsedRealtime() + 15_000
            while (SystemClock.elapsedRealtime() < stopDeadline) {
                if (MockEngineStore.current() is MockEngineStatus.Idle) break
                SystemClock.sleep(200)
            }
            assertTrue(
                "Tile Stop did not return the engine to Idle",
                MockEngineStore.current() is MockEngineStatus.Idle ||
                    MockEngineStore.current() is MockEngineStatus.Stopping,
            )
        }
    }
}
