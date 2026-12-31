package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotonMapperTest {
    @Test
    fun mapsGeoJsonLongitudeLatitudeAndLocality() {
        val json = """
            {
              "type": "FeatureCollection",
              "features": [
                {
                  "type": "Feature",
                  "geometry": { "type": "Point", "coordinates": [2.294481, 48.858370] },
                  "properties": {
                    "name": "Eiffel Tower",
                    "city": "Paris",
                    "country": "France"
                  }
                }
              ]
            }
        """.trimIndent()
        val hits = PhotonMapper.mapFeatureCollection(json)
        assertEquals(1, hits.size)
        assertEquals("Eiffel Tower", hits[0].name)
        assertEquals("Paris, France", hits[0].locality)
        assertEquals(48.858370, hits[0].coordinate.latitude, 0.0)
        assertEquals(2.294481, hits[0].coordinate.longitude, 0.0)
    }

    @Test
    fun skipsFeaturesWithoutCoordinates() {
        val json = """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{"name":"Nowhere"}}]}"""
        assertTrue(PhotonMapper.mapFeatureCollection(json).isEmpty())
    }
}
