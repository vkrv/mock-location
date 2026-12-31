package io.github.vkrv.pinmover.debug

/**
 * Debug-only launch extras used by design-QA and instrumented tests.
 * Release builds ignore these values.
 */
object DebugLaunch {
    const val EXTRA_OPEN_ROUTES = "pinmover_open_routes"
    const val EXTRA_SEED_ROUTE = "pinmover_seed_route"
    const val EXTRA_START_ROUTE = "pinmover_start_route"
    const val EXTRA_GPX_ERROR = "pinmover_gpx_error"
    const val EXTRA_PLAYBACK_PAUSED = "pinmover_playback_paused"
    const val EXTRA_PLAYBACK_RATE = "pinmover_playback_rate"

    @Volatile
    var openRoutes: Boolean = false

    @Volatile
    var seedRoute: Boolean = false

    @Volatile
    var startRoute: Boolean = false

    @Volatile
    var gpxError: String? = null

    @Volatile
    var playbackPaused: Boolean = false

    @Volatile
    var playbackRate: Double? = null

    fun clear() {
        openRoutes = false
        seedRoute = false
        startRoute = false
        gpxError = null
        playbackPaused = false
        playbackRate = null
    }
}
