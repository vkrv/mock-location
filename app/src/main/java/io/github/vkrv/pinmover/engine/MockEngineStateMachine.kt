package io.github.vkrv.pinmover.engine

/**
 * Pure state machine for start, run, stop, and mock-app rejection.
 *
 * Illegal events leave the current status unchanged so the service can ignore
 * duplicate taps without inventing a new state.
 */
class MockEngineStateMachine(
    initial: MockEngineStatus = MockEngineStatus.Idle,
) {
    var status: MockEngineStatus = initial
        private set

    fun onEvent(event: MockEngineEvent): MockEngineStatus {
        status = reduce(status, event)
        return status
    }

    companion object {
        fun reduce(current: MockEngineStatus, event: MockEngineEvent): MockEngineStatus =
            when (event) {
                is MockEngineEvent.StartRequested -> when (current) {
                    MockEngineStatus.Idle,
                    MockEngineStatus.BlockedNotMockApp,
                    is MockEngineStatus.Failed,
                    -> MockEngineStatus.Starting(event.coordinate)
                    else -> current
                }
                is MockEngineEvent.StartSucceeded -> when (current) {
                    is MockEngineStatus.Starting -> MockEngineStatus.Running(
                        coordinate = current.coordinate,
                        fusedMockActive = event.fusedMockActive,
                    )
                    else -> current
                }
                MockEngineEvent.StartFailedNotMockApp -> when (current) {
                    is MockEngineStatus.Starting -> MockEngineStatus.BlockedNotMockApp
                    else -> current
                }
                is MockEngineEvent.StartFailed -> when (current) {
                    is MockEngineStatus.Starting -> MockEngineStatus.Failed(event.message)
                    else -> current
                }
                MockEngineEvent.StopRequested -> when (current) {
                    is MockEngineStatus.Running,
                    is MockEngineStatus.Starting,
                    -> MockEngineStatus.Stopping
                    else -> current
                }
                MockEngineEvent.StopCompleted -> when (current) {
                    MockEngineStatus.Stopping,
                    is MockEngineStatus.Running,
                    is MockEngineStatus.Starting,
                    -> MockEngineStatus.Idle
                    else -> current
                }
                MockEngineEvent.MockAppRevoked -> when (current) {
                    is MockEngineStatus.Starting,
                    is MockEngineStatus.Running,
                    MockEngineStatus.Stopping,
                    -> MockEngineStatus.BlockedNotMockApp
                    else -> current
                }
                is MockEngineEvent.FusedMockChanged -> when (current) {
                    is MockEngineStatus.Running -> current.copy(fusedMockActive = event.fusedMockActive)
                    else -> current
                }
                is MockEngineEvent.CoordinateUpdated -> when (current) {
                    is MockEngineStatus.Running -> current.copy(coordinate = event.coordinate)
                    is MockEngineStatus.Starting -> current.copy(coordinate = event.coordinate)
                    else -> current
                }
                MockEngineEvent.Reset -> when (current) {
                    MockEngineStatus.BlockedNotMockApp,
                    is MockEngineStatus.Failed,
                    MockEngineStatus.Idle,
                    -> MockEngineStatus.Idle
                    else -> current
                }
            }
    }
}
