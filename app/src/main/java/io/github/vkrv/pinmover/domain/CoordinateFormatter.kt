package io.github.vkrv.pinmover.domain

import java.util.Locale

/**
 * Formats coordinates with a decimal point regardless of the device locale.
 */
object CoordinateFormatter {
    fun formatPair(coordinate: GeoCoordinate): String =
        String.format(Locale.US, "%.6f, %.6f", coordinate.latitude, coordinate.longitude)

    fun formatSuccessMessage(template: String, coordinate: GeoCoordinate): String =
        String.format(Locale.US, template, coordinate.latitude, coordinate.longitude)
}
