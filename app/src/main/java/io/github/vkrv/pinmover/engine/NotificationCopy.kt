package io.github.vkrv.pinmover.engine

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Route playback notification copy. Title is the route name; status is
 * readable at a glance, including pause and remaining distance.
 */
object NotificationCopy {
    fun routeTitle(routeName: String): String = routeName.ifBlank { "Route" }

    fun routeStatus(fix: PlaybackFix): String {
        val percent = (fix.progress * 100).toInt().coerceIn(0, 100)
        val remaining = formatDistance(fix.distanceRemainingMeters)
        return if (fix.paused) {
            "Paused · $percent% · $remaining left"
        } else {
            "Playing ${formatRate(fix.rate)} · $percent% · $remaining left"
        }
    }

    fun formatRate(rate: Double): String =
        if (rate == rate.toInt().toDouble()) "${rate.toInt()}x" else "${rate}x"

    fun formatDistance(meters: Double): String =
        if (meters >= 1000) {
            String.format(Locale.US, "%.1f km", meters / 1000.0)
        } else {
            "${meters.roundToInt()} m"
        }
}
