package io.github.vkrv.pinmover.engine

import org.junit.Assert.assertEquals
import org.junit.Test

class MockUpdateScheduleTest {
    private val schedule = MockUpdateSchedule(intervalMs = 1_000L)

    @Test
    fun firstTickIsImmediate() {
        assertEquals(0L, schedule.delayUntilNextMs(lastEmitElapsedMs = null, nowElapsedMs = 50L))
    }

    @Test
    fun waitsForRemainderOfInterval() {
        assertEquals(700L, schedule.delayUntilNextMs(lastEmitElapsedMs = 1_000L, nowElapsedMs = 1_300L))
    }

    @Test
    fun overdueTickFiresImmediately() {
        assertEquals(0L, schedule.delayUntilNextMs(lastEmitElapsedMs = 1_000L, nowElapsedMs = 2_500L))
    }

    @Test
    fun exactIntervalFiresImmediately() {
        assertEquals(0L, schedule.delayUntilNextMs(lastEmitElapsedMs = 1_000L, nowElapsedMs = 2_000L))
    }
}
