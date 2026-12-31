package io.github.vkrv.pinmover.domain

import java.io.InputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element
import org.w3c.dom.Node

/**
 * Reads GPX tracks and routes. Invalid files fail with a [GpxParseException]
 * and never return a partial waypoint list.
 */
object GpxParser {
    const val MAX_POINTS = 10_000

    fun parse(xml: String): GpxParseResult = parse(xml.byteInputStream())

    fun parse(input: InputStream): GpxParseResult {
        val document = try {
            val factory = DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = true
                isIgnoringComments = true
            }
            factory.newDocumentBuilder().parse(input)
        } catch (error: Exception) {
            throw GpxParseException("This file is not valid GPX.", error)
        }
        val root = document.documentElement
            ?: throw GpxParseException("This file is not valid GPX.")
        if (localName(root) != "gpx") {
            throw GpxParseException("This file is not a GPX document.")
        }

        val tracks = collectTracks(root)
        val routes = collectRoutes(root)
        val points = when {
            tracks.isNotEmpty() -> tracks
            routes.isNotEmpty() -> routes
            else -> throw GpxParseException("No GPX track or route points were found.")
        }
        if (points.size > MAX_POINTS) {
            throw GpxParseException(
                "This file has ${points.size} points. PinMover can import up to $MAX_POINTS.",
            )
        }
        if (points.size < 2) {
            throw GpxParseException("A route needs at least two points.")
        }
        val name = firstText(root, "name")
        return GpxParseResult(name = name, waypoints = points)
    }

    private fun collectTracks(root: Element): List<GeoCoordinate> {
        val points = mutableListOf<GeoCoordinate>()
        children(root, "trk").forEach { track ->
            children(track, "trkseg").forEach { segment ->
                children(segment, "trkpt").forEach { point ->
                    points += readPoint(point)
                }
            }
        }
        return points
    }

    private fun collectRoutes(root: Element): List<GeoCoordinate> {
        val points = mutableListOf<GeoCoordinate>()
        children(root, "rte").forEach { route ->
            children(route, "rtept").forEach { point ->
                points += readPoint(point)
            }
        }
        return points
    }

    private fun readPoint(element: Element): GeoCoordinate {
        val lat = element.getAttribute("lat").toDoubleOrNull()
        val lon = element.getAttribute("lon").toDoubleOrNull()
        if (lat == null || lon == null) {
            throw GpxParseException("A GPX point is missing a latitude or longitude.")
        }
        return try {
            GeoCoordinate(lat, lon)
        } catch (error: IllegalArgumentException) {
            throw GpxParseException("A GPX point is outside the valid coordinate range.", error)
        }
    }

    private fun children(parent: Element, name: String): List<Element> {
        val matches = mutableListOf<Element>()
        val nodes = parent.childNodes
        for (index in 0 until nodes.length) {
            val node = nodes.item(index)
            if (node.nodeType == Node.ELEMENT_NODE && localName(node) == name) {
                matches += node as Element
            }
        }
        return matches
    }

    private fun firstText(root: Element, name: String): String? {
        children(root, name).firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }?.let {
            return it
        }
        children(root, "trk").forEach { track ->
            children(track, name).firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }?.let {
                return it
            }
        }
        children(root, "rte").forEach { route ->
            children(route, name).firstOrNull()?.textContent?.trim()?.takeIf { it.isNotEmpty() }?.let {
                return it
            }
        }
        return null
    }

    private fun localName(node: Node): String =
        node.localName ?: node.nodeName.substringAfter(':')
}

data class GpxParseResult(
    val name: String?,
    val waypoints: List<GeoCoordinate>,
)

class GpxParseException(
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)
