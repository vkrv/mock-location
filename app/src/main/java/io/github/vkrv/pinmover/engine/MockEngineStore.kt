package io.github.vkrv.pinmover.engine

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Process-wide engine status for the UI and the foreground service.
 */
object MockEngineStore {
    private val machine = MockEngineStateMachine()
    private val mutableStatus = MutableStateFlow<MockEngineStatus>(MockEngineStatus.Idle)

    val status: StateFlow<MockEngineStatus> = mutableStatus.asStateFlow()

    @Synchronized
    fun onEvent(event: MockEngineEvent): MockEngineStatus {
        val next = machine.onEvent(event)
        mutableStatus.value = next
        return next
    }

    fun current(): MockEngineStatus = mutableStatus.value
}
