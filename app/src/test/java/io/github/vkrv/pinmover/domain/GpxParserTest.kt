package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpxParserTest {
    @Test
    fun parsesValidTrack() {
        val result = GpxParser.parse(
            """
            <?xml version="1.0"?>
            <gpx version="1.1">
              <trk>
                <name>River walk</name>
                <trkseg>
                  <trkpt lat="48.8584" lon="2.2945"/>
                  <trkpt lat="48.8600" lon="2.2960"/>
                  <trkpt lat="48.8610" lon="2.2970"/>
                </trkseg>
              </trk>
            </gpx>
            """.trimIndent(),
        )
        assertEquals("River walk", result.name)
        assertEquals(3, result.waypoints.size)
        assertEquals(48.8584, result.waypoints.first().latitude, 0.0)
        assertEquals(2.2970, result.waypoints.last().longitude, 0.0)
    }

    @Test
    fun parsesValidRoute() {
        val result = GpxParser.parse(
            """
            <gpx>
              <rte>
                <name>Campus loop</name>
                <rtept lat="37.7749" lon="-122.4194"/>
                <rtept lat="37.7759" lon="-122.4184"/>
              </rte>
            </gpx>
            """.trimIndent(),
        )
        assertEquals("Campus loop", result.name)
        assertEquals(2, result.waypoints.size)
    }

    @Test
    fun rejectsInvalidFile() {
        val error = runCatching { GpxParser.parse("this is not gpx") }.exceptionOrNull()
        assertTrue(error is GpxParseException)
        assertTrue(error!!.message!!.isNotBlank())
    }

    @Test
    fun rejectsTooManyPoints() {
        val points = buildString {
            append("<gpx><trk><trkseg>")
            repeat(GpxParser.MAX_POINTS + 1) { index ->
                append("""<trkpt lat="10.0" lon="${index * 0.0001}"/>""")
            }
            append("</trkseg></trk></gpx>")
        }
        val error = runCatching { GpxParser.parse(points) }.exceptionOrNull()
        assertTrue(error is GpxParseException)
        assertTrue(error!!.message!!.contains("10,000") || error.message!!.contains("10000"))
    }
}
