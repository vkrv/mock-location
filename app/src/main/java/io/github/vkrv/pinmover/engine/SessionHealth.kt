package io.github.vkrv.pinmover.engine

/**
 * Mid-session checks that run on each tick and when the activity resumes.
 * Notification denial is not a stop condition.
 */
object SessionHealth {
    fun evaluate(
        mockAppSelected: Boolean,
        coarseLocationGranted: Boolean,
        deviceLocationEnabled: Boolean,
    ): SessionHealthIssue = when {
        !mockAppSelected -> SessionHealthIssue.MockAppRevoked
        !coarseLocationGranted -> SessionHealthIssue.LocationPermissionLost
        !deviceLocationEnabled -> SessionHealthIssue.DeviceLocationOff
        else -> SessionHealthIssue.Healthy
    }
}

enum class SessionHealthIssue {
    Healthy,
    MockAppRevoked,
    LocationPermissionLost,
    DeviceLocationOff,
}
