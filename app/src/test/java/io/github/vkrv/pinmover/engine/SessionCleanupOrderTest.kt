package io.github.vkrv.pinmover.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class SessionCleanupOrderTest {
    @Test
    fun cleanupStopsTicksBeforeProvidersAndClearsTheSessionLast() {
        assertEquals(
            listOf(
                CleanupStep.StopTicks,
                CleanupStep.DisableFusedMock,
                CleanupStep.RemoveTestProviders,
                CleanupStep.ReleaseWakeLock,
                CleanupStep.ClearSession,
            ),
            SessionCleanupOrder.STEPS,
        )
    }
}
