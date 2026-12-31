package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Test

class MockEngineStateMachineTest {
    private val paris = GeoCoordinate(48.8584, 2.2945)

    @Test
    fun startMovesIdleToStartingThenRunning() {
        val machine = MockEngineStateMachine()
        assertEquals(MockEngineStatus.Starting(paris), machine.onEvent(MockEngineEvent.StartRequested(paris)))
        assertEquals(
            MockEngineStatus.Running(paris, fusedMockActive = true),
            machine.onEvent(MockEngineEvent.StartSucceeded(fusedMockActive = true)),
        )
    }

    @Test
    fun securityFailureMovesStartingToBlocked() {
        val machine = MockEngineStateMachine()
        machine.onEvent(MockEngineEvent.StartRequested(paris))
        assertEquals(
            MockEngineStatus.BlockedNotMockApp,
            machine.onEvent(MockEngineEvent.StartFailedNotMockApp),
        )
    }

    @Test
    fun stopMovesRunningThroughStoppingToIdle() {
        val machine = runningMachine()
        assertEquals(MockEngineStatus.Stopping, machine.onEvent(MockEngineEvent.StopRequested))
        assertEquals(MockEngineStatus.Idle, machine.onEvent(MockEngineEvent.StopCompleted))
    }

    @Test
    fun startIsIgnoredWhileRunning() {
        val machine = runningMachine()
        val other = GeoCoordinate(0.0, 0.0)
        assertEquals(
            MockEngineStatus.Running(paris, fusedMockActive = false),
            machine.onEvent(MockEngineEvent.StartRequested(other)),
        )
    }

    @Test
    fun stopIsIgnoredWhileIdle() {
        val machine = MockEngineStateMachine()
        assertEquals(MockEngineStatus.Idle, machine.onEvent(MockEngineEvent.StopRequested))
        assertEquals(MockEngineStatus.Idle, machine.onEvent(MockEngineEvent.StopCompleted))
    }

    @Test
    fun blockedStateCanStartAgain() {
        val machine = MockEngineStateMachine()
        machine.onEvent(MockEngineEvent.StartRequested(paris))
        machine.onEvent(MockEngineEvent.StartFailedNotMockApp)
        assertEquals(MockEngineStatus.Starting(paris), machine.onEvent(MockEngineEvent.StartRequested(paris)))
    }

    @Test
    fun resetClearsBlockedAndFailedStates() {
        val blocked = MockEngineStateMachine()
        blocked.onEvent(MockEngineEvent.StartRequested(paris))
        blocked.onEvent(MockEngineEvent.StartFailedNotMockApp)
        assertEquals(MockEngineStatus.Idle, blocked.onEvent(MockEngineEvent.Reset))

        val failed = MockEngineStateMachine()
        failed.onEvent(MockEngineEvent.StartRequested(paris))
        failed.onEvent(MockEngineEvent.StartFailed("providers unavailable"))
        assertEquals(MockEngineStatus.Idle, failed.onEvent(MockEngineEvent.Reset))
    }

    @Test
    fun mockAppRevokedWhileRunningBecomesBlocked() {
        val machine = runningMachine()
        assertEquals(
            MockEngineStatus.BlockedNotMockApp,
            machine.onEvent(MockEngineEvent.MockAppRevoked),
        )
    }

    @Test
    fun fusedFailureWhileRunningMarksDegradedWithoutStopping() {
        val machine = MockEngineStateMachine(
            MockEngineStatus.Running(paris, fusedMockActive = true),
        )
        assertEquals(
            MockEngineStatus.Running(paris, fusedMockActive = false),
            machine.onEvent(MockEngineEvent.FusedMockChanged(fusedMockActive = false)),
        )
        assertEquals(
            MockEngineStatus.Running(paris, fusedMockActive = true),
            machine.onEvent(MockEngineEvent.FusedMockChanged(fusedMockActive = true)),
        )
    }

    @Test
    fun genericStartFailureIsRecorded() {
        val machine = MockEngineStateMachine()
        machine.onEvent(MockEngineEvent.StartRequested(paris))
        assertEquals(
            MockEngineStatus.Failed("location disabled"),
            machine.onEvent(MockEngineEvent.StartFailed("location disabled")),
        )
    }

    private fun runningMachine(): MockEngineStateMachine {
        val machine = MockEngineStateMachine()
        machine.onEvent(MockEngineEvent.StartRequested(paris))
        machine.onEvent(MockEngineEvent.StartSucceeded(fusedMockActive = false))
        return machine
    }
}
