package com.rzr2.pinmover.engine

import com.rzr2.pinmover.domain.GeoCoordinate
import com.rzr2.pinmover.domain.RouteSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JoystickControllerTest {
    @Test
    fun holdKeepsCoordinateAndZeroSpeed() {
        val start = GeoCoordinate(48.8584, 2.2945)
        val controller = JoystickController(start, RouteSpeed.WALK_MPS)
        controller.tick(0L)
        controller.setVector(0f, -1f)
        val moved = controller.tick(1_000L)
        assertTrue(moved.coordinate.latitude > start.latitude)
        controller.hold()
        val held = controller.tick(2_000L)
        assertEquals(moved.coordinate.latitude, held.coordinate.latitude, 0.0)
        assertEquals(0f, held.speedMps)
    }
}
