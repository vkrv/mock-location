package io.github.vkrv.pinmover.engine

/**
 * Steady update cadence so client apps keep receiving the mock fix.
 *
 * The first tick is immediate. Later ticks wait out the remainder of the
 * interval measured on elapsed realtime, which keeps running with the screen off.
 */
class MockUpdateSchedule(
    val intervalMs: Long = MockFixSpec.UPDATE_INTERVAL_MS,
) {
    init {
        require(intervalMs > 0L) { "Update interval must be positive" }
    }

    fun delayUntilNextMs(lastEmitElapsedMs: Long?, nowElapsedMs: Long): Long {
        if (lastEmitElapsedMs == null) return 0L
        val elapsed = nowElapsedMs - lastEmitElapsedMs
        return (intervalMs - elapsed).coerceAtLeast(0L)
    }
}
