package io.github.vkrv.pinmover.engine

/**
 * Maps a playback session onto the floating widget. The overlay, notification
 * restore action, and unit tests all share this mapping.
 */
object PlaybackWidgetMapper {
    fun map(
        session: PlaybackSessionState?,
        overlayGranted: Boolean,
        settingEnabled: Boolean,
        widgetClosed: Boolean,
        collapsed: Boolean,
        joystickActive: Boolean,
    ): PlaybackWidgetUiState {
        if (session == null || !overlayGranted || !settingEnabled || widgetClosed) {
            return PlaybackWidgetUiState.hidden()
        }
        val fix = session.fix
        val takeover = joystickActive
        val paused = fix.paused || takeover
        return PlaybackWidgetUiState(
            visible = true,
            collapsed = collapsed,
            paused = paused,
            playing = fix.playing && !paused,
            rate = fix.rate,
            progress = fix.progress,
            remainingMeters = fix.distanceRemainingMeters,
            joystickTakeover = takeover,
            showResumeRoute = takeover,
            puckShowsPauseGlyph = !paused,
            showRateLabel = fix.rate != 1.0,
            routeName = session.routeName,
        )
    }
}

data class PlaybackWidgetUiState(
    val visible: Boolean,
    val collapsed: Boolean,
    val paused: Boolean,
    val playing: Boolean,
    val rate: Double,
    val progress: Float,
    val remainingMeters: Double,
    val joystickTakeover: Boolean,
    val showResumeRoute: Boolean,
    val puckShowsPauseGlyph: Boolean,
    val showRateLabel: Boolean,
    val routeName: String,
) {
    companion object {
        fun hidden() = PlaybackWidgetUiState(
            visible = false,
            collapsed = false,
            paused = false,
            playing = false,
            rate = 1.0,
            progress = 0f,
            remainingMeters = 0.0,
            joystickTakeover = false,
            showResumeRoute = false,
            puckShowsPauseGlyph = false,
            showRateLabel = false,
            routeName = "",
        )
    }
}
