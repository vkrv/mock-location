package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.JoystickMotionMath
import io.github.vkrv.pinmover.domain.JoystickVector
import io.github.vkrv.pinmover.domain.RouteSpeed

/**
 * Manual mock-pin movement driven by the floating joystick. The overlay never
 * talks to providers; the foreground service ticks this controller at 1 Hz.
 */
class JoystickController(
    start: GeoCoordinate,
    speedMps: Double = RouteSpeed.WALK_MPS,
) {
    var coordinate: GeoCoordinate = start
        private set
    var speedMps: Double = RouteSpeed.clamp(speedMps)
        private set
    var vector: JoystickVector = JoystickVector(0f, 0f)
        private set
    var bearingDegrees: Float = 0f
        private set
    var currentSpeedMps: Float = 0f
        private set

    private var lastTickElapsedMs: Long? = null

    fun setSpeed(speedMps: Double) {
        this.speedMps = RouteSpeed.clamp(speedMps)
    }

    fun setVector(x: Float, y: Float) {
        vector = JoystickVector(x, y)
    }

    fun hold() {
        vector = JoystickVector(0f, 0f)
        currentSpeedMps = 0f
        lastTickElapsedMs = null
    }

    fun tick(nowElapsedMs: Long): JoystickFix {
        val previous = lastTickElapsedMs
        lastTickElapsedMs = nowElapsedMs
        val dtSeconds = if (previous == null) {
            0.0
        } else {
            ((nowElapsedMs - previous).coerceAtLeast(0L)) / 1_000.0
        }
        val (next, motion) = JoystickMotionMath.step(
            from = coordinate,
            vector = vector,
            selectedSpeedMps = speedMps,
            dtSeconds = if (dtSeconds <= 0.0) 1.0 else dtSeconds,
        )
        // First tick after a hold still reports the current vector so the next
        // scheduled second moves. A zero dt on the first sample keeps the pin.
        if (previous == null) {
            currentSpeedMps = 0f
            return snapshot()
        }
        coordinate = next
        bearingDegrees = if (motion.moving) motion.bearingDegrees else bearingDegrees
        currentSpeedMps = motion.speedMps
        return snapshot()
    }

    fun snapshot(): JoystickFix = JoystickFix(
        coordinate = coordinate,
        bearingDegrees = bearingDegrees,
        speedMps = currentSpeedMps,
        selectedSpeedMps = speedMps,
        vector = vector,
        moving = currentSpeedMps > 0f,
    )
}

data class JoystickFix(
    val coordinate: GeoCoordinate,
    val bearingDegrees: Float,
    val speedMps: Float,
    val selectedSpeedMps: Double,
    val vector: JoystickVector,
    val moving: Boolean,
)
