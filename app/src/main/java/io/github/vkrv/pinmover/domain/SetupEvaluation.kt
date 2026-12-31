package io.github.vkrv.pinmover.domain

enum class SetupStep {
    Welcome,
    DeveloperOptions,
    MockLocationApp,
    LocationPermission,
    DeviceLocation,
    Notifications,
    Ready,
}

enum class SetupIssue {
    DeveloperOptionsUnavailable,
    DeveloperOptionsOff,
    MockMarkerMissing,
    MockAppNotSelected,
    LocationPermissionDenied,
    LocationPermissionPermanentlyDenied,
    DeviceLocationOff,
    NotificationsDenied,
}

data class SetupEvaluation(
    val ready: Boolean,
    val blocking: List<SetupIssue>,
    val warnings: List<SetupIssue>,
    val firstIncompleteStep: SetupStep,
    val numberedProgress: Int,
    val numberedTotal: Int = SetupEvaluator.NUMBERED_TOTAL,
) {
    val primaryBlockingIssue: SetupIssue? = blocking.firstOrNull()
    val notificationsDenied: Boolean = SetupIssue.NotificationsDenied in warnings
}
