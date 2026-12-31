package io.github.vkrv.pinmover.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupEvaluatorTest {
    @Test
    fun readyWhenEveryBlockingCheckPasses() {
        val evaluation = SetupEvaluator.evaluate(readyFacts())
        assertTrue(evaluation.ready)
        assertTrue(evaluation.blocking.isEmpty())
        assertEquals(SetupStep.Ready, evaluation.firstIncompleteStep)
        assertEquals(6, evaluation.numberedProgress)
    }

    @Test
    fun notificationsDeniedIsWarningAndDoesNotBlock() {
        val evaluation = SetupEvaluator.evaluate(readyFacts().copy(notificationsGranted = false))
        assertTrue(evaluation.ready)
        assertEquals(listOf(SetupIssue.NotificationsDenied), evaluation.warnings)
        assertTrue(evaluation.notificationsDenied)
    }

    @Test
    fun developerOptionsOffBlocksAndIsFirstIncomplete() {
        val evaluation = SetupEvaluator.evaluate(readyFacts().copy(developerOptionsEnabled = false))
        assertFalse(evaluation.ready)
        assertEquals(listOf(SetupIssue.DeveloperOptionsOff), evaluation.blocking)
        assertEquals(SetupStep.DeveloperOptions, evaluation.firstIncompleteStep)
        assertEquals(1, evaluation.numberedProgress)
    }

    @Test
    fun workProfileOrSecondaryUserBlocksWithoutASettingsLoop() {
        val evaluation = SetupEvaluator.evaluate(
            readyFacts().copy(
                developerOptionsReachable = false,
                developerOptionsEnabled = false,
            ),
        )
        assertFalse(evaluation.ready)
        assertEquals(SetupIssue.DeveloperOptionsUnavailable, evaluation.primaryBlockingIssue)
        assertEquals(SetupStep.DeveloperOptions, SetupEvaluator.stepForIssue(evaluation.primaryBlockingIssue!!))
    }

    @Test
    fun mockAppNotSelectedBlocksStart() {
        val evaluation = SetupEvaluator.evaluate(readyFacts().copy(mockLocationAppSelected = false))
        assertFalse(evaluation.ready)
        assertEquals(SetupIssue.MockAppNotSelected, evaluation.primaryBlockingIssue)
        assertEquals(SetupStep.MockLocationApp, evaluation.firstIncompleteStep)
        assertEquals(2, evaluation.numberedProgress)
    }

    @Test
    fun missingMockMarkerIsReportedSeparately() {
        val evaluation = SetupEvaluator.evaluate(
            readyFacts().copy(
                mockLocationMarkerDeclared = false,
                mockLocationAppSelected = false,
            ),
        )
        assertEquals(SetupIssue.MockMarkerMissing, evaluation.primaryBlockingIssue)
    }

    @Test
    fun locationPermissionDeniedBlocks() {
        val evaluation = SetupEvaluator.evaluate(readyFacts().copy(coarseLocationGranted = false))
        assertEquals(SetupIssue.LocationPermissionDenied, evaluation.primaryBlockingIssue)
        assertEquals(SetupStep.LocationPermission, evaluation.firstIncompleteStep)
    }

    @Test
    fun permanentlyDeniedLocationUsesSettingsRecovery() {
        val evaluation = SetupEvaluator.evaluate(
            readyFacts().copy(
                coarseLocationGranted = false,
                coarseLocationPermanentlyDenied = true,
            ),
        )
        assertEquals(SetupIssue.LocationPermissionPermanentlyDenied, evaluation.primaryBlockingIssue)
        assertEquals(
            SetupStep.LocationPermission,
            SetupEvaluator.stepForIssue(SetupIssue.LocationPermissionPermanentlyDenied),
        )
    }

    @Test
    fun deviceLocationOffBlocks() {
        val evaluation = SetupEvaluator.evaluate(readyFacts().copy(deviceLocationEnabled = false))
        assertEquals(SetupIssue.DeviceLocationOff, evaluation.primaryBlockingIssue)
        assertEquals(SetupStep.DeviceLocation, evaluation.firstIncompleteStep)
    }

    @Test
    fun firstIncompleteFollowsWizardOrder() {
        val facts = readyFacts().copy(
            developerOptionsEnabled = false,
            mockLocationAppSelected = false,
            coarseLocationGranted = false,
            deviceLocationEnabled = false,
        )
        assertEquals(SetupStep.DeveloperOptions, SetupEvaluator.firstIncompleteStep(facts))
        assertEquals(
            SetupStep.MockLocationApp,
            SetupEvaluator.firstIncompleteStep(facts.copy(developerOptionsEnabled = true)),
        )
    }

    @Test
    fun continueSkipsChecksThatAreAlreadyComplete() {
        val facts = readyFacts().copy(notificationsGranted = false, notificationsRequired = true)
        assertEquals(
            SetupStep.Notifications,
            SetupEvaluator.stepAfter(SetupStep.Welcome, facts),
        )
        assertEquals(
            SetupStep.Ready,
            SetupEvaluator.stepAfter(SetupStep.Welcome, readyFacts()),
        )
    }

    @Test
    fun laterRevokeMakesAReadyDeviceBlockedAgain() {
        val ready = SetupEvaluator.evaluate(readyFacts())
        assertTrue(ready.ready)
        val revoked = SetupEvaluator.evaluate(readyFacts().copy(mockLocationAppSelected = false))
        assertFalse(revoked.ready)
        assertEquals(SetupIssue.MockAppNotSelected, revoked.primaryBlockingIssue)
    }

    @Test
    fun numberedProgressMatchesDesignWireframe() {
        assertEquals(2, SetupEvaluator.numberedProgress(SetupStep.MockLocationApp))
        assertEquals(6, SetupEvaluator.NUMBERED_TOTAL)
    }

    private fun readyFacts() = SetupFacts(
        developerOptionsEnabled = true,
        developerOptionsReachable = true,
        mockLocationAppSelected = true,
        mockLocationMarkerDeclared = true,
        coarseLocationGranted = true,
        coarseLocationPermanentlyDenied = false,
        deviceLocationEnabled = true,
        notificationsGranted = true,
        notificationsRequired = true,
    )
}
