package io.github.vkrv.pinmover.engine

/**
 * Documented cleanup order. The real location returns only after ticks stop,
 * fused mock mode is disabled, test providers are removed, the wake lock is
 * released, and the persisted session is cleared.
 */
object SessionCleanupOrder {
    val STEPS: List<CleanupStep> = listOf(
        CleanupStep.StopTicks,
        CleanupStep.DisableFusedMock,
        CleanupStep.RemoveTestProviders,
        CleanupStep.ReleaseWakeLock,
        CleanupStep.ClearSession,
    )
}

enum class CleanupStep {
    StopTicks,
    DisableFusedMock,
    RemoveTestProviders,
    ReleaseWakeLock,
    ClearSession,
}
