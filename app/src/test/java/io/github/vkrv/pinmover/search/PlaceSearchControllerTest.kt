package io.github.vkrv.pinmover.search

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.PlaceSearchClient
import io.github.vkrv.pinmover.domain.PlaceSearchHit
import io.github.vkrv.pinmover.domain.PlaceSearchOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaceSearchControllerTest {
    private val paris = PlaceSearchHit(
        name = "Paris",
        locality = "France",
        coordinate = GeoCoordinate(48.8566, 2.3522),
    )

    @Test
    fun coordinateQuerySkipsNetworkAndUsesParser() = runTest {
        val client = FakeClient()
        val controller = PlaceSearchController(client, sleeper = {})
        val outcome = controller.search("48.8584, 2.2945", bias = null, language = "en")
        val results = outcome as PlaceSearchOutcome.Results
        assertEquals(1, results.hits.size)
        assertTrue(results.hits[0].isCoordinateQuery)
        assertEquals(0, client.searchCalls)
    }

    @Test
    fun shortQueriesStayIdleWithoutCallingPhoton() = runTest {
        val client = FakeClient()
        val controller = PlaceSearchController(client, sleeper = {})
        assertEquals(PlaceSearchOutcome.Idle, controller.search("p", null, "en"))
        assertEquals(0, client.searchCalls)
    }

    @Test
    fun debounceWaitsBeforeSearching() = runTest {
        val client = FakeClient(listOf(paris))
        var slept = 0L
        val controller = PlaceSearchController(client, debounceMs = 300, sleeper = { slept = it })
        controller.search("paris", null, "en")
        assertEquals(300L, slept)
        assertEquals(1, client.searchCalls)
    }

    @Test
    fun cachesSuccessfulQueries() = runTest {
        val client = FakeClient(listOf(paris))
        val controller = PlaceSearchController(client, sleeper = {})
        controller.search("paris", null, "en", debounce = false)
        controller.search("paris", null, "en", debounce = false)
        assertEquals(1, client.searchCalls)
        assertEquals(listOf(paris), controller.cached("paris", null, "en"))
    }

    @Test
    fun networkFailureAsksForCoordinates() = runTest {
        val client = FakeClient(fail = true)
        val controller = PlaceSearchController(client, sleeper = {})
        assertEquals(
            PlaceSearchOutcome.NeedsNetwork,
            controller.search("paris", null, "en", debounce = false),
        )
    }

    private class FakeClient(
        private val hits: List<PlaceSearchHit> = emptyList(),
        private val fail: Boolean = false,
    ) : PlaceSearchClient {
        var searchCalls = 0
        override suspend fun search(
            query: String,
            bias: GeoCoordinate?,
            language: String,
        ): List<PlaceSearchHit> {
            searchCalls += 1
            if (fail) error("offline")
            return hits
        }

        override suspend fun reverse(coordinate: GeoCoordinate, language: String): PlaceSearchHit? = null
    }
}
