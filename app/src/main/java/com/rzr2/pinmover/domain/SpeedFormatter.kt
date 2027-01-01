package com.rzr2.pinmover.domain

import com.rzr2.pinmover.settings.DistanceUnits
import java.util.Locale

object SpeedFormatter {
    fun format(speedMps: Double, units: DistanceUnits): String = when (units) {
        DistanceUnits.Metric -> String.format(Locale.US, "%.1f m/s", speedMps)
        DistanceUnits.Imperial -> String.format(Locale.US, "%.1f mph", speedMps * MPS_TO_MPH)
    }

    const val MPS_TO_MPH = 2.2369362920544
}
