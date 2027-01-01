package io.github.vkrv.pinmover.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide joystick snapshot. The foreground service owns the
 * [JoystickController] and publishes here after every tick or pad event.
 */
object JoystickStore {
    private val mutableState = MutableStateFlow<JoystickSessionState?>(null)
    val state: StateFlow<JoystickSessionState?> = mutableState.asStateFlow()

    @Synchronized
    fun publish(fix: JoystickFix, routePausedForJoystick: Boolean) {
        mutableState.value = JoystickSessionState(
            fix = fix,
            routePausedForJoystick = routePausedForJoystick,
        )
    }

    @Synchronized
    fun clear() {
        mutableState.value = null
    }

    fun current(): JoystickSessionState? = mutableState.value
}

data class JoystickSessionState(
    val fix: JoystickFix,
    val routePausedForJoystick: Boolean,
)
