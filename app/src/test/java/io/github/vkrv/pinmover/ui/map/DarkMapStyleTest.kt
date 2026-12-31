package io.github.vkrv.pinmover.ui.map

import org.junit.Assert.assertTrue
import org.junit.Test

class DarkMapStyleTest {
    @Test
    fun darkOverridesKeepADarkBasemapWithVisibleRoadsAndWater() {
        assertTrue(luma(DarkMapStyle.BACKGROUND) < 50.0)
        assertTrue(luma(DarkMapStyle.WATER) - luma(DarkMapStyle.BACKGROUND) > 20.0)
        assertTrue(luma(DarkMapStyle.ROAD_MINOR) - luma(DarkMapStyle.BACKGROUND) > 40.0)
        assertTrue(luma(DarkMapStyle.ROAD_MAJOR_INNER) - luma(DarkMapStyle.BACKGROUND) > 50.0)
        assertTrue(luma(DarkMapStyle.LABEL) > 180.0)
    }

    private fun luma(hex: String): Double {
        val value = hex.removePrefix("#")
        val r = value.substring(0, 2).toInt(16)
        val g = value.substring(2, 4).toInt(16)
        val b = value.substring(4, 6).toInt(16)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }
}
