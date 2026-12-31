package io.github.vkrv.pinmover.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.github.vkrv.pinmover.domain.GeoCoordinate
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RoutesRepositoryTest {
    private lateinit var database: RoutesDatabase
    private lateinit var repository: RoutesRepository

    private val waypoints = listOf(
        GeoCoordinate(48.8584, 2.2945),
        GeoCoordinate(48.8600, 2.2970),
    )

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = RoutesDatabase.inMemory(context)
        repository = RoutesRepository(database.routesDao()) { 1_000L }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun saveRenameAndDeleteStayLocal() = runTest {
        val saved = repository.save("Walk", waypoints, 1.4, loop = true, reverse = false)
        assertEquals("Walk", saved.name)
        assertEquals(2, saved.waypointCount)
        assertTrue(saved.loop)

        val renamed = repository.rename(saved, "Evening walk")
        assertEquals("Evening walk", renamed?.name)

        val deleted = repository.delete(saved)
        assertNotNull(deleted)
        assertTrue(repository.routes().isEmpty())

        repository.restore(deleted!!)
        assertEquals(1, repository.routes().size)
    }
}
