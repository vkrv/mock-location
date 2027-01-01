package com.rzr2.pinmover

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import com.rzr2.pinmover.ui.PinMoverTestTags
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
        composeRule.waitUntil(10_000) {
            runCatching {
                composeRule.onNodeWithText("Idle. Real location is unchanged.").assertIsDisplayed()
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
        val mock = DeviceSetup.waitForMockGps(48.8584, 2.2945, 20_000)
        assertNotNull("Starting from a favorite should update GPS with the saved coordinate", mock)
        composeRule.onNodeWithTag(PinMoverTestTags.STOP).performClick()
    }
}
