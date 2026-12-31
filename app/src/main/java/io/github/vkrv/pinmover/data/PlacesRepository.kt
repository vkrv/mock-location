package io.github.vkrv.pinmover.data

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.HistoryPolicy
import io.github.vkrv.pinmover.domain.PlaceKind
import io.github.vkrv.pinmover.domain.SavedPlace
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class PlacesRepository(
    private val dao: PlacesDao,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    fun observeFavorites(): Flow<List<SavedPlace>> =
        dao.observeFavorites().map { rows -> rows.map { it.toSavedPlace() } }

    fun observeHistory(): Flow<List<SavedPlace>> =
        dao.observeHistory().map { rows -> rows.map { it.toSavedPlace() } }

    suspend fun favorites(): List<SavedPlace> = dao.favorites().map { it.toSavedPlace() }

    suspend fun history(): List<SavedPlace> = dao.history().map { it.toSavedPlace() }

    suspend fun isFavorite(coordinate: GeoCoordinate): Boolean {
        val stored = storedCoordinate(coordinate)
        return dao.favoriteAt(stored.latitude, stored.longitude) != null
    }

    suspend fun saveFavorite(coordinate: GeoCoordinate, label: String?): SavedPlace {
        val stored = storedCoordinate(coordinate)
        val now = clock()
        val name = HistoryPolicy.defaultName(label, stored)
        val existing = dao.favoriteAt(stored.latitude, stored.longitude)
        val entity = if (existing == null) {
            FavoriteEntity(
                name = name,
                latitude = stored.latitude,
                longitude = stored.longitude,
                createdAtMs = now,
                updatedAtMs = now,
            )
        } else {
            existing.copy(name = name.ifBlank { existing.name }, updatedAtMs = now)
        }
        val id = if (existing == null) {
            dao.insertFavorite(entity)
        } else {
            dao.updateFavorite(entity)
            existing.id
        }
        return (dao.favoriteById(if (existing == null) id else existing.id) ?: entity.copy(id = id))
            .toSavedPlace()
    }

    suspend fun rename(place: SavedPlace, name: String): SavedPlace? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        return when (place.kind) {
            PlaceKind.Favorite -> {
                val existing = dao.favoriteById(place.id) ?: return null
                val updated = existing.copy(name = trimmed, updatedAtMs = clock())
                dao.updateFavorite(updated)
                updated.toSavedPlace()
            }
            PlaceKind.History -> {
                val existing = dao.historyById(place.id) ?: return null
                val updated = existing.copy(name = trimmed)
                dao.updateHistory(updated)
                updated.toSavedPlace()
            }
        }
    }

    suspend fun delete(place: SavedPlace): SavedPlace? {
        return when (place.kind) {
            PlaceKind.Favorite -> {
                val existing = dao.favoriteById(place.id) ?: return null
                dao.deleteFavorite(place.id)
                existing.toSavedPlace()
            }
            PlaceKind.History -> {
                val existing = dao.historyById(place.id) ?: return null
                dao.deleteHistory(place.id)
                existing.toSavedPlace()
            }
        }
    }

    suspend fun restore(place: SavedPlace): SavedPlace {
        return when (place.kind) {
            PlaceKind.Favorite -> {
                val now = clock()
                val entity = FavoriteEntity(
                    id = place.id,
                    name = place.name,
                    latitude = place.coordinate.latitude,
                    longitude = place.coordinate.longitude,
                    createdAtMs = place.timestampMs,
                    updatedAtMs = now,
                )
                dao.insertFavorite(entity)
                dao.favoriteById(place.id)?.toSavedPlace() ?: entity.toSavedPlace()
            }
            PlaceKind.History -> {
                val entity = HistoryEntity(
                    id = place.id,
                    name = place.name,
                    latitude = place.coordinate.latitude,
                    longitude = place.coordinate.longitude,
                    mockedAtMs = place.timestampMs,
                )
                dao.insertHistory(entity)
                trimHistory()
                dao.historyById(place.id)?.toSavedPlace() ?: entity.toSavedPlace()
            }
        }
    }

    suspend fun recordHistory(coordinate: GeoCoordinate, label: String?): SavedPlace {
        val stored = storedCoordinate(coordinate)
        val now = clock()
        val name = HistoryPolicy.defaultName(label, stored)
        val latest = dao.latestHistory()
        val saved = if (latest != null &&
            HistoryPolicy.sameCoordinate(
                GeoCoordinate(latest.latitude, latest.longitude),
                stored,
            )
        ) {
            val updated = latest.copy(name = name, mockedAtMs = now)
            dao.updateHistory(updated)
            updated.toSavedPlace()
        } else {
            val entity = HistoryEntity(
                name = name,
                latitude = stored.latitude,
                longitude = stored.longitude,
                mockedAtMs = now,
            )
            val id = dao.insertHistory(entity)
            entity.copy(id = id).toSavedPlace()
        }
        trimHistory()
        return saved
    }

    suspend fun clearAll() {
        dao.clearFavorites()
        dao.clearHistory()
    }

    private suspend fun trimHistory() {
        val extra = dao.historyCount() - HistoryPolicy.MAX_ENTRIES
        if (extra > 0) {
            dao.deleteOldestHistory(extra)
        }
    }

    companion object {
        fun storedCoordinate(coordinate: GeoCoordinate): GeoCoordinate {
            val formatted = io.github.vkrv.pinmover.domain.CoordinateFormatter.formatPair(coordinate)
            val parts = formatted.split(", ")
            return GeoCoordinate(parts[0].toDouble(), parts[1].toDouble())
        }
    }
}
