package io.github.vkrv.pinmover.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemKeepRunningTest {
    @Test
    fun detectsAggressiveOemFamilies() {
        assertEquals(OemFamily.Samsung, OemKeepRunning.family("samsung"))
        assertEquals(OemFamily.Xiaomi, OemKeepRunning.family("Xiaomi"))
        assertEquals(OemFamily.Xiaomi, OemKeepRunning.family("Redmi"))
        assertEquals(OemFamily.Huawei, OemKeepRunning.family("HUAWEI"))
        assertEquals(OemFamily.Huawei, OemKeepRunning.family("HONOR"))
        assertEquals(OemFamily.OnePlusOppoRealme, OemKeepRunning.family("OnePlus"))
        assertEquals(OemFamily.OnePlusOppoRealme, OemKeepRunning.family("OPPO"))
        assertEquals(OemFamily.OnePlusOppoRealme, OemKeepRunning.family("realme"))
        assertEquals(OemFamily.Vivo, OemKeepRunning.family("vivo"))
        assertEquals(OemFamily.Pixel, OemKeepRunning.family("Google"))
        assertEquals(OemFamily.Other, OemKeepRunning.family("Fairphone"))
    }

    @Test
    fun samsungGuideIncludesSleepingAppsAndUnrestrictedBattery() {
        val guide = OemKeepRunning.guide("samsung")
        assertTrue(guide.steps.any { it.contains("Unrestricted") })
        assertTrue(guide.steps.any { it.contains("Sleeping") })
        assertTrue(guide.deepLinks.isNotEmpty())
    }

    @Test
    fun pixelGuideHasNoOemDeepLink() {
        val guide = OemKeepRunning.guide("Google")
        assertTrue(guide.deepLinks.isEmpty())
        assertTrue(guide.steps.isNotEmpty())
    }
}
