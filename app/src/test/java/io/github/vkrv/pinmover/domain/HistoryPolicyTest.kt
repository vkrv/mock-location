package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryPolicyTest {
    private val paris = GeoCoordinate(48.858370, 2.294481)
    private val nearby = GeoCoordinate(48.8583704, 2.2944814)

    @Test
    fun consecutiveCoordinatesCollapseWhenFormattedTheSame() {
        assertTrue(HistoryPolicy.sameCoordinate(paris, nearby))
        assertEquals(HistoryPolicy.coordinateKey(paris), HistoryPolicy.coordinateKey(nearby))
    }

    @Test
    fun defaultNameUsesLabelThenCoordinate() {
        assertEquals("Eiffel Tower", HistoryPolicy.defaultName(" Eiffel Tower ", paris))
        assertEquals("48.858370, 2.294481", HistoryPolicy.defaultName("  ", paris))
        assertEquals("48.858370, 2.294481", HistoryPolicy.defaultName(null, paris))
    }

    @Test
    fun searchMatchesNameOrCoordinate() {
        val place = SavedPlace(1, "Eiffel Tower", paris, 1L, PlaceKind.Favorite)
        assertTrue(HistoryPolicy.matchesQuery(place, "eiffel"))
        assertTrue(HistoryPolicy.matchesQuery(place, "48.858370"))
        assertFalse(HistoryPolicy.matchesQuery(place, "tokyo"))
        assertEquals(listOf(place), HistoryPolicy.filter(listOf(place), "tower"))
        assertTrue(HistoryPolicy.filter(listOf(place), "tokyo").isEmpty())
    }
}
