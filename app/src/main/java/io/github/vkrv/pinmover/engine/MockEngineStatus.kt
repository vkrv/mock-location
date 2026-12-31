package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate

/**
 * Engine state shown in the UI and owned by the foreground service.
 */
sealed interface MockEngineStatus {
    data object Idle : MockEngineStatus

    data class Starting(val coordinate: GeoCoordinate) : MockEngineStatus

    data class Running(
        val coordinate: GeoCoordinate,
        val fusedMockActive: Boolean,
    ) : MockEngineStatus

    data object Stopping : MockEngineStatus

    data object BlockedNotMockApp : MockEngineStatus

    data class Failed(val message: String) : MockEngineStatus
}

sealed interface MockEngineEvent {
    data class StartRequested(val coordinate: GeoCoordinate) : MockEngineEvent

    data class StartSucceeded(val fusedMockActive: Boolean) : MockEngineEvent

    data object StartFailedNotMockApp : MockEngineEvent

    data class StartFailed(val message: String) : MockEngineEvent

    data object StopRequested : MockEngineEvent

    data object StopCompleted : MockEngineEvent

    data object MockAppRevoked : MockEngineEvent

    data class FusedMockChanged(val fusedMockActive: Boolean) : MockEngineEvent

    data class CoordinateUpdated(val coordinate: GeoCoordinate) : MockEngineEvent

    data object Reset : MockEngineEvent
}
