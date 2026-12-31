package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouteGeometryTest {
    private val start = GeoCoordinate(48.8584, 2.2945)
    private val east = GeoCoordinate(48.8584, 2.3045)
    private val north = GeoCoordinate(48.8684, 2.2945)

    @Test
    fun distanceAndBearingLookRealistic() {
        val distance = RouteGeometry.distanceMeters(start, east)
        assertTrue("Eastbound hop should be hundreds of meters, was $distance", distance in 600.0..900.0)
        val bearing = RouteGeometry.bearingDegrees(start, east)
        assertEquals(90f, bearing, 3f)
        val northBearing = RouteGeometry.bearingDegrees(start, north)
        assertEquals(0f, northBearing, 3f)
    }

    @Test
    fun interpolationIsContinuousAlongTheSegment() {
        val mid = RouteGeometry.interpolate(start, east, 0.5)
        val firstHalf = RouteGeometry.distanceMeters(start, mid)
        val secondHalf = RouteGeometry.distanceMeters(mid, east)
        val total = RouteGeometry.distanceMeters(start, east)
        assertEquals(total, firstHalf + secondHalf, 1.0)
        assertEquals(start.latitude, mid.latitude, 0.0002)
        assertTrue(mid.longitude > start.longitude && mid.longitude < east.longitude)
    }

    @Test
    fun positionAtMapsDistanceOntoThePolyline() {
        val points = listOf(start, east, north)
        val firstLeg = RouteGeometry.distanceMeters(start, east)
        val atStart = RouteGeometry.positionAt(points, 0.0)
        val midFirst = RouteGeometry.positionAt(points, firstLeg / 2)
        val atCorner = RouteGeometry.positionAt(points, firstLeg)
        val total = RouteGeometry.totalDistanceMeters(points)
        val atEnd = RouteGeometry.positionAt(points, total)

        assertEquals(start.latitude, atStart.coordinate.latitude, 0.0)
        assertEquals(start.longitude, atStart.coordinate.longitude, 0.0)
        assertTrue(midFirst.coordinate.longitude > start.longitude)
        assertEquals(east.latitude, atCorner.coordinate.latitude, 0.00001)
        assertEquals(east.longitude, atCorner.coordinate.longitude, 0.00001)
        assertEquals(north.latitude, atEnd.coordinate.latitude, 0.00001)
        assertEquals(1, RouteGeometry.waypointIndexAt(points, 0.0))
        assertEquals(2, RouteGeometry.waypointIndexAt(points, firstLeg))
    }
}
