package io.github.vkrv.pinmover.search

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.MapEndpoints
import io.github.vkrv.pinmover.domain.PhotonMapper
import io.github.vkrv.pinmover.domain.PlaceSearchClient
import io.github.vkrv.pinmover.domain.PlaceSearchHit
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

class PhotonPlaceSearchClient(
    private val userAgent: String,
    private val httpClient: OkHttpClient = defaultClient(),
) : PlaceSearchClient {
    override suspend fun search(
        query: String,
        bias: GeoCoordinate?,
        language: String,
    ): List<PlaceSearchHit> = withContext(Dispatchers.IO) {
        val url = MapEndpoints.photonSearchUrl(
            query = query,
            latitude = bias?.latitude,
            longitude = bias?.longitude,
            language = language,
        )
        PhotonMapper.mapFeatureCollection(get(url))
    }

    override suspend fun reverse(
        coordinate: GeoCoordinate,
        language: String,
    ): PlaceSearchHit? = withContext(Dispatchers.IO) {
        val url = MapEndpoints.photonReverseUrl(
            latitude = coordinate.latitude,
            longitude = coordinate.longitude,
            language = language,
        )
        PhotonMapper.mapFirstHit(get(url))
    }

    private fun get(url: String): String {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", userAgent)
            .header("Accept", "application/json")
            .get()
            .build()
        httpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("Photon HTTP ${response.code}")
            }
            return response.body?.string().orEmpty().ifBlank {
                throw IOException("Photon returned an empty body")
            }
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .build()
    }
}
