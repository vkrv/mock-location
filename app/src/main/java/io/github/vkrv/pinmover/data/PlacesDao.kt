package io.github.vkrv.pinmover.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlacesDao {
    @Query("SELECT * FROM favorites ORDER BY updatedAtMs DESC, id DESC")
    fun observeFavorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites ORDER BY updatedAtMs DESC, id DESC")
    suspend fun favorites(): List<FavoriteEntity>

    @Query("SELECT * FROM favorites WHERE id = :id")
    suspend fun favoriteById(id: Long): FavoriteEntity?

    @Query("SELECT * FROM favorites WHERE latitude = :latitude AND longitude = :longitude LIMIT 1")
    suspend fun favoriteAt(latitude: Double, longitude: Double): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFavorite(entity: FavoriteEntity): Long

    @Update
    suspend fun updateFavorite(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE id = :id")
    suspend fun deleteFavorite(id: Long)

    @Query("SELECT * FROM history ORDER BY mockedAtMs DESC, id DESC")
    fun observeHistory(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history ORDER BY mockedAtMs DESC, id DESC")
    suspend fun history(): List<HistoryEntity>

    @Query("SELECT * FROM history WHERE id = :id")
    suspend fun historyById(id: Long): HistoryEntity?

    @Query("SELECT * FROM history ORDER BY mockedAtMs DESC, id DESC LIMIT 1")
    suspend fun latestHistory(): HistoryEntity?

    @Insert
    suspend fun insertHistory(entity: HistoryEntity): Long

    @Update
    suspend fun updateHistory(entity: HistoryEntity)

    @Query("DELETE FROM history WHERE id = :id")
    suspend fun deleteHistory(id: Long)

    @Query("SELECT COUNT(*) FROM history")
    suspend fun historyCount(): Int

    @Query(
        """
        DELETE FROM history WHERE id IN (
            SELECT id FROM history ORDER BY mockedAtMs ASC, id ASC LIMIT :count
        )
        """,
    )
    suspend fun deleteOldestHistory(count: Int)

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()

    @Query("DELETE FROM history")
    suspend fun clearHistory()
}
