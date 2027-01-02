package com.rzr2.pinmover

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.rzr2.pinmover.ui.PinMoverTestTags
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SetupChecksTest {
    @get:Rule
    val composeRule = createEmptyComposeRule()

    private var scenario: ActivityScenario<MainActivity>? = null

    @Before
    fun resetDevice() {
        DeviceSetup.restoreDefaults()
        DeviceSetup.clearSetupPreferences()
    }

    @After
    fun tearDown() {
        scenario?.close()
        scenario = null
        DeviceSetup.restoreDefaults()
    }

    @Test
    fun incompleteSetupShowsWelcomeThenMockAppStep() {
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_WELCOME).assertIsDisplayed()
        composeRule.onNodeWithText("PinMover sets a mock location for testing and privacy, using Android's official mock location setting.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Select PinMover as the mock location app").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_PROGRESS).assertIsDisplayed()
        composeRule.onNodeWithText("Step 2 of 6").assertIsDisplayed()
        composeRule.onNodeWithText("Not selected yet").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_PRIMARY)
            .assertIsDisplayed()
            .assertTextEquals("Open Developer options")
    }

    @Test
    fun developerOptionsOffShowsAboutPhoneStep() {
        DeviceSetup.disableDeveloperOptions()
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Turn on Developer options").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_PRIMARY)
            .assertIsDisplayed()
            .assertTextEquals("Open About phone")
        composeRule.onNodeWithText("Off").assertIsDisplayed()
    }

    @Test
    fun grantingMockAppOnResumeAdvancesPastSelection() {
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Not selected yet").assertIsDisplayed()

        DeviceSetup.allowMockApp()
        relaunch()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText("Select PinMover as the mock location app")
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        assertTrue(
            composeRule.onAllNodesWithText("Not selected yet")
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    fun revokedMockAppShowsRecoveryBanner() {
        DeviceSetup.makeReady()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()

        DeviceSetup.denyMockApp()
        scenario?.onActivity { }
        relaunch()
        composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("PinMover is not the selected mock location app.").assertIsDisplayed()
        composeRule.onNodeWithText("Open Developer options").assertIsDisplayed()
    }

    @Test
    fun deviceLocationOffBlocksStart() {
        DeviceSetup.makeReady()
        DeviceSetup.disableLocation()
        launch()
        DeviceSetup.dismissLocationOffWarningIfPresent()
        composeRule.waitForIdle()
        composeRule.waitUntil(10_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("Device location is off.").assertIsDisplayed()
        composeRule.onNodeWithText("Open location settings").assertIsDisplayed()
        composeRule.waitUntil(10_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.FINISH_SETUP).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }

    @Test
    fun readyHomeShowsStartWhenNotificationsAreAllowed() {
        DeviceSetup.makeReady()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
    }

    @Test
    fun notNowLandsOnBlockedHome() {
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_NOT_NOW).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
        composeRule.waitUntil(10_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.FINISH_SETUP).assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
    }

    private fun launch() {
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        DeviceSetup.dismissLocationOffWarningIfPresent()
        if (scenario?.state == Lifecycle.State.DESTROYED) {
            scenario = ActivityScenario.launch(MainActivity::class.java)
            DeviceSetup.dismissLocationOffWarningIfPresent()
        }
        composeRule.waitForIdle()
    }

    private fun relaunch() {
        scenario?.recreate()
        composeRule.waitForIdle()
    }

}
