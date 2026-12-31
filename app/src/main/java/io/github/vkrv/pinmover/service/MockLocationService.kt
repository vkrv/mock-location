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
import android.widget.RemoteViews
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
import io.github.vkrv.pinmover.engine.PlaybackController
import io.github.vkrv.pinmover.engine.PlaybackFix
import io.github.vkrv.pinmover.engine.PlaybackStore
import io.github.vkrv.pinmover.engine.ScanDirection

/**
 * Foreground service that keeps feeding the chosen coordinate while mocking.
 *
 * Started only from an explicit user action in [MainActivity]. Stop removes
 * test providers and fused mock mode so the real location returns. Route
 * playback stays on this same 1 Hz loop.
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
    private var playback: PlaybackController? = null
    private var routeName: String = ""
    private var routeId: Long = 0L
    private var lastFix: PlaybackFix? = null

    private val tick = object : Runnable {
        override fun run() {
            val activeEngine = engine ?: return
            try {
                val sample = nextSample()
                activeEngine.pushOnce(sample.coordinate, sample.speedMps, sample.bearingDegrees)
                coordinate = sample.coordinate
                sessionStore.markActive(sample.coordinate)
                MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(sample.coordinate))
                MockEngineStore.onEvent(
                    MockEngineEvent.FusedMockChanged(fusedMockActive = activeEngine.fusedMockActive),
                )
                updateNotification()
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
                val parsed = readCoordinate(intent)
                if (parsed == null) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startMocking(parsed)
            }
            ACTION_START_ROUTE -> startRoute(intent)
            ACTION_PAUSE -> worker.post { playbackCommand { it.pause() } }
            ACTION_RESUME -> worker.post { playbackCommand { it.resume() } }
            ACTION_REWIND -> worker.post {
                playbackCommand { it.seekBy(-PlaybackController.SEEK_SECONDS) }
            }
            ACTION_FAST_FORWARD -> worker.post {
                playbackCommand { it.seekBy(PlaybackController.SEEK_SECONDS) }
            }
            ACTION_SET_RATE -> {
                val rate = intent.getDoubleExtra(EXTRA_RATE, 1.0)
                worker.post { playbackCommand { it.setRate(rate) } }
            }
            ACTION_SEEK_PROGRESS -> {
                val progress = intent.getFloatExtra(EXTRA_PROGRESS, 0f)
                worker.post { playbackCommand { it.seekToProgress(progress) } }
            }
            ACTION_HOLD_SCAN -> {
                val direction = intent.getStringExtra(EXTRA_SCAN_DIRECTION)?.let {
                    runCatching { ScanDirection.valueOf(it) }.getOrNull()
                }
                worker.post { playbackCommand { it.holdScan(direction) } }
            }
            ACTION_TOGGLE_PAUSE -> worker.post {
                playbackCommand { controller ->
                    if (controller.paused) controller.resume() else controller.pause()
                }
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
        playback = null
        lastFix = null
        PlaybackStore.clear()
        if (MockEngineStore.current() is MockEngineStatus.Running) {
            coordinate = target
            sessionStore.markActive(target)
            startInForeground(target)
            return
        }
        beginSession(target) { started ->
            started.start(target)
        }
    }

    private fun startRoute(intent: Intent) {
        val latitudes = intent.getDoubleArrayExtra(EXTRA_ROUTE_LATS)
        val longitudes = intent.getDoubleArrayExtra(EXTRA_ROUTE_LONS)
        if (latitudes == null || longitudes == null || latitudes.size != longitudes.size || latitudes.size < 2) {
            if (MockEngineStore.current() !is MockEngineStatus.Running) {
                stopSelf()
            }
            return
        }
        val waypoints = latitudes.indices.map { index ->
            GeoCoordinate(latitudes[index], longitudes[index])
        }
        val speed = intent.getDoubleExtra(EXTRA_SPEED_MPS, 1.4)
        val loop = intent.getBooleanExtra(EXTRA_LOOP, false)
        val reverse = intent.getBooleanExtra(EXTRA_REVERSE, false)
        routeName = intent.getStringExtra(EXTRA_ROUTE_NAME).orEmpty().ifBlank { "Route" }
        routeId = intent.getLongExtra(EXTRA_ROUTE_ID, 0L)
        val controller = PlaybackController(waypoints, speed, loop, reverse).also {
            it.play()
            playback = it
        }
        val first = controller.tick(SystemClock.elapsedRealtime())
        lastFix = first
        PlaybackStore.attach(controller, routeName, routeId)
        if (MockEngineStore.current() is MockEngineStatus.Running) {
            coordinate = first.coordinate
            sessionStore.markActive(first.coordinate)
            startInForeground(first.coordinate)
            worker.post {
                try {
                    engine?.pushOnce(first.coordinate, first.speedMps, first.bearingDegrees)
                    MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(first.coordinate))
                } catch (error: SecurityException) {
                    handleSecurityFailure()
                }
            }
            return
        }
        beginSession(first.coordinate) { started ->
            started.start(first.coordinate, first.speedMps, first.bearingDegrees)
        }
    }

    private fun beginSession(
        target: GeoCoordinate,
        startEngine: (MockLocationEngine) -> Unit,
    ) {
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
                startEngine(started)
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

    private fun nextSample(): MotionSample {
        val controller = playback
        if (controller != null) {
            val fix = controller.tick(SystemClock.elapsedRealtime())
            lastFix = fix
            PlaybackStore.publish(routeName, routeId, fix)
            return MotionSample(fix.coordinate, fix.speedMps, fix.bearingDegrees)
        }
        val current = coordinate ?: error("No mock coordinate")
        return MotionSample(current, 0f, 0f)
    }

    private fun playbackCommand(block: (PlaybackController) -> Unit) {
        val controller = playback ?: return
        block(controller)
        val fix = controller.snapshot()
        lastFix = fix
        PlaybackStore.publish(routeName, routeId, fix)
        coordinate = fix.coordinate
        try {
            engine?.pushOnce(fix.coordinate, fix.speedMps, fix.bearingDegrees)
            MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(fix.coordinate))
            updateNotification()
        } catch (error: SecurityException) {
            handleSecurityFailure()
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
        playback = null
        lastFix = null
        PlaybackStore.clear()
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

    private fun updateNotification() {
        val target = coordinate ?: return
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, buildNotification(target))
    }

    private fun buildNotification(target: GeoCoordinate): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = servicePendingIntent(1, ACTION_STOP)
        val text = lastFix?.let { fix ->
            getString(
                R.string.notification_text_route,
                CoordinateFormatter.formatPair(fix.coordinate),
                (fix.progress * 100).toInt(),
            )
        } ?: getString(R.string.notification_text, CoordinateFormatter.formatPair(target))
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_pinmover)
            .setContentTitle(getString(R.string.notification_title))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openApp)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        // Standard notifications show three actions. Stop stays first so a
        // route session never hides the screen-off Stop control.
        builder.addAction(0, getString(R.string.stop_mocking), stop)
        if (playback != null) {
            val paused = lastFix?.paused == true
            val rewind = servicePendingIntent(2, ACTION_REWIND)
            val togglePause = servicePendingIntent(3, ACTION_TOGGLE_PAUSE)
            val fastForward = servicePendingIntent(4, ACTION_FAST_FORWARD)
            val pauseLabel = getString(if (paused) R.string.playback_resume else R.string.playback_pause)
            builder
                .addAction(0, getString(R.string.playback_rewind), rewind)
                .addAction(0, pauseLabel, togglePause)
                .addAction(0, getString(R.string.playback_fast_forward), fastForward)
            val expanded = RemoteViews(packageName, R.layout.notification_route_playback).apply {
                setTextViewText(R.id.notification_pause, pauseLabel)
                setOnClickPendingIntent(R.id.notification_stop, stop)
                setOnClickPendingIntent(R.id.notification_rewind, rewind)
                setOnClickPendingIntent(R.id.notification_pause, togglePause)
                setOnClickPendingIntent(R.id.notification_fast_forward, fastForward)
            }
            builder
                .setStyle(NotificationCompat.DecoratedCustomViewStyle())
                .setCustomBigContentView(expanded)
        }
        return builder.build()
    }

    private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent =
        PendingIntent.getService(
            this,
            requestCode,
            Intent(this, MockLocationService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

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

    private fun readCoordinate(intent: Intent): GeoCoordinate? {
        val latitude = intent.getDoubleExtra(EXTRA_LATITUDE, Double.NaN)
        val longitude = intent.getDoubleExtra(EXTRA_LONGITUDE, Double.NaN)
        return runCatching { GeoCoordinate(latitude, longitude) }.getOrNull()
    }

    private data class MotionSample(
        val coordinate: GeoCoordinate,
        val speedMps: Float,
        val bearingDegrees: Float,
    )

    companion object {
        const val ACTION_START = "io.github.vkrv.pinmover.action.START_MOCK"
        const val ACTION_STOP = "io.github.vkrv.pinmover.action.STOP_MOCK"
        const val ACTION_START_ROUTE = "io.github.vkrv.pinmover.action.START_ROUTE"
        const val ACTION_PAUSE = "io.github.vkrv.pinmover.action.PAUSE_ROUTE"
        const val ACTION_RESUME = "io.github.vkrv.pinmover.action.RESUME_ROUTE"
        const val ACTION_TOGGLE_PAUSE = "io.github.vkrv.pinmover.action.TOGGLE_PAUSE_ROUTE"
        const val ACTION_REWIND = "io.github.vkrv.pinmover.action.REWIND_ROUTE"
        const val ACTION_FAST_FORWARD = "io.github.vkrv.pinmover.action.FAST_FORWARD_ROUTE"
        const val ACTION_SET_RATE = "io.github.vkrv.pinmover.action.SET_ROUTE_RATE"
        const val ACTION_SEEK_PROGRESS = "io.github.vkrv.pinmover.action.SEEK_ROUTE"
        const val ACTION_HOLD_SCAN = "io.github.vkrv.pinmover.action.HOLD_SCAN_ROUTE"
        const val EXTRA_LATITUDE = "latitude"
        const val EXTRA_LONGITUDE = "longitude"
        const val EXTRA_ROUTE_LATS = "route_lats"
        const val EXTRA_ROUTE_LONS = "route_lons"
        const val EXTRA_SPEED_MPS = "speed_mps"
        const val EXTRA_LOOP = "loop"
        const val EXTRA_REVERSE = "reverse"
        const val EXTRA_ROUTE_NAME = "route_name"
        const val EXTRA_ROUTE_ID = "route_id"
        const val EXTRA_RATE = "rate"
        const val EXTRA_PROGRESS = "progress"
        const val EXTRA_SCAN_DIRECTION = "scan_direction"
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

        fun startRoute(
            context: Context,
            routeId: Long,
            name: String,
            waypoints: List<GeoCoordinate>,
            speedMps: Double,
            loop: Boolean,
            reverse: Boolean,
        ) {
            val intent = Intent(context, MockLocationService::class.java)
                .setAction(ACTION_START_ROUTE)
                .putExtra(EXTRA_ROUTE_ID, routeId)
                .putExtra(EXTRA_ROUTE_NAME, name)
                .putExtra(EXTRA_ROUTE_LATS, waypoints.map { it.latitude }.toDoubleArray())
                .putExtra(EXTRA_ROUTE_LONS, waypoints.map { it.longitude }.toDoubleArray())
                .putExtra(EXTRA_SPEED_MPS, speedMps)
                .putExtra(EXTRA_LOOP, loop)
                .putExtra(EXTRA_REVERSE, reverse)
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            send(context, ACTION_STOP)
        }

        fun pause(context: Context) = send(context, ACTION_PAUSE)

        fun resume(context: Context) = send(context, ACTION_RESUME)

        fun rewind(context: Context) = send(context, ACTION_REWIND)

        fun fastForward(context: Context) = send(context, ACTION_FAST_FORWARD)

        fun setRate(context: Context, rate: Double) {
            context.startService(
                Intent(context, MockLocationService::class.java)
                    .setAction(ACTION_SET_RATE)
                    .putExtra(EXTRA_RATE, rate),
            )
        }

        fun seekProgress(context: Context, progress: Float) {
            context.startService(
                Intent(context, MockLocationService::class.java)
                    .setAction(ACTION_SEEK_PROGRESS)
                    .putExtra(EXTRA_PROGRESS, progress),
            )
        }

        fun holdScan(context: Context, direction: ScanDirection?) {
            context.startService(
                Intent(context, MockLocationService::class.java)
                    .setAction(ACTION_HOLD_SCAN)
                    .putExtra(EXTRA_SCAN_DIRECTION, direction?.name),
            )
        }

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, MockLocationService::class.java).setAction(action))
        }
    }
}
