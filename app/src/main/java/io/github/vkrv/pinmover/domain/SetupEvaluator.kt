package io.github.vkrv.pinmover.domain

/**
 * Pure setup-state logic. Notifications are a warning; every other check
 * blocks Start until it is fixed.
 */
object SetupEvaluator {
    const val NUMBERED_TOTAL = 6

    val numberedSteps: List<SetupStep> = listOf(
        SetupStep.DeveloperOptions,
        SetupStep.MockLocationApp,
        SetupStep.LocationPermission,
        SetupStep.DeviceLocation,
        SetupStep.Notifications,
        SetupStep.Ready,
    )

    fun evaluate(facts: SetupFacts): SetupEvaluation {
        val blocking = buildList {
            if (!facts.developerOptionsReachable) {
                add(SetupIssue.DeveloperOptionsUnavailable)
            } else if (!facts.developerOptionsEnabled) {
                add(SetupIssue.DeveloperOptionsOff)
            }
            if (!facts.mockLocationMarkerDeclared) {
                add(SetupIssue.MockMarkerMissing)
            } else if (!facts.mockLocationAppSelected) {
                add(SetupIssue.MockAppNotSelected)
            }
            if (!facts.coarseLocationGranted) {
                add(
                    if (facts.coarseLocationPermanentlyDenied) {
                        SetupIssue.LocationPermissionPermanentlyDenied
                    } else {
                        SetupIssue.LocationPermissionDenied
                    },
                )
            }
            if (!facts.deviceLocationEnabled) {
                add(SetupIssue.DeviceLocationOff)
            }
        }
        val warnings = buildList {
            if (!facts.notificationsGranted) {
                add(SetupIssue.NotificationsDenied)
            }
        }
        val firstIncomplete = firstIncompleteStep(facts)
        return SetupEvaluation(
            ready = blocking.isEmpty(),
            blocking = blocking,
            warnings = warnings,
            firstIncompleteStep = firstIncomplete,
            numberedProgress = numberedProgress(firstIncomplete),
        )
    }

    fun firstIncompleteStep(facts: SetupFacts): SetupStep = when {
        !facts.developerOptionsReachable || !facts.developerOptionsEnabled ->
            SetupStep.DeveloperOptions
        !facts.mockLocationMarkerDeclared || !facts.mockLocationAppSelected ->
            SetupStep.MockLocationApp
        !facts.coarseLocationGranted -> SetupStep.LocationPermission
        !facts.deviceLocationEnabled -> SetupStep.DeviceLocation
        facts.notificationsRequired && !facts.notificationsGranted -> SetupStep.Notifications
        else -> SetupStep.Ready
    }

    fun stepAfter(current: SetupStep, facts: SetupFacts): SetupStep {
        val next = when (current) {
            SetupStep.Welcome -> firstIncompleteStep(facts)
            SetupStep.DeveloperOptions -> SetupStep.MockLocationApp
            SetupStep.MockLocationApp -> SetupStep.LocationPermission
            SetupStep.LocationPermission -> SetupStep.DeviceLocation
            SetupStep.DeviceLocation -> SetupStep.Notifications
            SetupStep.Notifications -> SetupStep.Ready
            SetupStep.Ready -> SetupStep.Ready
        }
        return skipCompleted(next, facts)
    }

    fun skipCompleted(step: SetupStep, facts: SetupFacts): SetupStep {
        var candidate = step
        while (candidate != SetupStep.Ready && candidate != SetupStep.Welcome && isComplete(candidate, facts)) {
            candidate = when (candidate) {
                SetupStep.DeveloperOptions -> SetupStep.MockLocationApp
                SetupStep.MockLocationApp -> SetupStep.LocationPermission
                SetupStep.LocationPermission -> SetupStep.DeviceLocation
                SetupStep.DeviceLocation -> SetupStep.Notifications
                SetupStep.Notifications -> SetupStep.Ready
                else -> SetupStep.Ready
            }
        }
        return candidate
    }

    fun isComplete(step: SetupStep, facts: SetupFacts): Boolean = when (step) {
        SetupStep.Welcome -> true
        SetupStep.DeveloperOptions ->
            facts.developerOptionsReachable && facts.developerOptionsEnabled
        SetupStep.MockLocationApp ->
            facts.mockLocationMarkerDeclared && facts.mockLocationAppSelected
        SetupStep.LocationPermission -> facts.coarseLocationGranted
        SetupStep.DeviceLocation -> facts.deviceLocationEnabled
        SetupStep.Notifications -> !facts.notificationsRequired || facts.notificationsGranted
        SetupStep.Ready -> evaluate(facts).ready
    }

    fun numberedProgress(step: SetupStep): Int = when (step) {
        SetupStep.Welcome -> 0
        SetupStep.DeveloperOptions -> 1
        SetupStep.MockLocationApp -> 2
        SetupStep.LocationPermission -> 3
        SetupStep.DeviceLocation -> 4
        SetupStep.Notifications -> 5
        SetupStep.Ready -> 6
    }

    fun stepForIssue(issue: SetupIssue): SetupStep = when (issue) {
        SetupIssue.DeveloperOptionsUnavailable,
        SetupIssue.DeveloperOptionsOff,
        -> SetupStep.DeveloperOptions
        SetupIssue.MockMarkerMissing,
        SetupIssue.MockAppNotSelected,
        -> SetupStep.MockLocationApp
        SetupIssue.LocationPermissionDenied,
        SetupIssue.LocationPermissionPermanentlyDenied,
        -> SetupStep.LocationPermission
        SetupIssue.DeviceLocationOff -> SetupStep.DeviceLocation
        SetupIssue.NotificationsDenied -> SetupStep.Notifications
    }
}
