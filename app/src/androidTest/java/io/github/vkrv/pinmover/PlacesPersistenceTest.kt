package io.github.vkrv.pinmover

import android.Manifest
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.rule.GrantPermissionRule
import io.github.vkrv.pinmover.data.PlacesDatabase
import io.github.vkrv.pinmover.ui.PinMoverTestTags
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PlacesPersistenceTest {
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
    fun savedFavoriteSurvivesActivityRestartAndDatabaseReopen() {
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
            runCatching {
                composeRule.onNodeWithText("48.858400, 2.294500").assertIsDisplayed()
                true
            }.getOrDefault(false)
        }

        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.NAV_MAP).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.PIN_COORDINATE).assertIsDisplayed()
        composeRule.onNodeWithText("48.858400, 2.294500").assertIsDisplayed()
        composeRule.onNodeWithTag(PinMoverTestTags.NAV_PLACES).performClick()
        composeRule.onNodeWithText("48.858400, 2.294500").assertIsDisplayed()

        // Close and reopen Room the way a process restart would, then rebind
        // the live Application repository so later tests do not see a closed DB.
        PlacesDatabase.closeAndClear()
        val app = composeRule.activity.application as PinMoverApplication
        app.bindPlacesDatabase()
        composeRule.activityRule.scenario.recreate()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag(PinMoverTestTags.NAV_PLACES).performClick()
        composeRule.onNodeWithText("48.858400, 2.294500").assertIsDisplayed()

        val favorites = runBlocking { app.placesRepository.favorites() }
        assertEquals(1, favorites.size)
        assertEquals(48.8584, favorites.single().coordinate.latitude, 0.000001)
        assertEquals(2.2945, favorites.single().coordinate.longitude, 0.000001)
    }
}
