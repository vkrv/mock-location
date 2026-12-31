package io.github.vkrv.pinmover.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RoutesDao {
    @Query("SELECT * FROM routes ORDER BY updatedAtMs DESC")
    fun observeRoutes(): Flow<List<RouteEntity>>

    @Query("SELECT * FROM routes ORDER BY updatedAtMs DESC")
    suspend fun routes(): List<RouteEntity>

    @Query("SELECT * FROM routes WHERE id = :id")
    suspend fun routeById(id: Long): RouteEntity?

    @Query("SELECT * FROM route_waypoints WHERE routeId = :routeId ORDER BY position ASC")
    suspend fun waypoints(routeId: Long): List<RouteWaypointEntity>

    @Insert
    suspend fun insertRoute(route: RouteEntity): Long

    @Update
    suspend fun updateRoute(route: RouteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWaypoints(waypoints: List<RouteWaypointEntity>)

    @Query("DELETE FROM route_waypoints WHERE routeId = :routeId")
    suspend fun deleteWaypoints(routeId: Long)

    @Query("DELETE FROM routes WHERE id = :id")
    suspend fun deleteRoute(id: Long)

    @Query("DELETE FROM routes")
    suspend fun clearRoutes()

    @Transaction
    suspend fun replaceRoute(
        route: RouteEntity,
        waypoints: List<RouteWaypointEntity>,
    ): Long {
        val id = if (route.id == 0L) {
            insertRoute(route)
        } else {
            updateRoute(route)
            deleteWaypoints(route.id)
            route.id
        }
        insertWaypoints(waypoints.map { it.copy(id = 0, routeId = id) })
        return id
    }
}
