package io.github.vkrv.pinmover.search

import io.github.vkrv.pinmover.domain.CoordinateHandoff
import io.github.vkrv.pinmover.domain.CoordinateParseResult
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.PlaceSearchClient
import io.github.vkrv.pinmover.domain.PlaceSearchHit
import io.github.vkrv.pinmover.domain.PlaceSearchOutcome
import kotlinx.coroutines.delay

/**
 * Debounced, cached Photon search with a local coordinate-parser handoff.
 * Successful network queries stay in memory for the process lifetime.
 */
class PlaceSearchController(
    private val client: PlaceSearchClient,
    private val debounceMs: Long = DEBOUNCE_MS,
    private val minChars: Int = MIN_CHARS,
    private val sleeper: suspend (Long) -> Unit = { delay(it) },
) {
    private val cache = LinkedHashMap<String, List<PlaceSearchHit>>(16, 0.75f, true)

    suspend fun search(
        query: String,
        bias: GeoCoordinate?,
        language: String,
        debounce: Boolean = true,
    ): PlaceSearchOutcome {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return PlaceSearchOutcome.Idle

        CoordinateHandoff.parseQuery(trimmed)?.let { parsed ->
            return when (parsed) {
                is CoordinateParseResult.Success -> PlaceSearchOutcome.Results(
                    listOf(CoordinateHandoff.coordinateHit(parsed.coordinate)),
                )
                is CoordinateParseResult.Failure -> PlaceSearchOutcome.Empty
            }
        }

        if (trimmed.length < minChars) return PlaceSearchOutcome.Idle
        if (debounce) sleeper(debounceMs)

        cache[cacheKey(trimmed, bias, language)]?.let { cached ->
            return if (cached.isEmpty()) PlaceSearchOutcome.Empty else PlaceSearchOutcome.Results(cached)
        }

        return try {
            val hits = client.search(trimmed, bias, language)
            cache[cacheKey(trimmed, bias, language)] = hits
            if (hits.isEmpty()) PlaceSearchOutcome.Empty else PlaceSearchOutcome.Results(hits)
        } catch (_: Exception) {
            PlaceSearchOutcome.NeedsNetwork
        }
    }

    fun cached(query: String, bias: GeoCoordinate?, language: String): List<PlaceSearchHit>? =
        cache[cacheKey(query.trim(), bias, language)]

    fun clearCache() {
        cache.clear()
    }

    private fun cacheKey(query: String, bias: GeoCoordinate?, language: String): String {
        val lat = bias?.latitude?.let { "%.3f".format(java.util.Locale.US, it) } ?: "-"
        val lon = bias?.longitude?.let { "%.3f".format(java.util.Locale.US, it) } ?: "-"
        return "${query.lowercase()}|$language|$lat|$lon"
    }

    companion object {
        const val DEBOUNCE_MS = 300L
        const val MIN_CHARS = 2
    }
}
