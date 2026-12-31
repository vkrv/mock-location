package io.github.vkrv.pinmover

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val permissionRule: GrantPermissionRule = GrantPermissionRule.grant(
        Manifest.permission.ACCESS_COARSE_LOCATION,
    )

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Before
    fun prepareReadyDevice() {
        DeviceSetup.makeReady()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
    }

    @Test
    fun firstScreenShowsMapHomeAndStart() {
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PIN_SHEET).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.STATUS).assertIsDisplayed()
        composeRule.onNodeWithText("Idle. Real location is unchanged.").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
        composeRule.onNodeWithText("Start mock location").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ATTRIBUTION).assertIsDisplayed()
    }

    @Test
    fun startWithInvalidCoordinatesShowsParserError() {
        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextReplacement("north")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextReplacement("10")
        composeRule.onNodeWithTag(PinMoverTestTags.CONFIRM_COORDINATES).performClick()
        composeRule.waitUntil(5_000) {
            runCatching {
                composeRule.onNodeWithTag(PinMoverTestTags.RESULT).performScrollTo().assertIsDisplayed()
                true
            }.getOrDefault(false)
        }
        composeRule.onNodeWithText("Use decimal degrees, for example 37.7749 and -122.4194.")
            .assertIsDisplayed()
    }
}
