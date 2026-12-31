package io.github.vkrv.pinmover.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

class StopColorsTest {
    @Test
    fun brandLightAndDarkStopMeetContrast() {
        val light = StopColors.containerAndContent(PinMoverLightColors, darkTheme = false)
        val dark = StopColors.containerAndContent(PinMoverDarkColors, darkTheme = true)
        assertTrue(StopColors.contrastRatio(light.first, light.second) >= 4.5f)
        assertTrue(StopColors.contrastRatio(dark.first, dark.second) >= 4.5f)
    }
}
