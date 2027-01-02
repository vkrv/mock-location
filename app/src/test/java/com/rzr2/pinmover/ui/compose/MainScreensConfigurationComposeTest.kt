package com.rzr2.pinmover.ui.compose

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.rzr2.pinmover.domain.SetupEvaluator
import com.rzr2.pinmover.domain.SetupStep
import com.rzr2.pinmover.engine.MockEngineStatus
import com.rzr2.pinmover.setup.SetupPreferences
import com.rzr2.pinmover.ui.PinMoverTestTags
import com.rzr2.pinmover.ui.home.MapHomeScreen
import com.rzr2.pinmover.ui.places.PlacesScreen
import com.rzr2.pinmover.ui.routes.RoutesScreen
import com.rzr2.pinmover.ui.settings.SettingsScreen
import com.rzr2.pinmover.ui.setup.GuidedSetupScreen
import com.rzr2.pinmover.ui.theme.PinMoverTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class MainScreensConfigurationComposeTest {
    @get:Rule
    val composeRule = createComposeRule()

    protected abstract val darkTheme: Boolean

    @Test
    fun mapHomeRenders() {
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
        composeRule.onNodeWithTag(PinMoverTestTags.SEARCH).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.START).assertIsDisplayed()
    }

    @Test
    fun placesEmptyRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = darkTheme, dynamicColor = false) {
                PlacesScreen(
                    favorites = emptyList(),
                    history = emptyList(),
                    onOpenPlace = {},
                    onStartPlace = {},
                    onRename = { _, _ -> },
                    onDelete = { null },
                    onUndoDelete = {},
                    onGoToMap = {},
                )
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.PLACES).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.PLACES_EMPTY).assertIsDisplayed()
    }

    @Test
    fun routesEmptyRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = darkTheme, dynamicColor = false) {
                RoutesScreen(
                    routes = emptyList(),
                    importError = null,
                    onNewRoute = {},
                    onImportGpx = {},
                    onOpenRoute = {},
                    onStartRoute = {},
                    onDelete = { null },
                    onUndoDelete = {},
                    onDismissImportError = {},
                )
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTES).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.ROUTE_NEW).assertIsDisplayed()
    }

    @Test
    fun settingsRenders() {
        composeRule.setContent {
            PinMoverTheme(darkTheme = darkTheme, dynamicColor = false) {
                SettingsScreen(
                    evaluation = readyEvaluation(),
                    onOpenSetup = {},
                    onOpenLicenses = {},
                    onOpenKeepRunning = {},
                    onFixIssue = {},
                )
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.SETTINGS).assertIsDisplayed()
    }

    @Test
    fun setupWelcomeRenders() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val facts = incompleteFacts()
        composeRule.setContent {
            PinMoverTheme(darkTheme = darkTheme, dynamicColor = false) {
                GuidedSetupScreen(
                    step = SetupStep.Welcome,
                    facts = facts,
                    evaluation = SetupEvaluator.evaluate(facts),
                    preferences = SetupPreferences(context),
                    onStepChange = {},
                    onFinished = {},
                    onRefresh = {},
                    intentFailed = false,
                    onIntentFailed = {},
                )
            }
        }
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_WELCOME).assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.SETUP_CONTINUE).assertIsDisplayed()
    }
}

@Config(sdk = [34], qualifiers = "w411dp-h891dp-night")
class MainScreensNightComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = true
}

@Config(sdk = [34], qualifiers = "w360dp-h640dp")
class MainScreensSmallWidthComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}

@Config(sdk = [34], qualifiers = "w800dp-h1280dp")
class MainScreensTabletComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}

@Config(sdk = [34], qualifiers = "w891dp-h411dp-land")
class MainScreensLandscapeComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}

@Config(sdk = [34], qualifiers = "ar-ldrtl-w411dp-h891dp")
class MainScreensRtlComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}

@Config(sdk = [34], qualifiers = "w360dp-h640dp", fontScale = 2.0f)
class MainScreensSmallFont2ComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}

@Config(sdk = [26], qualifiers = "w411dp-h891dp")
class MainScreensApi26ComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}

@Config(sdk = [36], qualifiers = "w411dp-h891dp")
class MainScreensApi36ComposeTest : MainScreensConfigurationComposeTest() {
    override val darkTheme: Boolean = false
}
