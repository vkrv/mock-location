package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class JoystickMotionTest {
    @Test
    fun northSouthEastWestBearings() {
        assertEquals(0f, JoystickMotionMath.fromVector(JoystickVector(0f, -1f), 1.4, 1.0).bearingDegrees, 0.5f)
        assertEquals(90f, JoystickMotionMath.fromVector(JoystickVector(1f, 0f), 1.4, 1.0).bearingDegrees, 0.5f)
        assertEquals(180f, JoystickMotionMath.fromVector(JoystickVector(0f, 1f), 1.4, 1.0).bearingDegrees, 0.5f)
        assertEquals(270f, JoystickMotionMath.fromVector(JoystickVector(-1f, 0f), 1.4, 1.0).bearingDegrees, 0.5f)
    }

    @Test
    fun fullDeflectionUsesSelectedSpeedAndStepDistance() {
        val motion = JoystickMotionMath.fromVector(JoystickVector(0f, -1f), RouteSpeed.WALK_MPS, 1.0)
        assertTrue(motion.moving)
        assertEquals(RouteSpeed.WALK_MPS.toFloat(), motion.speedMps, 0.01f)
        assertEquals(RouteSpeed.WALK_MPS, motion.stepMeters, 0.01)
    }

    @Test
    fun halfDeflectionScalesSpeed() {
        val motion = JoystickMotionMath.fromVector(JoystickVector(0.5f, 0f), RouteSpeed.DRIVE_MPS, 2.0)
        assertEquals(RouteSpeed.DRIVE_MPS.toFloat() * 0.5f, motion.speedMps, 0.05f)
        assertEquals(RouteSpeed.DRIVE_MPS * 0.5 * 2.0, motion.stepMeters, 0.05)
        assertEquals(90f, motion.bearingDegrees, 0.5f)
    }

    @Test
    fun deadzoneHoldsStill() {
        val motion = JoystickMotionMath.fromVector(JoystickVector(0.02f, -0.02f), 4.5, 1.0)
        assertFalse(motion.moving)
        assertEquals(0f, motion.speedMps)
        assertEquals(0.0, motion.stepMeters, 0.0)
    }

    @Test
    fun northStepIncreasesLatitude() {
        val start = GeoCoordinate(48.8584, 2.2945)
        val (next, motion) = JoystickMotionMath.step(start, JoystickVector(0f, -1f), 13.0, 1.0)
        assertTrue(motion.moving)
        assertTrue(next.latitude > start.latitude)
        assertEquals(start.longitude, next.longitude, 0.00002)
        val distance = RouteGeometry.distanceMeters(start, next)
        assertEquals(13.0, distance, 0.2)
    }
}
