package io.github.vkrv.pinmover.domain

enum class PlaceKind {
    Favorite,
    History,
}

data class SavedPlace(
    val id: Long,
    val name: String,
    val coordinate: GeoCoordinate,
    val timestampMs: Long,
    val kind: PlaceKind,
)
