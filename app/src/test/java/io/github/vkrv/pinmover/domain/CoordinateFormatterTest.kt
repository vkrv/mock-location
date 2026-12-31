package io.github.vkrv.pinmover.domain

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class CoordinateFormatterTest {
    @Test
    fun formatsWithDecimalPointWhenDefaultLocaleUsesComma() {
        val previous = Locale.getDefault()
        Locale.setDefault(Locale.GERMANY)
        try {
            val coordinate = GeoCoordinate(37.7749, -122.4194)
            assertEquals("37.774900, -122.419400", CoordinateFormatter.formatPair(coordinate))
            assertEquals(
                "Valid coordinate: 37.774900, -122.419400",
                CoordinateFormatter.formatSuccessMessage(
                    "Valid coordinate: %1$.6f, %2$.6f",
                    coordinate,
                ),
            )
        } finally {
            Locale.setDefault(previous)
        }
    }
}
