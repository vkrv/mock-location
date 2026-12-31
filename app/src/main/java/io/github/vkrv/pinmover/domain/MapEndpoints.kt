package io.github.vkrv.pinmover.domain

/**
 * Switchable map and search endpoints. Defaults are the public OpenFreeMap
 * styles and Photon. Tests and debug launches can point these at a fake host
 * without changing the UI.
 */
object MapEndpoints {
    const val DEFAULT_STYLE_LIGHT = "https://tiles.openfreemap.org/styles/liberty"
    const val DEFAULT_STYLE_DARK = "https://tiles.openfreemap.org/styles/dark"
    const val DEFAULT_PHOTON_BASE = "https://photon.komoot.io"

    @Volatile
    var styleLightUrl: String = DEFAULT_STYLE_LIGHT
        private set

    @Volatile
    var styleDarkUrl: String = DEFAULT_STYLE_DARK
        private set

    @Volatile
    var photonBaseUrl: String = DEFAULT_PHOTON_BASE
        private set

    fun styleUrl(darkTheme: Boolean): String = if (darkTheme) styleDarkUrl else styleLightUrl

    fun photonSearchUrl(
        query: String,
        latitude: Double?,
        longitude: Double?,
        language: String,
        limit: Int = 8,
    ): String {
        val encodedQuery = java.net.URLEncoder.encode(query, Charsets.UTF_8.name())
        val encodedLang = java.net.URLEncoder.encode(language, Charsets.UTF_8.name())
        return buildString {
            append(photonBaseUrl.trimEnd('/'))
            append("/api/?q=")
            append(encodedQuery)
            append("&limit=")
            append(limit)
            append("&lang=")
            append(encodedLang)
            if (latitude != null && longitude != null) {
                append("&lat=")
                append(latitude)
                append("&lon=")
                append(longitude)
            }
        }
    }

    fun photonReverseUrl(latitude: Double, longitude: Double, language: String): String {
        val encodedLang = java.net.URLEncoder.encode(language, Charsets.UTF_8.name())
        return buildString {
            append(photonBaseUrl.trimEnd('/'))
            append("/reverse?lat=")
            append(latitude)
            append("&lon=")
            append(longitude)
            append("&lang=")
            append(encodedLang)
        }
    }

    fun override(
        styleLightUrl: String? = null,
        styleDarkUrl: String? = null,
        photonBaseUrl: String? = null,
    ) {
        styleLightUrl?.takeIf { it.isNotBlank() }?.let { this.styleLightUrl = it }
        styleDarkUrl?.takeIf { it.isNotBlank() }?.let { this.styleDarkUrl = it }
        photonBaseUrl?.takeIf { it.isNotBlank() }?.let { this.photonBaseUrl = it.trimEnd('/') }
    }

    fun reset() {
        styleLightUrl = DEFAULT_STYLE_LIGHT
        styleDarkUrl = DEFAULT_STYLE_DARK
        photonBaseUrl = DEFAULT_PHOTON_BASE
    }
}
