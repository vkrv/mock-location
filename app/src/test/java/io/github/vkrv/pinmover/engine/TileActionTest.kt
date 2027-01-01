package io.github.vkrv.pinmover.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TileActionTest {
    @Test
    fun runningAlwaysStops() {
        assertEquals(
            TileCommand.Stop,
            TileAction.decide(running = true, lastPinPresent = false, setupReady = false, directStartAllowed = false),
        )
    }

    @Test
    fun missingPinOrSetupOpensApp() {
        assertEquals(
            TileCommand.OpenApp,
            TileAction.decide(running = false, lastPinPresent = false, setupReady = true, directStartAllowed = true),
        )
        assertEquals(
            TileCommand.OpenApp,
            TileAction.decide(running = false, lastPinPresent = true, setupReady = false, directStartAllowed = true),
        )
    }

    @Test
    fun legalDirectStartWhenAllowed() {
        assertEquals(
            TileCommand.StartDirect,
            TileAction.decide(running = false, lastPinPresent = true, setupReady = true, directStartAllowed = true),
        )
    }

    @Test
    fun api31AndLaterOpenAppToStart() {
        assertFalse(TileAction.directStartAllowed(31))
        assertFalse(TileAction.directStartAllowed(36))
        assertTrue(TileAction.directStartAllowed(29))
        assertEquals(
            TileCommand.OpenAppToStart,
            TileAction.decide(
                running = false,
                lastPinPresent = true,
                setupReady = true,
                directStartAllowed = TileAction.directStartAllowed(36),
            ),
        )
    }

    @Test
    fun subtitlesMatchDesign() {
        assertEquals("Mock on", TileAction.subtitle(true))
        assertEquals("Mock off", TileAction.subtitle(false))
    }
}
