package io.github.vkrv.pinmover.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class DarkSurfaceFloorTest {
    @Test
    fun nearBlackDynamicSurfacesLiftToTheBrandDarkFloor() {
        val lifted = DarkSurfaceFloor.lift(
            PinMoverDarkColors.copy(
                background = Color(0xFF121318),
                surface = Color(0xFF121318),
                surfaceContainer = Color(0xFF1A1C1E),
            ),
        )
        assertEquals(SandDark, lifted.background)
        assertEquals(SandDark, lifted.surface)
        assertEquals(DarkSurfaceContainer, lifted.surfaceContainer)
    }

    @Test
    fun brandDarkSurfacesStayUnchanged() {
        val lifted = DarkSurfaceFloor.lift(PinMoverDarkColors)
        assertEquals(PinMoverDarkColors.background, lifted.background)
        assertEquals(PinMoverDarkColors.surface, lifted.surface)
        assertEquals(PinMoverDarkColors.surfaceContainer, lifted.surfaceContainer)
    }
}
