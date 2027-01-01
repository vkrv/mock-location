package io.github.vkrv.pinmover.domain

import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

/**
 * Screen-space joystick deflection. [x] is positive to the right, [y] is
 * positive downward, matching Compose pointer coordinates. Values are
 * typically in [-1, 1] after dividing by the pad radius.
 */
data class JoystickVector(
    val x: Float,
    val y: Float,
)

data class JoystickMotion(
    val bearingDegrees: Float,
    val speedMps: Float,
    val stepMeters: Double,
    val moving: Boolean,
)

/**
 * Maps a joystick deflection to mock-pin motion. Full deflection travels at
 * the selected Walk / Cycle / Drive speed. Partial deflection scales speed.
 * Screen-up is north (bearing 0).
 */
object JoystickMotionMath {
    const val DEADZONE = 0.08f

    fun fromVector(
        vector: JoystickVector,
        selectedSpeedMps: Double,
        dtSeconds: Double,
    ): JoystickMotion {
        val magnitude = min(1f, hypot(vector.x.toDouble(), vector.y.toDouble()).toFloat())
        if (magnitude < DEADZONE || dtSeconds <= 0.0) {
            return JoystickMotion(
                bearingDegrees = 0f,
                speedMps = 0f,
                stepMeters = 0.0,
                moving = false,
            )
        }
        val bearing = (
            Math.toDegrees(atan2(vector.x.toDouble(), (-vector.y).toDouble())) + 360.0
            ) % 360.0
        val speed = (RouteSpeed.clamp(selectedSpeedMps) * magnitude).toFloat()
        return JoystickMotion(
            bearingDegrees = bearing.toFloat(),
            speedMps = speed,
            stepMeters = speed * dtSeconds,
            moving = true,
        )
    }

    fun step(
        from: GeoCoordinate,
        vector: JoystickVector,
        selectedSpeedMps: Double,
        dtSeconds: Double,
    ): Pair<GeoCoordinate, JoystickMotion> {
        val motion = fromVector(vector, selectedSpeedMps, dtSeconds)
        if (!motion.moving) return from to motion
        val next = RouteGeometry.destination(
            from = from,
            bearingDegrees = motion.bearingDegrees.toDouble(),
            distanceMeters = motion.stepMeters,
        )
        return next to motion
    }
}
