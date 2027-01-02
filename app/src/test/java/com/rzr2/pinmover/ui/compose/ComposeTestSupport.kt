package com.rzr2.pinmover.ui.compose

import com.rzr2.pinmover.domain.SetupEvaluation
import com.rzr2.pinmover.domain.SetupFacts
import com.rzr2.pinmover.domain.SetupStep

internal fun readyEvaluation() = SetupEvaluation(
    ready = true,
    blocking = emptyList(),
    warnings = emptyList(),
    firstIncompleteStep = SetupStep.Ready,
    numberedProgress = 6,
)

internal fun incompleteFacts() = SetupFacts(
    developerOptionsEnabled = true,
    developerOptionsReachable = true,
    mockLocationAppSelected = false,
    mockLocationMarkerDeclared = true,
    coarseLocationGranted = true,
    coarseLocationPermanentlyDenied = false,
    deviceLocationEnabled = true,
    notificationsGranted = true,
    notificationsRequired = false,
)

internal fun readyFacts() = incompleteFacts().copy(mockLocationAppSelected = true)
