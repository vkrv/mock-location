package io.github.vkrv.pinmover

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import io.github.vkrv.pinmover.ui.PinMoverTestTags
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

    @Test
    fun firstScreenShowsPinMoverNameAndEngineControls() {
        composeRule.onNodeWithTag(PinMoverTestTags.TITLE).assertIsDisplayed()
        composeRule.onNodeWithText("PinMover").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PURPOSE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.STOP).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.STATUS).assertIsDisplayed()
        composeRule.onNodeWithText("Idle. Real location is unchanged.").assertIsDisplayed()
    }

    @Test
    fun startWithInvalidCoordinatesShowsParserError() {
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextInput("north")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextInput("10")
        composeRule.onNodeWithTag(PinMoverTestTags.START).performClick()
        composeRule.onNodeWithTag(PinMoverTestTags.RESULT).assertIsDisplayed()
        composeRule.onNodeWithText("Use decimal degrees, for example 37.7749 and -122.4194.")
            .assertIsDisplayed()
    }
}
