package io.github.vkrv.pinmover

import android.app.Application
import android.util.Log
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.engine.MockLocationEngine
import io.github.vkrv.pinmover.engine.MockSessionStore

/**
 * If the previous process died while mocking, leftover test providers can
 * keep feeding the last coordinate. On the next launch, remove them so the
 * real location returns. The user must start mocking again; step 8 owns
 * restore-after-death UX.
 */
class PinMoverApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        val session = MockSessionStore(this)
        if (!session.wasActive()) {
            return
        }
        if (MockEngineStore.current() is MockEngineStatus.Running ||
            MockEngineStore.current() is MockEngineStatus.Starting
        ) {
            return
        }
        try {
            MockLocationEngine(this).stop()
            Log.i(TAG, "Cleared leftover mock providers after process death")
        } catch (error: Exception) {
            Log.w(TAG, "Could not clear leftover mock providers", error)
        } finally {
            session.clear()
        }
    }

    companion object {
        private const val TAG = "PinMoverApp"
    }
}
