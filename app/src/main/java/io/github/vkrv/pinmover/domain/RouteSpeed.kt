package io.github.vkrv.pinmover.domain

/**
 * Route travel speed. Presets match DESIGN.md 4.6. Custom values stay inside
 * 0.5–30 m/s so playback remains a walking-to-driving range.
 */
object RouteSpeed {
    const val WALK_MPS = 1.4
    const val CYCLE_MPS = 4.5
    const val DRIVE_MPS = 13.0
    const val MIN_MPS = 0.5
    const val MAX_MPS = 30.0

    fun clamp(speedMps: Double): Double = speedMps.coerceIn(MIN_MPS, MAX_MPS)

    fun presetOf(speedMps: Double): RouteSpeedPreset? = when {
        nearly(speedMps, WALK_MPS) -> RouteSpeedPreset.Walk
        nearly(speedMps, CYCLE_MPS) -> RouteSpeedPreset.Cycle
        nearly(speedMps, DRIVE_MPS) -> RouteSpeedPreset.Drive
        else -> null
    }

    private fun nearly(value: Double, target: Double): Boolean =
        kotlin.math.abs(value - target) < 0.05
}

enum class RouteSpeedPreset(val metersPerSecond: Double) {
    Walk(RouteSpeed.WALK_MPS),
    Cycle(RouteSpeed.CYCLE_MPS),
    Drive(RouteSpeed.DRIVE_MPS),
}
