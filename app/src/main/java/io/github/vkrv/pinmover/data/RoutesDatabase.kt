package io.github.vkrv.pinmover.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [RouteEntity::class, RouteWaypointEntity::class],
    version = RoutesDatabase.VERSION,
    exportSchema = true,
)
abstract class RoutesDatabase : RoomDatabase() {
    abstract fun routesDao(): RoutesDao

    companion object {
        const val VERSION = 1
        const val NAME = "pinmover_routes.db"

        @Volatile
        private var instance: RoutesDatabase? = null

        fun get(context: Context): RoutesDatabase {
            instance?.takeIf { it.isOpen }?.let { return it }
            return synchronized(this) {
                instance?.takeIf { it.isOpen } ?: build(context.applicationContext, NAME).also {
                    instance = it
                }
            }
        }

        fun build(context: Context, name: String): RoutesDatabase =
            Room.databaseBuilder(context.applicationContext, RoutesDatabase::class.java, name)
                .build()

        fun inMemory(context: Context): RoutesDatabase =
            Room.inMemoryDatabaseBuilder(context.applicationContext, RoutesDatabase::class.java)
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
