package io.github.vkrv.pinmover.domain

import org.json.JSONObject

/**
 * Maps Photon GeoJSON into place hits. Coordinates in the payload are
 * `[longitude, latitude]`.
 */
object PhotonMapper {
    fun mapFeatureCollection(json: String): List<PlaceSearchHit> {
        val root = JSONObject(json)
        val features = root.optJSONArray("features") ?: return emptyList()
        val hits = ArrayList<PlaceSearchHit>(features.length())
        for (index in 0 until features.length()) {
            val feature = features.optJSONObject(index) ?: continue
            mapFeature(feature)?.let(hits::add)
        }
        return hits
    }

    fun mapFirstHit(json: String): PlaceSearchHit? = mapFeatureCollection(json).firstOrNull()

    private fun mapFeature(feature: JSONObject): PlaceSearchHit? {
        val geometry = feature.optJSONObject("geometry") ?: return null
        val coordinates = geometry.optJSONArray("coordinates") ?: return null
        if (coordinates.length() < 2) return null
        val longitude = coordinates.optDouble(0, Double.NaN)
        val latitude = coordinates.optDouble(1, Double.NaN)
        if (!latitude.isFinite() || !longitude.isFinite()) return null
        if (latitude !in GeoCoordinate.MIN_LATITUDE..GeoCoordinate.MAX_LATITUDE) return null
        if (longitude !in GeoCoordinate.MIN_LONGITUDE..GeoCoordinate.MAX_LONGITUDE) return null
        val properties = feature.optJSONObject("properties") ?: JSONObject()
        val name = firstNonBlank(
            properties.optString("name"),
            properties.optString("street"),
            properties.optString("city"),
            properties.optString("country"),
        ) ?: CoordinateFormatter.formatPair(GeoCoordinate(latitude, longitude))
        val locality = localityLine(properties, name)
        return PlaceSearchHit(
            name = name,
            locality = locality,
            coordinate = GeoCoordinate(latitude, longitude),
        )
    }

    private fun localityLine(properties: JSONObject, name: String): String {
        val parts = listOf(
            properties.optString("housenumber").takeIf { it.isNotBlank() }?.let { number ->
                val street = properties.optString("street")
                if (street.isNotBlank()) "$number $street" else number
            },
            properties.optString("street"),
            properties.optString("city"),
            properties.optString("state"),
            properties.optString("country"),
        ).mapNotNull { value ->
            value?.trim()?.takeIf { it.isNotEmpty() && !it.equals(name, ignoreCase = true) }
        }.distinct()
        return parts.joinToString(", ")
    }

    private fun firstNonBlank(vararg values: String): String? =
        values.firstOrNull { it.isNotBlank() }?.trim()
}
