package io.github.vkrv.pinmover.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.vkrv.pinmover.MainActivity
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.CoordinateFormatter
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.engine.MockEngineEvent
import io.github.vkrv.pinmover.engine.MockEngineStatus
import io.github.vkrv.pinmover.engine.MockEngineStore
import io.github.vkrv.pinmover.engine.MockLocationEngine
import io.github.vkrv.pinmover.engine.MockSessionStore
import io.github.vkrv.pinmover.engine.MockUpdateSchedule

/**
 * Foreground service that keeps feeding the chosen coordinate while mocking.
 *
 * Started only from an explicit user action in [MainActivity]. Stop removes
 * test providers and fused mock mode so the real location returns.
 */
class MockLocationService : Service() {
    private val schedule = MockUpdateSchedule()
    private lateinit var workerThread: HandlerThread
    private lateinit var worker: Handler
    private var engine: MockLocationEngine? = null
    private var coordinate: GeoCoordinate? = null
    private var lastEmitElapsedMs: Long? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private lateinit var sessionStore: MockSessionStore

    private val tick = object : Runnable {
        override fun run() {
            val current = coordinate ?: return
            val activeEngine = engine ?: return
            try {
                activeEngine.pushOnce(current)
                MockEngineStore.onEvent(
                    MockEngineEvent.FusedMockChanged(fusedMockActive = activeEngine.fusedMockActive),
                )
            } catch (error: SecurityException) {
                handleSecurityFailure()
                return
            } catch (error: Exception) {
                MockEngineStore.onEvent(MockEngineEvent.StopRequested)
                cleanupEngine()
                MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
                stopForegroundAndSelf()
                return
            }
            renewWakeLock()
            lastEmitElapsedMs = SystemClock.elapsedRealtime()
            val delay = schedule.delayUntilNextMs(lastEmitElapsedMs, SystemClock.elapsedRealtime())
            worker.postDelayed(this, delay)
        }
    }

    override fun onCreate() {
        super.onCreate()
        workerThread = HandlerThread("pinmover-mock-engine").apply { start() }
        worker = Handler(workerThread.looper)
        sessionStore = MockSessionStore(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopMocking()
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val latitude = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
                val longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
                val parsed = runCatching { GeoCoordinate(latitude, longitude) }.getOrNull()
                if (parsed == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startMocking(parsed)
            }
            else -> stopSelf()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        worker.removeCallbacksAndMessages(null)
        cleanupEngine()
        if (MockEngineStore.current() is MockEngineStatus.Running ||
            MockEngineStore.current() is MockEngineStatus.Starting ||
            MockEngineStore.current() is MockEngineStatus.Stopping
        ) {
            MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
        }
        workerThread.quitSafely()
        super.onDestroy()
    }

    private fun startMocking(target: GeoCoordinate) {
        if (MockEngineStore.current() is MockEngineStatus.Running) {
            coordinate = target
            sessionStore.markActive(target)
            startInForeground(target)
            return
        }
        MockEngineStore.onEvent(MockEngineEvent.StartRequested(target))
        try {
            startInForeground(target)
        } catch (error: SecurityException) {
            MockEngineStore.onEvent(
                MockEngineEvent.StartFailed(error.message ?: "Foreground service permission missing"),
            )
            stopSelf()
            return
        }
        coordinate = target
        sessionStore.markActive(target)
        renewWakeLock()
        worker.post {
            try {
                val started = MockLocationEngine(this).also { engine = it }
                started.start(target)
                lastEmitElapsedMs = SystemClock.elapsedRealtime()
                MockEngineStore.onEvent(
                    MockEngineEvent.StartSucceeded(fusedMockActive = started.fusedMockActive),
                )
                worker.postDelayed(tick, schedule.intervalMs)
            } catch (error: SecurityException) {
                handleSecurityFailure()
            } catch (error: Exception) {
                cleanupEngine()
                MockEngineStore.onEvent(
                    MockEngineEvent.StartFailed(error.message ?: "Could not start mock location"),
                )
                stopForegroundAndSelf()
            }
        }
    }

    private fun stopMocking() {
        MockEngineStore.onEvent(MockEngineEvent.StopRequested)
        worker.post {
            worker.removeCallbacks(tick)
            cleanupEngine()
            MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
            stopForegroundAndSelf()
        }
    }

    private fun handleSecurityFailure() {
        worker.removeCallbacks(tick)
        cleanupEngine()
        val current = MockEngineStore.current()
        if (current is MockEngineStatus.Starting) {
            MockEngineStore.onEvent(MockEngineEvent.StartFailedNotMockApp)
        } else {
            MockEngineStore.onEvent(MockEngineEvent.MockAppRevoked)
        }
        stopForegroundAndSelf()
    }

    @SuppressLint("NewApi")
    override fun onTimeout(startId: Int) {
        stopMocking()
    }

    @SuppressLint("NewApi")
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopMocking()
    }

    private fun cleanupEngine() {
        try {
            (engine ?: MockLocationEngine(this)).stop()
        } catch (_: Exception) {
            // Restore as much provider state as the current mock-app grant allows.
        }
        engine = null
        coordinate = null
        lastEmitElapsedMs = null
        sessionStore.clear()
        releaseWakeLock()
    }

    private fun renewWakeLock() {
        val lock = wakeLock ?: getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, WAKE_LOCK_TAG)
            .also {
                it.setReferenceCounted(false)
                wakeLock = it
            }
        lock.acquire(WAKE_LOCK_TIMEOUT_MS)
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            if (lock.isHeld) {
                lock.release()
            }
        }
        wakeLock = null
    }

    private fun startInForeground(target: GeoCoordinate) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        } else {
            0
        }
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildNotification(target),
            type,
        )
    }

    private fun stopForegroundAndSelf() {
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun buildNotification(target: GeoCoordinate): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, MockLocationService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pinmover)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(
                getString(R.string.notification_text, CoordinateFormatter.formatPair(target)),
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.stop_mocking), stop)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notification_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_START = "io.github.vkrv.pinmover.action.START_MOCK"
        const val ACTION_STOP = "io.github.vkrv.pinmover.action.STOP_MOCK"
        const val EXTRA_LATITUDE = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        private const val CHANNEL_ID = "pinmover_mock_location"
        private const val NOTIFICATION_ID = 1001
        private const val WAKE_LOCK_TAG = "pinmover:mock-session"
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L

        fun start(context: Context, coordinate: GeoCoordinate) {
            val intent = Intent(context, MockLocationService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_LATITUDE, coordinate.latitude)
                .putExtra(EXTRA_LONGITUDE, coordinate.longitude)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, MockLocationService::class.java).setAction(ACTION_STOP)
            context.startService(intent)
        }
    }
}
