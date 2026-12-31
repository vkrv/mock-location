package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateParserTest {
    @Test
    fun parsesValidDecimalDegrees() {
        val result = CoordinateParser.parse("37.7749", "-122.4194")
        val success = result as CoordinateParseResult.Success
        assertEquals(37.7749, success.coordinate.latitude, 0.0)
        assertEquals(-122.4194, success.coordinate.longitude, 0.0)
    }

    @Test
    fun trimsWhitespaceAndAcceptsLeadingPlus() {
        val result = CoordinateParser.parse("  +12.5  ", "  0 ")
        val success = result as CoordinateParseResult.Success
        assertEquals(12.5, success.coordinate.latitude, 0.0)
        assertEquals(0.0, success.coordinate.longitude, 0.0)
    }

    @Test
    fun acceptsBoundaryValues() {
        assertTrue(CoordinateParser.parse("-90", "-180") is CoordinateParseResult.Success)
        assertTrue(CoordinateParser.parse("90", "180") is CoordinateParseResult.Success)
    }

    @Test
    fun rejectsEmptyInput() {
        val result = CoordinateParser.parse(" ", "10")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.EMPTY),
            result,
        )
    }

    @Test
    fun rejectsNonNumericInput() {
        val result = CoordinateParser.parse("north", "10")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.NOT_A_NUMBER),
            result,
        )
    }

    @Test
    fun rejectsDecimalComma() {
        val result = CoordinateParser.parse("37,7749", "-122.4194")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.NOT_A_NUMBER),
            result,
        )
    }

    @Test
    fun rejectsLatitudeOutOfRange() {
        val result = CoordinateParser.parse("90.0001", "0")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.LATITUDE_OUT_OF_RANGE),
            result,
        )
    }

    @Test
    fun rejectsLongitudeOutOfRange() {
        val result = CoordinateParser.parse("0", "-180.1")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.LONGITUDE_OUT_OF_RANGE),
            result,
        )
    }

    @Test
    fun rejectsNonFiniteNumbers() {
        val result = CoordinateParser.parse("NaN", "0")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.NOT_A_NUMBER),
            result,
        )
    }

    @Test
    fun parsesCommaSeparatedPair() {
        val result = CoordinateParser.parsePair(" 51.5074, -0.1278 ")
        val success = result as CoordinateParseResult.Success
        assertEquals(51.5074, success.coordinate.latitude, 0.0)
        assertEquals(-0.1278, success.coordinate.longitude, 0.0)
    }

    @Test
    fun rejectsMalformedPair() {
        val result = CoordinateParser.parsePair("51.5074")
        assertEquals(
            CoordinateParseResult.Failure(CoordinateError.NOT_A_NUMBER),
            result,
        )
    }
}
