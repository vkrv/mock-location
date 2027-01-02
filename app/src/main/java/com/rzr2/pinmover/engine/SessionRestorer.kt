package com.rzr2.pinmover.engine

import android.content.Context
import android.os.Looper
import android.util.Log
import com.rzr2.pinmover.service.MockLocationService
import com.rzr2.pinmover.setup.AndroidSetupChecker
import com.rzr2.pinmover.setup.SetupPreferences
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Process-death contract: resume a user-started session when a legal start
 * path exists, otherwise restore the real location and mark the session
 * interrupted. Never leave a stuck mock with the UI idle.
 *
 * Play services fused cleanup can block for several seconds, so process-start
 * and leftover cleanup run on a dedicated worker instead of the main thread.
 */
object SessionRestorer {
    private const val TAG = "PinMoverRestore"
    private const val PROCESS_START_WAIT_SECONDS = 15L

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pinmover-session-restore").apply { isDaemon = true }
    }
    private val processStartDone = AtomicReference(CountDownLatch(0))

    fun onProcessStart(context: Context) {
        val appContext = context.applicationContext
        val latch = CountDownLatch(1)
        processStartDone.set(latch)
        executor.execute {
            try {
                onProcessStartBlocking(appContext)
            } finally {
                latch.countDown()
            }
        }
    }

    fun awaitProcessStart() {
        val latch = processStartDone.get()
        try {
            latch.await(PROCESS_START_WAIT_SECONDS, TimeUnit.SECONDS)
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            Log.w(TAG, "Interrupted while waiting for process-start restore", error)
        }
    }

    fun onVisibleLaunch(context: Context) {
        val appContext = context.applicationContext
        runOffMain {
            awaitProcessStart()
            onVisibleLaunchBlocking(appContext)
        }
    }

    fun interrupt(context: Context, reason: InterruptReason) {
        val appContext = context.applicationContext
        runOffMain {
            awaitProcessStart()
            interruptBlocking(appContext, reason)
        }
    }

    fun cleanupLeftovers(context: Context) {
        val appContext = context.applicationContext
        runOffMain {
            awaitProcessStart()
            val store = MockSessionStore(appContext)
            cleanupLeftovers(appContext, store, store.read())
        }
    }

    fun cleanupProviders(context: Context) {
        try {
            MockLocationEngine(context.applicationContext).stop()
        } catch (error: Exception) {
            Log.w(TAG, "Could not clear leftover mock providers", error)
        }
    }

    private fun onProcessStartBlocking(context: Context) {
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

    private fun onVisibleLaunchBlocking(context: Context) {
        val store = MockSessionStore(context)
        val record = store.read()
        val setupReady = SetupEvaluatorReady(context)
        when (
            val action = SessionRestorePolicy.onVisibleLaunch(
                record = record,
                currentBootCount = BootIdentity.bootCount(context),
                currentElapsedRealtime = BootIdentity.elapsedRealtime(),
                engineAlreadyRunning = engineBusy(),
                setupReady = setupReady,
            )
        ) {
            VisibleLaunchAction.AlreadyRunning,
            VisibleLaunchAction.Idle,
            VisibleLaunchAction.ShowInterrupted,
            -> Unit
            VisibleLaunchAction.Resume -> {
                // Visible-launch restore now runs off the main thread, so Stop
                // can clear the session after this method first read a live record.
                val latest = store.read()
                if (!latest.isLive || engineBusy()) {
                    return
                }
                try {
                    MockLocationService.resumePersisted(context)
                } catch (error: Exception) {
                    Log.w(TAG, "Visible resume failed; restoring the real location", error)
                    interruptBlocking(context, InterruptReason.ResumeFailed)
                }
            }
            is VisibleLaunchAction.InterruptAndCleanup -> interruptBlocking(context, action.reason)
        }
    }

    private fun engineBusy(): Boolean = when (MockEngineStore.current()) {
        is MockEngineStatus.Running,
        is MockEngineStatus.Starting,
        MockEngineStatus.Stopping,
        -> true
        else -> false
    }

    private fun interruptBlocking(context: Context, reason: InterruptReason) {
        cleanupProviders(context)
        MockSessionStore(context).markInterrupted(reason)
        if (MockEngineStore.current() !is MockEngineStatus.Idle) {
            MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
        }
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

    private fun runOffMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            executor.execute(block)
        } else {
            block()
        }
    }

    private fun SetupEvaluatorReady(context: Context): Boolean {
        val checker = AndroidSetupChecker(context, SetupPreferences(context))
        return com.rzr2.pinmover.domain.SetupEvaluator.evaluate(checker.snapshot(null)).ready
    }
}
