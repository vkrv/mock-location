package io.github.vkrv.pinmover.domain

/**
 * A WGS84 geographic coordinate.
 *
 * Latitude is in [-90, 90] and longitude is in [-180, 180].
 */
data class GeoCoordinate(
    val latitude: Double,
    val longitude: Double,
) {
    init {
        require(latitude in MIN_LATITUDE..MAX_LATITUDE) {
            "Latitude must be between $MIN_LATITUDE and $MAX_LATITUDE"
        }
        require(longitude in MIN_LONGITUDE..MAX_LONGITUDE) {
            "Longitude must be between $MIN_LONGITUDE and $MAX_LONGITUDE"
        }
        require(latitude.isFinite() && longitude.isFinite()) {
            "Coordinates must be finite numbers"
        }
    }

    companion object {
        const val MIN_LATITUDE = -90.0
        const val MAX_LATITUDE = 90.0
        const val MIN_LONGITUDE = -180.0
        const val MAX_LONGITUDE = 180.0
    }
}
