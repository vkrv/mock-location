package io.github.vkrv.pinmover.domain

data class PlaceSearchHit(
    val name: String,
    val locality: String,
    val coordinate: GeoCoordinate,
    val isCoordinateQuery: Boolean = false,
)

sealed interface PlaceSearchOutcome {
    data class Results(val hits: List<PlaceSearchHit>) : PlaceSearchOutcome
    data object Empty : PlaceSearchOutcome
    data object NeedsNetwork : PlaceSearchOutcome
    data object Idle : PlaceSearchOutcome
}

interface PlaceSearchClient {
    suspend fun search(
        query: String,
        bias: GeoCoordinate?,
        language: String,
    ): List<PlaceSearchHit>

    suspend fun reverse(
        coordinate: GeoCoordinate,
        language: String,
    ): PlaceSearchHit?
}

object CoordinateHandoff {
    fun parseQuery(query: String): CoordinateParseResult? {
        val trimmed = query.trim()
        if (!trimmed.contains(',')) return null
        return CoordinateParser.parsePair(trimmed)
    }

    fun coordinateHit(coordinate: GeoCoordinate): PlaceSearchHit = PlaceSearchHit(
        name = CoordinateFormatter.formatPair(coordinate),
        locality = "",
        coordinate = coordinate,
        isCoordinateQuery = true,
    )
}

object GeoDistance {
    fun metersBetween(from: GeoCoordinate, to: GeoCoordinate): Double {
        val earthRadius = 6_371_000.0
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLat = Math.toRadians(to.latitude - from.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val hav = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(lat1) * kotlin.math.cos(lat2) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        return 2 * earthRadius * kotlin.math.asin(kotlin.math.sqrt(hav))
    }

    fun format(meters: Double): String = when {
        meters < 1000 -> "${meters.toInt()} m"
        else -> String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
    }
}
