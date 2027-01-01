package io.github.vkrv.pinmover.engine

import android.content.Context
import android.util.Log
import io.github.vkrv.pinmover.service.MockLocationService
import io.github.vkrv.pinmover.setup.AndroidSetupChecker
import io.github.vkrv.pinmover.setup.SetupPreferences

/**
 * Process-death contract: resume a user-started session when a legal start
 * path exists, otherwise restore the real location and mark the session
 * interrupted. Never leave a stuck mock with the UI idle.
 */
object SessionRestorer {
    private const val TAG = "PinMoverRestore"

    fun onProcessStart(context: Context) {
        val store = MockSessionStore(context)
        val record = store.read()
        val action = SessionRestorePolicy.onProcessStart(
            record = record,
            currentBootCount = BootIdentity.bootCount(context),
            currentElapsedRealtime = BootIdentity.elapsedRealtime(),
        )
        when (action) {
            ProcessStartAction.CleanupLeftovers -> cleanupLeftovers(context, store, record)
            ProcessStartAction.AwaitResume -> {
                Log.i(TAG, "Live session survived process death; waiting to resume")
            }
            is ProcessStartAction.InterruptAndCleanup -> {
                cleanupProviders(context)
                store.markInterrupted(action.reason)
            }
        }
    }

    fun onVisibleLaunch(context: Context) {
        val store = MockSessionStore(context)
        val record = store.read()
        val engineRunning = MockEngineStore.current() is MockEngineStatus.Running ||
            MockEngineStore.current() is MockEngineStatus.Starting
        val setupReady = SetupEvaluatorReady(context)
        when (
            val action = SessionRestorePolicy.onVisibleLaunch(
                record = record,
                currentBootCount = BootIdentity.bootCount(context),
                currentElapsedRealtime = BootIdentity.elapsedRealtime(),
                engineAlreadyRunning = engineRunning,
                setupReady = setupReady,
            )
        ) {
            VisibleLaunchAction.AlreadyRunning,
            VisibleLaunchAction.Idle,
            VisibleLaunchAction.ShowInterrupted,
            -> Unit
            VisibleLaunchAction.Resume -> {
                try {
                    MockLocationService.resumePersisted(context)
                } catch (error: Exception) {
                    Log.w(TAG, "Visible resume failed; restoring the real location", error)
                    interrupt(context, InterruptReason.ResumeFailed)
                }
            }
            is VisibleLaunchAction.InterruptAndCleanup -> interrupt(context, action.reason)
        }
    }

    fun interrupt(context: Context, reason: InterruptReason) {
        cleanupProviders(context)
        MockSessionStore(context).markInterrupted(reason)
        if (MockEngineStore.current() !is MockEngineStatus.Idle) {
            MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
        }
    }

    fun cleanupLeftovers(context: Context) {
        val store = MockSessionStore(context)
        cleanupLeftovers(context, store, store.read())
    }

    private fun cleanupLeftovers(
        context: Context,
        store: MockSessionStore,
        record: SessionRecord,
    ) {
        cleanupProviders(context)
        if (record.isLive) {
            store.markInterrupted(InterruptReason.ProcessClosed)
        } else if (!record.interrupted) {
            store.clear()
        }
    }

    fun cleanupProviders(context: Context) {
        try {
            MockLocationEngine(context).stop()
        } catch (error: Exception) {
            Log.w(TAG, "Could not clear leftover mock providers", error)
        }
    }

    private fun SetupEvaluatorReady(context: Context): Boolean {
        val checker = AndroidSetupChecker(context, SetupPreferences(context))
        return io.github.vkrv.pinmover.domain.SetupEvaluator.evaluate(checker.snapshot(null)).ready
    }
}
