package io.github.vkrv.pinmover.data

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.RouteSpeed
import io.github.vkrv.pinmover.domain.SavedRoute
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RoutesRepository(
    private val dao: RoutesDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun observeRoutes(): Flow<List<SavedRoute>> =
        dao.observeRoutes().map { rows ->
            rows.mapNotNull { entity -> load(entity) }
        }

    suspend fun routes(): List<SavedRoute> = dao.routes().mapNotNull { load(it) }

    suspend fun route(id: Long): SavedRoute? = dao.routeById(id)?.let { load(it) }

    suspend fun save(
        name: String,
        waypoints: List<GeoCoordinate>,
        speedMps: Double,
        loop: Boolean,
        reverse: Boolean,
        id: Long = 0L,
    ): SavedRoute {
        require(waypoints.size >= 2) { "A route needs at least two waypoints" }
        val now = clock()
        val existing = if (id != 0L) dao.routeById(id) else null
        val entity = RouteEntity(
            id = existing?.id ?: 0L,
            name = name.trim().ifBlank { defaultName(waypoints) },
            speedMps = RouteSpeed.clamp(speedMps),
            loop = loop,
            reverse = reverse,
            createdAtMs = existing?.createdAtMs ?: now,
            updatedAtMs = now,
        )
        val savedId = dao.replaceRoute(
            entity,
            waypoints.mapIndexed { index, coordinate ->
                RouteWaypointEntity(
                    routeId = entity.id,
                    position = index,
                    latitude = coordinate.latitude,
                    longitude = coordinate.longitude,
                )
            },
        )
        return route(savedId) ?: error("Saved route $savedId was not readable")
    }

    suspend fun rename(route: SavedRoute, name: String): SavedRoute? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val existing = dao.routeById(route.id) ?: return null
        dao.updateRoute(existing.copy(name = trimmed, updatedAtMs = clock()))
        return route(route.id)
    }

    suspend fun delete(route: SavedRoute): SavedRoute? {
        val existing = route(route.id) ?: return null
        dao.deleteRoute(route.id)
        return existing
    }

    suspend fun restore(route: SavedRoute): SavedRoute =
        save(
            name = route.name,
            waypoints = route.waypoints,
            speedMps = route.speedMps,
            loop = route.loop,
            reverse = route.reverse,
            id = route.id,
        )

    suspend fun clearAll() {
        dao.clearRoutes()
    }

    private suspend fun load(entity: RouteEntity): SavedRoute? {
        val waypoints = dao.waypoints(entity.id).map { GeoCoordinate(it.latitude, it.longitude) }
        if (waypoints.size < 2) return null
        return SavedRoute(
            id = entity.id,
            name = entity.name,
            waypoints = waypoints,
            speedMps = entity.speedMps,
            loop = entity.loop,
            reverse = entity.reverse,
            updatedAtMs = entity.updatedAtMs,
        )
    }

    companion object {
        fun defaultName(waypoints: List<GeoCoordinate>): String {
            val start = waypoints.first()
            return "Route · %.4f, %.4f".format(start.latitude, start.longitude)
        }
    }
}
