package io.github.vkrv.pinmover.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlaySnapTest {
    @Test
    fun snapsToNearestEdgeAndClampsY() {
        val left = OverlaySnap.snapToEdge(10, 400, 100, 56, 400, 800, 12)
        assertEquals(OverlayEdge.Start.name, left.edge)
        assertEquals(12, left.x)
        val right = OverlaySnap.snapToEdge(280, 900, 100, 56, 400, 800, 12)
        assertEquals(OverlayEdge.End.name, right.edge)
        assertEquals(288, right.x)
        assertEquals(732, right.y)
    }
}
