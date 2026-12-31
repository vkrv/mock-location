package io.github.vkrv.pinmover.setup

import org.junit.Assert.assertEquals
import org.junit.Test

class DeveloperOptionsGuideTest {
    @Test
    fun pixelAndUnknownManufacturersUseTheStockPath() {
        assertEquals(OemPath.Pixel, DeveloperOptionsGuide.pathFor("Google"))
        assertEquals(OemPath.Pixel, DeveloperOptionsGuide.pathFor(null))
        assertEquals(OemPath.Generic, DeveloperOptionsGuide.pathFor("Fairphone"))
    }

    @Test
    fun knownOemsGetTheirOwnBuildNumberPath() {
        assertEquals(OemPath.Samsung, DeveloperOptionsGuide.pathFor("samsung"))
        assertEquals(OemPath.Xiaomi, DeveloperOptionsGuide.pathFor("Xiaomi"))
        assertEquals(OemPath.Xiaomi, DeveloperOptionsGuide.pathFor("Redmi"))
        assertEquals(OemPath.OnePlus, DeveloperOptionsGuide.pathFor("OnePlus"))
    }
}
