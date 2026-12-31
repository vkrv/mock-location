package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateEntryTest {
    @Test
    fun acceptsLatitudeAndLongitudeFields() {
        val result = CoordinateEntry.validate(CoordinateEntryInput("48.8584", "2.2945"))
        val ready = result as CoordinateEntryResult.Ready
        assertEquals(48.8584, ready.coordinate.latitude, 0.0)
        assertEquals(2.2945, ready.coordinate.longitude, 0.0)
    }

    @Test
    fun pairFieldUsesStepOneParser() {
        val result = CoordinateEntry.validate(
            CoordinateEntryInput(pair = " 51.5074, -0.1278 "),
        )
        val ready = result as CoordinateEntryResult.Ready
        assertEquals(51.5074, ready.coordinate.latitude, 0.0)
        assertEquals(-0.1278, ready.coordinate.longitude, 0.0)
    }

    @Test
    fun invalidPairKeepsParserError() {
        val result = CoordinateEntry.validate(CoordinateEntryInput(pair = "north, 10"))
        val invalid = result as CoordinateEntryResult.Invalid
        assertEquals(CoordinateError.NOT_A_NUMBER, invalid.error)
        assertEquals(CoordinateEntryField.PAIR, invalid.field)
    }

    @Test
    fun searchQueryHandsOffCoordinates() {
        val parsed = CoordinateHandoff.parseQuery("48.8584, 2.2945")
        assertTrue(parsed is CoordinateParseResult.Success)
        assertEquals(null, CoordinateHandoff.parseQuery("Eiffel Tower"))
    }
}
