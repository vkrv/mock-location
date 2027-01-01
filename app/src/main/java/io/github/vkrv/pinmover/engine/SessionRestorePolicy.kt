package io.github.vkrv.pinmover.engine

/**
 * Pure restore decisions for process start, sticky service restart, and a
 * visible launch. A sticky restart never invents a session.
 */
object SessionRestorePolicy {
    fun onProcessStart(
        record: SessionRecord,
        currentBootCount: Int,
        currentElapsedRealtime: Long,
    ): ProcessStartAction {
        if (record.interrupted && !record.isLive) {
            return ProcessStartAction.CleanupLeftovers
        }
        if (!record.isLive && record.state != SessionState.Stopping) {
            return ProcessStartAction.CleanupLeftovers
        }
        if (record.state == SessionState.Stopping) {
            return ProcessStartAction.InterruptAndCleanup(InterruptReason.ProcessClosed)
        }
        if (rebootDetected(record, currentBootCount, currentElapsedRealtime)) {
            return ProcessStartAction.InterruptAndCleanup(InterruptReason.Reboot)
        }
        return ProcessStartAction.AwaitResume
    }

    fun onStickyRestart(
        record: SessionRecord,
        currentBootCount: Int,
        currentElapsedRealtime: Long,
        canStartLocationForeground: Boolean,
    ): StickyRestartAction {
        if (!record.isLive) {
            return StickyRestartAction.CleanupAndStop
        }
        if (rebootDetected(record, currentBootCount, currentElapsedRealtime)) {
            return StickyRestartAction.CleanupAndStop
        }
        if (!canStartLocationForeground) {
            return StickyRestartAction.CleanupAndStop
        }
        return StickyRestartAction.Resume
    }

    fun onVisibleLaunch(
        record: SessionRecord,
        currentBootCount: Int,
        currentElapsedRealtime: Long,
        engineAlreadyRunning: Boolean,
        setupReady: Boolean,
    ): VisibleLaunchAction {
        if (engineAlreadyRunning) {
            return VisibleLaunchAction.AlreadyRunning
        }
        if (record.interrupted) {
            return VisibleLaunchAction.ShowInterrupted
        }
        if (!record.isLive) {
            return VisibleLaunchAction.Idle
        }
        if (rebootDetected(record, currentBootCount, currentElapsedRealtime)) {
            return VisibleLaunchAction.InterruptAndCleanup(InterruptReason.Reboot)
        }
        if (!setupReady) {
            return VisibleLaunchAction.InterruptAndCleanup(InterruptReason.ResumeFailed)
        }
        return VisibleLaunchAction.Resume
    }

    fun rebootDetected(
        record: SessionRecord,
        currentBootCount: Int,
        currentElapsedRealtime: Long,
    ): Boolean {
        if (record.bootCount >= 0 && currentBootCount >= 0 && record.bootCount != currentBootCount) {
            return true
        }
        // elapsedRealtime resets at boot. A live session cannot have started
        // in the future of the current clock unless the device rebooted.
        return record.startedAtElapsedRealtime > 0L &&
            currentElapsedRealtime + REBOOT_ELAPSED_SLACK_MS < record.startedAtElapsedRealtime
    }

    private const val REBOOT_ELAPSED_SLACK_MS = 5_000L
}

sealed interface ProcessStartAction {
    data object CleanupLeftovers : ProcessStartAction
    data object AwaitResume : ProcessStartAction
    data class InterruptAndCleanup(val reason: InterruptReason) : ProcessStartAction
}

sealed interface StickyRestartAction {
    data object Resume : StickyRestartAction
    data object CleanupAndStop : StickyRestartAction
}

sealed interface VisibleLaunchAction {
    data object AlreadyRunning : VisibleLaunchAction
    data object Idle : VisibleLaunchAction
    data object Resume : VisibleLaunchAction
    data object ShowInterrupted : VisibleLaunchAction
    data class InterruptAndCleanup(val reason: InterruptReason) : VisibleLaunchAction
}
