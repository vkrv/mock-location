package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate

enum class SessionState {
    Idle,
    Starting,
    Running,
    Stopping,
}

enum class SessionMode {
    Fixed,
    Route,
    Joystick,
}

/**
 * Persisted mock session. Survives process death so the next launch can
 * resume the user-started feed or restore the real location.
 */
data class SessionRecord(
    val state: SessionState = SessionState.Idle,
    val mode: SessionMode = SessionMode.Fixed,
    val coordinate: GeoCoordinate? = null,
    val fusedMockExpected: Boolean = false,
    val startedAtElapsedRealtime: Long = 0L,
    val bootCount: Int = -1,
    val interrupted: Boolean = false,
    val interruptReason: InterruptReason = InterruptReason.None,
    val routeId: Long = 0L,
    val routeName: String = "",
    val routeLatitudes: List<Double> = emptyList(),
    val routeLongitudes: List<Double> = emptyList(),
    val routeSpeedMps: Double = 1.4,
    val routeLoop: Boolean = false,
    val routeReverse: Boolean = false,
    val routeDistanceAlongMeters: Double = 0.0,
    val routePaused: Boolean = false,
    val routeRate: Double = 1.0,
    val routeLoopCount: Int = 0,
    val routePlaying: Boolean = false,
    val joystickEnabled: Boolean = false,
    val joystickSpeedMps: Double = 1.4,
) {
    val isLive: Boolean
        get() = state == SessionState.Starting || state == SessionState.Running

    fun routeWaypoints(): List<GeoCoordinate> {
        if (routeLatitudes.size != routeLongitudes.size || routeLatitudes.size < 2) {
            return emptyList()
        }
        return routeLatitudes.indices.map { index ->
            GeoCoordinate(routeLatitudes[index], routeLongitudes[index])
        }
    }

    companion object {
        val IDLE = SessionRecord()
    }
}

enum class InterruptReason {
    None,
    ProcessClosed,
    Reboot,
    ResumeFailed,
    PermissionLost,
    LocationOff,
    MockAppRevoked,
}
