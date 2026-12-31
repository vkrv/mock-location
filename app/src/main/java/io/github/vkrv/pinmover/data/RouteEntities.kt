package io.github.vkrv.pinmover.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "routes")
data class RouteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val speedMps: Double,
    val loop: Boolean,
    val reverse: Boolean,
    val createdAtMs: Long,
    val updatedAtMs: Long,
)

@Entity(
    tableName = "route_waypoints",
    foreignKeys = [
        ForeignKey(
            entity = RouteEntity::class,
            parentColumns = ["id"],
            childColumns = ["routeId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routeId"), Index(value = ["routeId", "position"], unique = true)],
)
data class RouteWaypointEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routeId: Long,
    val position: Int,
    val latitude: Double,
    val longitude: Double,
)
