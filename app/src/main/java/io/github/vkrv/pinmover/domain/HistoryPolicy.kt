package io.github.vkrv.pinmover.domain

/**
 * History rules from DESIGN.md 4.5: newest first, cap 100, collapse
 * consecutive duplicate coordinates.
 */
object HistoryPolicy {
    const val MAX_ENTRIES = 100
    const val COORDINATE_DECIMALS = 6

    fun coordinateKey(coordinate: GeoCoordinate): String =
        CoordinateFormatter.formatPair(coordinate)

    fun sameCoordinate(first: GeoCoordinate, second: GeoCoordinate): Boolean =
        coordinateKey(first) == coordinateKey(second)

    fun defaultName(label: String?, coordinate: GeoCoordinate): String {
        val trimmed = label?.trim().orEmpty()
        return trimmed.ifEmpty { CoordinateFormatter.formatPair(coordinate) }
    }

    fun matchesQuery(place: SavedPlace, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return place.name.contains(needle, ignoreCase = true) ||
            CoordinateFormatter.formatPair(place.coordinate).contains(needle, ignoreCase = true)
    }

    fun filter(places: List<SavedPlace>, query: String): List<SavedPlace> =
        places.filter { matchesQuery(it, query) }
}
