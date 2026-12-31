package io.github.vkrv.pinmover.domain

/**
 * Device facts used to decide whether PinMover can start a mock session.
 * Android framework types stay out of this model so unit tests can cover it.
 */
data class SetupFacts(
    val developerOptionsEnabled: Boolean,
    val developerOptionsReachable: Boolean,
    val mockLocationAppSelected: Boolean,
    val mockLocationMarkerDeclared: Boolean,
    val coarseLocationGranted: Boolean,
    val coarseLocationPermanentlyDenied: Boolean,
    val deviceLocationEnabled: Boolean,
    val notificationsGranted: Boolean,
    val notificationsRequired: Boolean,
)
