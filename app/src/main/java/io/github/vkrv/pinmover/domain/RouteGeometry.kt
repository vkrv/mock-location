package io.github.vkrv.pinmover.domain

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Polyline math for route playback. Distances use the haversine formula on a
 * spherical Earth so interpolation stays continuous between waypoints.
 */
object RouteGeometry {
    const val EARTH_RADIUS_METERS = 6_371_000.0

    fun distanceMeters(from: GeoCoordinate, to: GeoCoordinate): Double {
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(lat1) * cos(lat2) * sin(dLon / 2) * sin(dLon / 2)
        return 2 * EARTH_RADIUS_METERS * asin(min(1.0, sqrt(a)))
    }

    fun bearingDegrees(from: GeoCoordinate, to: GeoCoordinate): Float {
        if (from.latitude == to.latitude && from.longitude == to.longitude) {
            return 0f
        }
        val lat1 = Math.toRadians(from.latitude)
        val lat2 = Math.toRadians(to.latitude)
        val dLon = Math.toRadians(to.longitude - from.longitude)
        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val bearing = Math.toDegrees(atan2(y, x))
        return ((bearing + 360.0) % 360.0).toFloat()
    }

    fun interpolate(from: GeoCoordinate, to: GeoCoordinate, fraction: Double): GeoCoordinate {
        val t = fraction.coerceIn(0.0, 1.0)
        if (t == 0.0) return from
        if (t == 1.0) return to
        val lat1 = Math.toRadians(from.latitude)
        val lon1 = Math.toRadians(from.longitude)
        val lat2 = Math.toRadians(to.latitude)
        val lon2 = Math.toRadians(to.longitude)
        val distance = distanceMeters(from, to) / EARTH_RADIUS_METERS
        if (distance < 1e-12) return from
        val a = sin((1 - t) * distance) / sin(distance)
        val b = sin(t * distance) / sin(distance)
        val x = a * cos(lat1) * cos(lon1) + b * cos(lat2) * cos(lon2)
        val y = a * cos(lat1) * sin(lon1) + b * cos(lat2) * sin(lon2)
        val z = a * sin(lat1) + b * sin(lat2)
        val lat = atan2(z, sqrt(x * x + y * y))
        val lon = atan2(y, x)
        return GeoCoordinate(
            latitude = Math.toDegrees(lat).coerceIn(GeoCoordinate.MIN_LATITUDE, GeoCoordinate.MAX_LATITUDE),
            longitude = wrapLongitude(Math.toDegrees(lon)),
        )
    }

    fun cumulativeDistances(points: List<GeoCoordinate>): DoubleArray {
        val cumulative = DoubleArray(points.size)
        for (index in 1 until points.size) {
            cumulative[index] = cumulative[index - 1] + distanceMeters(points[index - 1], points[index])
        }
        return cumulative
    }

    fun totalDistanceMeters(points: List<GeoCoordinate>): Double {
        if (points.size < 2) return 0.0
        return cumulativeDistances(points).last()
    }

    fun positionAt(points: List<GeoCoordinate>, distanceMeters: Double): RoutePosition {
        require(points.size >= 2) { "A route needs at least two waypoints" }
        val cumulative = cumulativeDistances(points)
        val total = cumulative.last()
        val clamped = distanceMeters.coerceIn(0.0, total)
        if (clamped <= 0.0) {
            return RoutePosition(
                coordinate = points.first(),
                bearingDegrees = bearingDegrees(points[0], points[1]),
                segmentIndex = 0,
                distanceAlongMeters = 0.0,
            )
        }
        if (clamped >= total) {
            val last = points.lastIndex
            return RoutePosition(
                coordinate = points.last(),
                bearingDegrees = bearingDegrees(points[last - 1], points[last]),
                segmentIndex = last - 1,
                distanceAlongMeters = total,
            )
        }
        var segment = 0
        while (segment < cumulative.lastIndex && cumulative[segment + 1] < clamped) {
            segment += 1
        }
        val start = points[segment]
        val end = points[segment + 1]
        val span = cumulative[segment + 1] - cumulative[segment]
        val fraction = if (span <= 0.0) 0.0 else (clamped - cumulative[segment]) / span
        return RoutePosition(
            coordinate = interpolate(start, end, fraction),
            bearingDegrees = bearingDegrees(start, end),
            segmentIndex = segment,
            distanceAlongMeters = clamped,
        )
    }

    /**
     * Destination reached by travelling [distanceMeters] from [from] along
     * [bearingDegrees] (0 = north, 90 = east) on a spherical Earth.
     */
    fun destination(
        from: GeoCoordinate,
        bearingDegrees: Double,
        distanceMeters: Double,
    ): GeoCoordinate {
        if (distanceMeters == 0.0) return from
        val angular = distanceMeters / EARTH_RADIUS_METERS
        val bearing = Math.toRadians(bearingDegrees)
        val lat1 = Math.toRadians(from.latitude)
        val lon1 = Math.toRadians(from.longitude)
        val lat2 = asin(
            sin(lat1) * cos(angular) + cos(lat1) * sin(angular) * cos(bearing),
        )
        val lon2 = lon1 + atan2(
            sin(bearing) * sin(angular) * cos(lat1),
            cos(angular) - sin(lat1) * sin(lat2),
        )
        return GeoCoordinate(
            latitude = Math.toDegrees(lat2).coerceIn(GeoCoordinate.MIN_LATITUDE, GeoCoordinate.MAX_LATITUDE),
            longitude = wrapLongitude(Math.toDegrees(lon2)),
        )
    }

    fun waypointIndexAt(points: List<GeoCoordinate>, distanceMeters: Double): Int {
        if (points.isEmpty()) return 0
        if (points.size == 1) return 1
        val cumulative = cumulativeDistances(points)
        val clamped = distanceMeters.coerceIn(0.0, cumulative.last())
        for (index in cumulative.indices) {
            if (clamped <= cumulative[index] + 0.01) {
                return index + 1
            }
        }
        return points.size
    }

    private fun wrapLongitude(longitude: Double): Double {
        var wrapped = longitude
        while (wrapped > 180.0) wrapped -= 360.0
        while (wrapped < -180.0) wrapped += 360.0
        return wrapped
    }
}

data class RoutePosition(
    val coordinate: GeoCoordinate,
    val bearingDegrees: Float,
    val segmentIndex: Int,
    val distanceAlongMeters: Double,
)
