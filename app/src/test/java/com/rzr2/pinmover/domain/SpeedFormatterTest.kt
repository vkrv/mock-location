package com.rzr2.pinmover.domain

import com.rzr2.pinmover.settings.DistanceUnits
import org.junit.Assert.assertEquals
import org.junit.Test

class SpeedFormatterTest {
    @Test
    fun metricUsesMetersPerSecond() {
        assertEquals("1.4 m/s", SpeedFormatter.format(1.4, DistanceUnits.Metric))
    }

    @Test
    fun imperialUsesMilesPerHour() {
        assertEquals("3.1 mph", SpeedFormatter.format(1.4, DistanceUnits.Imperial))
    }
}
