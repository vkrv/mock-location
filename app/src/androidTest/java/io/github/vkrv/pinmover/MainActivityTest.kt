package io.github.vkrv.pinmover

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainActivityTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun firstScreenShowsPinMoverNameAndPurpose() {
        composeRule.onNodeWithTag(PinMoverTestTags.TITLE).assertIsDisplayed()
        composeRule.onNodeWithText("PinMover").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PURPOSE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.CHECK).assertIsDisplayed()
    }

    @Test
    fun validateShowsParsedCoordinate() {
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).performTextInput("37.7749")
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).performTextInput("-122.4194")
        composeRule.onNodeWithTag(PinMoverTestTags.CHECK).performClick()
        composeRule.onNodeWithTag(PinMoverTestTags.RESULT).assertIsDisplayed()
        composeRule.onNodeWithText("Valid coordinate: 37.774900, -122.419400").assertIsDisplayed()
    }
}
