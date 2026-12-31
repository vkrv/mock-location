package io.github.vkrv.pinmover.domain

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapEndpointsTest {
    @After
    fun reset() {
        MapEndpoints.reset()
    }

    @Test
    fun defaultStylesAndPhotonAreSwitchable() {
        assertEquals(MapEndpoints.DEFAULT_STYLE_LIGHT, MapEndpoints.styleUrl(false))
        assertEquals(MapEndpoints.DEFAULT_STYLE_DARK, MapEndpoints.styleUrl(true))
        MapEndpoints.override(
            styleLightUrl = "https://example.test/light",
            photonBaseUrl = "https://example.test/photon/",
        )
        assertEquals("https://example.test/light", MapEndpoints.styleUrl(false))
        assertTrue(MapEndpoints.photonSearchUrl("paris", 1.0, 2.0, "en").startsWith("https://example.test/photon/api/"))
    }
}
