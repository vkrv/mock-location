package com.rzr2.pinmover.ui.compose

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.ui.PinMoverTestTags
import com.rzr2.pinmover.ui.home.MapHomeScreen
import com.rzr2.pinmover.ui.theme.PinMoverTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MapHomeComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun mapHomeRendersSearchSheetAndStart() {
        setMapHome()

        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PIN_SHEET).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
        composeRule.onNodeWithText("Idle. Real location is unchanged.").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ATTRIBUTION).assertIsDisplayed()
    }

    @Test
    fun enterCoordinatesOpensTheCoordinateSheet() {
        setMapHome()

        composeRule.onNodeWithTag(PinMoverTestTags.ENTER_COORDINATES).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.LATITUDE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.LONGITUDE).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.CONFIRM_COORDINATES).assertIsDisplayed()
    }

    @Test
    fun searchOpensTheSearchScreen() {
        setMapHome()

        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH_FIELD).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH_BACK).assertIsDisplayed()
    }

    private fun setMapHome(darkTheme: Boolean = false) {
        composeRule.setContent {
            PinMoverTheme(darkTheme = darkTheme, dynamicColor = false) {
                MapHomeScreen(
                    darkTheme = darkTheme,
                    engineStatus = MockEngineStatus.Idle,
                    evaluation = readyEvaluation(),
                    onStart = {},
                    onStop = {},
                    onFinishSetup = {},
                    onFixIssue = {},
                )
            }
        }
    }
}
