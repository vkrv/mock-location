package io.github.vkrv.pinmover.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.HistoryPolicy
import io.github.vkrv.pinmover.domain.PlaceKind
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class PlacesRepositoryTest {
    private lateinit var database: PlacesDatabase
    private lateinit var repository: PlacesRepository
    private var now = 1_000L

    private val paris = GeoCoordinate(48.858370, 2.294481)
    private val tokyo = GeoCoordinate(35.681236, 139.767125)
    private val london = GeoCoordinate(51.507351, -0.127758)

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = PlacesDatabase.inMemory(context)
        repository = PlacesRepository(database.placesDao()) { now }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveRenameAndDeleteFavorite() = runTest {
        val saved = repository.saveFavorite(paris, "Eiffel Tower")
        assertEquals("Eiffel Tower", saved.name)
        assertEquals(PlaceKind.Favorite, saved.kind)
        assertTrue(repository.isFavorite(paris))

        now = 2_000L
        val renamed = repository.rename(saved, "Tour Eiffel")
        assertEquals("Tour Eiffel", renamed?.name)

        val removed = repository.delete(renamed!!)
        assertNotNull(removed)
        assertTrue(repository.favorites().isEmpty())
        assertFalse(repository.isFavorite(paris))

        val restored = repository.restore(removed!!)
        assertEquals("Tour Eiffel", restored.name)
        assertEquals(1, repository.favorites().size)
    }

    @Test
    fun historyIsNewestFirstAndCollapsesConsecutiveDuplicates() = runTest {
        repository.recordHistory(paris, "Paris")
        now = 2_000L
        repository.recordHistory(tokyo, "Tokyo")
        now = 3_000L
        repository.recordHistory(tokyo, "Tokyo Station")
        now = 4_000L
        repository.recordHistory(london, "London")

        val history = repository.history()
        assertEquals(listOf("London", "Tokyo Station", "Paris"), history.map { it.name })
        assertEquals(listOf(4_000L, 3_000L, 1_000L), history.map { it.timestampMs })
    }

    @Test
    fun historyIsCappedAtOneHundred() = runTest {
        repeat(HistoryPolicy.MAX_ENTRIES + 5) { index ->
            now = 1_000L + index
            repository.recordHistory(
                GeoCoordinate(10.0 + index * 0.01, 20.0),
                "Place $index",
            )
        }
        val history = repository.history()
        assertEquals(HistoryPolicy.MAX_ENTRIES, history.size)
        assertEquals("Place ${HistoryPolicy.MAX_ENTRIES + 4}", history.first().name)
        assertEquals("Place 5", history.last().name)
    }

    @Test
    fun renameRejectsBlankNames() = runTest {
        val saved = repository.saveFavorite(paris, "Eiffel Tower")
        assertNull(repository.rename(saved, "   "))
        assertEquals("Eiffel Tower", repository.favorites().single().name)
    }
}
