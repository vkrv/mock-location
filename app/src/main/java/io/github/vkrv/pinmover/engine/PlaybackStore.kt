package io.github.vkrv.pinmover.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide playback snapshot for the UI. The foreground service owns the
 * [PlaybackController] and publishes here after every tick or control.
 */
object PlaybackStore {
    private val mutableState = MutableStateFlow<PlaybackSessionState?>(null)
    val state: StateFlow<PlaybackSessionState?> = mutableState.asStateFlow()

    @Volatile
    var controller: PlaybackController? = null
        private set

    @Synchronized
    fun attach(controller: PlaybackController, routeName: String, routeId: Long) {
        this.controller = controller
        publish(routeName, routeId, controller.snapshot())
    }

    @Synchronized
    fun publish(routeName: String, routeId: Long, fix: PlaybackFix) {
        mutableState.value = PlaybackSessionState(
            routeId = routeId,
            routeName = routeName,
            fix = fix,
        )
    }

    @Synchronized
    fun clear() {
        controller = null
        mutableState.value = null
    }

    fun current(): PlaybackSessionState? = mutableState.value
}

data class PlaybackSessionState(
    val routeId: Long,
    val routeName: String,
    val fix: PlaybackFix,
)
