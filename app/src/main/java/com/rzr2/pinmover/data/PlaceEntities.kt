package com.rzr2.pinmover.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.rzr2.pinmover.domain.GeoCoordinate
import com.rzr2.pinmover.domain.PlaceKind
import com.rzr2.pinmover.domain.SavedPlace

@Entity(
    tableName = "favorites",
    indices = [Index(value = ["latitude", "longitude"], unique = true)],
)
data class FavoriteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val createdAtMs: Long,
    val updatedAtMs: Long,
) {
    fun toSavedPlace(): SavedPlace = SavedPlace(
        id = id,
        name = name,
        coordinate = GeoCoordinate(latitude, longitude),
        timestampMs = updatedAtMs,
        kind = PlaceKind.Favorite,
    )
}

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val mockedAtMs: Long,
) {
    fun toSavedPlace(): SavedPlace = SavedPlace(
        id = id,
        name = name,
        coordinate = GeoCoordinate(latitude, longitude),
        timestampMs = mockedAtMs,
        kind = PlaceKind.History,
    )
}
