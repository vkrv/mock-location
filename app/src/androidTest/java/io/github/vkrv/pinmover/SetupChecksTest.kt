package io.github.vkrv.pinmover

import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vkrv.pinmover.ui.PinMoverTestTags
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
        composeRule.onNodeWithText("2/6").assertIsDisplayed()
        composeRule.onNodeWithText("Status: Not selected yet").assertIsDisplayed()
        composeRule.onNodeWithText("Open Developer options").assertIsDisplayed()
    }

    @Test
    fun developerOptionsOffShowsAboutPhoneStep() {
        DeviceSetup.disableDeveloperOptions()
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Turn on Developer options").assertIsDisplayed()
        composeRule.onNodeWithText("Open About phone").assertIsDisplayed()
        composeRule.onNodeWithText("Status: Off").assertIsDisplayed()
    }

    @Test
    fun grantingMockAppOnResumeAdvancesPastSelection() {
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Status: Not selected yet").assertIsDisplayed()

        DeviceSetup.allowMockApp()
        relaunch()
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText("Select PinMover as the mock location app")
                .fetchSemanticsNodes()
                .isEmpty(),
        )
        assertTrue(
            composeRule.onAllNodesWithText("Status: Not selected yet")
                .fetchSemanticsNodes()
                .isEmpty(),
        )
    }

    @Test
    fun revokedLocationPermissionShowsRecoveryOnHome() {
        DeviceSetup.makeReady()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.START).performScrollTo().assertIsDisplayed()

        scenario?.close()
        DeviceSetup.revokeLocationPermission()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("Approximate location is required before mocking can start.")
            .assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.FINISH_SETUP).performScrollTo().assertIsDisplayed()
        assertTrue(
            composeRule.onAllNodesWithTag(PinMoverTestTags.START).fetchSemanticsNodes().isEmpty(),
        )
    }

    @Test
    fun revokedMockAppShowsRecoveryBanner() {
        DeviceSetup.makeReady()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.START).performScrollTo().assertIsDisplayed()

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
        composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
        composeRule.onNodeWithText("Device location is off.").assertIsDisplayed()
        composeRule.onNodeWithText("Open location settings").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.FINISH_SETUP).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notificationDenialIsAWarningAndDoesNotHideStart() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            DeviceSetup.makeReady()
            launch()
            composeRule.onNodeWithTag(PinMoverTestTags.START).performScrollTo().assertIsDisplayed()
            return
        }
        DeviceSetup.makeReady()
        scenario?.close()
        DeviceSetup.revokeNotificationPermission()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.NOTIFICATION_BANNER).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Notifications are off. Stop still works from the app.").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.START).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun notNowLandsOnBlockedHome() {
        DeviceSetup.denyMockApp()
        launch()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_NOT_NOW).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.TITLE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.READINESS_BANNER).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.FINISH_SETUP).performScrollTo().assertIsDisplayed()
    }

    private fun launch() {
        scenario?.close()
        scenario = ActivityScenario.launch(MainActivity::class.java)
        composeRule.waitForIdle()
    }

    private fun relaunch() {
        scenario?.recreate()
        composeRule.waitForIdle()
    }

    private fun nodeExists(tag: String): Boolean =
        composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty()
}
