package io.github.vkrv.pinmover.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [FavoriteEntity::class, HistoryEntity::class],
    version = PlacesDatabase.VERSION,
    exportSchema = true,
)
abstract class PlacesDatabase : RoomDatabase() {
    abstract fun placesDao(): PlacesDao

    companion object {
        const val VERSION = 1
        const val NAME = "pinmover_places.db"

        @Volatile
        private var instance: PlacesDatabase? = null

        fun get(context: Context): PlacesDatabase {
            instance?.takeIf { it.isOpen }?.let { return it }
            return synchronized(this) {
                instance?.takeIf { it.isOpen } ?: build(context.applicationContext, NAME).also {
                    instance = it
                }
            }
        }

        fun build(context: Context, name: String): PlacesDatabase =
            Room.databaseBuilder(context.applicationContext, PlacesDatabase::class.java, name)
                .build()

        fun inMemory(context: Context): PlacesDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, PlacesDatabase::class.java)
                .allowMainThreadQueries()
                .build()

        fun closeAndClear() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
