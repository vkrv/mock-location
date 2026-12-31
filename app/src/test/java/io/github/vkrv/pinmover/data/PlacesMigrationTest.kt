package io.github.vkrv.pinmover.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import io.github.vkrv.pinmover.domain.GeoCoordinate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlacesMigrationTest {
    @Test
    fun versionOneOpensWithoutDestructiveFallbackAndKeepsRows() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "pinmover-places-migration.db"
        context.deleteDatabase(name)

        val first = Room.databaseBuilder(context, PlacesDatabase::class.java, name)
            .addMigrations(*PlacesMigrations.ALL)
            .build()
        val repository = PlacesRepository(first.placesDao()) { 5_000L }
        repository.saveFavorite(GeoCoordinate(48.858370, 2.294481), "Eiffel Tower")
        repository.recordHistory(GeoCoordinate(35.681236, 139.767125), "Tokyo")
        first.close()

        val reopened = Room.databaseBuilder(context, PlacesDatabase::class.java, name)
            .addMigrations(*PlacesMigrations.ALL)
            .build()
        val restored = PlacesRepository(reopened.placesDao())
        assertEquals("Eiffel Tower", restored.favorites().single().name)
        assertEquals("Tokyo", restored.history().single().name)
        reopened.close()
        context.deleteDatabase(name)
    }

    @Test
    fun closeAndClearReopensTheSingletonAndKeepsRows() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.deleteDatabase(PlacesDatabase.NAME)
        PlacesDatabase.closeAndClear()

        val first = PlacesDatabase.get(context)
        PlacesRepository(first.placesDao()) { 7_000L }
            .saveFavorite(GeoCoordinate(48.858370, 2.294481), "Eiffel Tower")
        PlacesDatabase.closeAndClear()

        val reopened = PlacesDatabase.get(context)
        assertEquals(
            "Eiffel Tower",
            PlacesRepository(reopened.placesDao()).favorites().single().name,
        )
        PlacesDatabase.closeAndClear()
        context.deleteDatabase(PlacesDatabase.NAME)
    }

    @Test
    fun futureSchemaBumpsMustRegisterAMigrationPath() {
        assertEquals(1, PlacesDatabase.VERSION)
        assertTrue(PlacesMigrations.coversUpgrade(1, PlacesDatabase.VERSION))
        assertFalse(
            "Version 1 is the first schema, so destructive fallback stays off",
            PlacesMigrations.ALL.any { it.startVersion == 0 },
        )
    }
}
