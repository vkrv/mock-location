package io.github.vkrv.pinmover.domain

data class SavedRoute(
    val id: Long,
    val name: String,
    val waypoints: List<GeoCoordinate>,
    val speedMps: Double,
    val loop: Boolean,
    val reverse: Boolean,
    val updatedAtMs: Long,
) {
    val waypointCount: Int get() = waypoints.size

    fun playbackWaypoints(): List<GeoCoordinate> =
        if (reverse) waypoints.asReversed() else waypoints
}
