package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionRestorePolicyTest {
    private val pin = GeoCoordinate(48.8584, 2.2945)

    @Test
    fun idleLaunchCleansLeftovers() {
        val action = SessionRestorePolicy.onProcessStart(
            record = SessionRecord.IDLE,
            currentBootCount = 4,
            currentElapsedRealtime = 10_000L,
        )
        assertEquals(ProcessStartAction.CleanupLeftovers, action)
    }

    @Test
    fun liveSessionWaitsForResumeWhenBootMatches() {
        val action = SessionRestorePolicy.onProcessStart(
            record = liveRecord(),
            currentBootCount = 4,
            currentElapsedRealtime = 20_000L,
        )
        assertEquals(ProcessStartAction.AwaitResume, action)
    }

    @Test
    fun rebootInterruptsALiveSession() {
        val action = SessionRestorePolicy.onProcessStart(
            record = liveRecord(),
            currentBootCount = 5,
            currentElapsedRealtime = 1_000L,
        )
        assertEquals(
            ProcessStartAction.InterruptAndCleanup(InterruptReason.Reboot),
            action,
        )
    }

    @Test
    fun stoppingStateCleansUpInsteadOfResuming() {
        val action = SessionRestorePolicy.onProcessStart(
            record = liveRecord().copy(state = SessionState.Stopping),
            currentBootCount = 4,
            currentElapsedRealtime = 20_000L,
        )
        assertEquals(
            ProcessStartAction.InterruptAndCleanup(InterruptReason.ProcessClosed),
            action,
        )
    }

    @Test
    fun stickyRestartResumesOnlyALiveRecord() {
        assertEquals(
            StickyRestartAction.Resume,
            SessionRestorePolicy.onStickyRestart(
                record = liveRecord(),
                currentBootCount = 4,
                currentElapsedRealtime = 20_000L,
                canStartLocationForeground = true,
            ),
        )
        assertEquals(
            StickyRestartAction.CleanupAndStop,
            SessionRestorePolicy.onStickyRestart(
                record = SessionRecord.IDLE,
                currentBootCount = 4,
                currentElapsedRealtime = 20_000L,
                canStartLocationForeground = true,
            ),
        )
    }

    @Test
    fun stickyRestartDoesNotInventASessionAfterReboot() {
        assertEquals(
            StickyRestartAction.CleanupAndStop,
            SessionRestorePolicy.onStickyRestart(
                record = liveRecord(),
                currentBootCount = 9,
                currentElapsedRealtime = 500L,
                canStartLocationForeground = true,
            ),
        )
    }

    @Test
    fun visibleLaunchResumesWhenSetupIsReady() {
        assertEquals(
            VisibleLaunchAction.Resume,
            SessionRestorePolicy.onVisibleLaunch(
                record = liveRecord(),
                currentBootCount = 4,
                currentElapsedRealtime = 20_000L,
                engineAlreadyRunning = false,
                setupReady = true,
            ),
        )
    }

    @Test
    fun visibleLaunchCleansUpWhenSetupIsBlocked() {
        assertEquals(
            VisibleLaunchAction.InterruptAndCleanup(InterruptReason.ResumeFailed),
            SessionRestorePolicy.onVisibleLaunch(
                record = liveRecord(),
                currentBootCount = 4,
                currentElapsedRealtime = 20_000L,
                engineAlreadyRunning = false,
                setupReady = false,
            ),
        )
    }

    @Test
    fun elapsedRealtimeGoingBackwardsCountsAsReboot() {
        assertTrue(
            SessionRestorePolicy.rebootDetected(
                record = liveRecord(),
                currentBootCount = -1,
                currentElapsedRealtime = 1_000L,
            ),
        )
    }

    private fun liveRecord() = SessionRecord(
        state = SessionState.Running,
        mode = SessionMode.Fixed,
        coordinate = pin,
        startedAtElapsedRealtime = 10_000L,
        bootCount = 4,
    )
}
