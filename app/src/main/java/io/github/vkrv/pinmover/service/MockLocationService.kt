package io.github.vkrv.pinmover.service

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import io.github.vkrv.pinmover.R
import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.engine.BootIdentity
import io.github.vkrv.pinmover.engine.InterruptReason
import io.github.vkrv.pinmover.engine.JoystickController
import io.github.vkrv.pinmover.engine.JoystickStore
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
import io.github.vkrv.pinmover.engine.SessionHealth
import io.github.vkrv.pinmover.engine.SessionHealthIssue
import io.github.vkrv.pinmover.engine.SessionMode
import io.github.vkrv.pinmover.engine.SessionRecord
import io.github.vkrv.pinmover.engine.SessionRestorePolicy
import io.github.vkrv.pinmover.engine.SessionState
import io.github.vkrv.pinmover.engine.StickyRestartAction
import io.github.vkrv.pinmover.setup.AndroidSetupChecker
import io.github.vkrv.pinmover.overlay.OverlayDump
import io.github.vkrv.pinmover.overlay.OverlayPreferences
import io.github.vkrv.pinmover.overlay.SessionOverlayController

/**
 * Foreground service that keeps feeding the chosen coordinate while mocking.
 *
 * Started only from an explicit user action in [io.github.vkrv.pinmover.MainActivity]
 * or, when a location foreground-service start is legal, from the Quick
 * Settings tile. Stop removes test providers and fused mock mode so the real
 * location returns. Route playback and joystick movement stay on this same
 * 1 Hz loop. Floating overlays are hosted here so they survive leaving the
 * activity and rotating the screen.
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
    private lateinit var overlayPreferences: OverlayPreferences
    private lateinit var setupChecker: AndroidSetupChecker
    private var overlays: SessionOverlayController? = null
    private var playback: PlaybackController? = null
    private var joystick: JoystickController? = null
    private var routeName: String = ""
    private var routeId: Long = 0L
    private var routeReverse: Boolean = false
    private var lastFix: PlaybackFix? = null
    private var userStopRequested = false
    private var sessionMode: SessionMode = SessionMode.Fixed

    private val tick = object : Runnable {
        override fun run() {
            val activeEngine = engine ?: return
            try {
                when (currentHealth()) {
                    SessionHealthIssue.MockAppRevoked -> {
                        handleSecurityFailure()
                        return
                    }
                    SessionHealthIssue.LocationPermissionLost -> {
                        handlePermissionLoss()
                        return
                    }
                    SessionHealthIssue.DeviceLocationOff -> {
                        handleLocationOff()
                        return
                    }
                    SessionHealthIssue.Healthy -> Unit
                }
                val sample = nextSample()
                activeEngine.pushOnce(sample.coordinate, sample.speedMps, sample.bearingDegrees)
                coordinate = sample.coordinate
                persistRunning()
                MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(sample.coordinate))
                MockEngineStore.onEvent(
                    MockEngineEvent.FusedMockChanged(fusedMockActive = activeEngine.fusedMockActive),
                )
                updateNotification()
                overlays?.refresh()
            } catch (error: SecurityException) {
                handleSecurityFailure()
                return
            } catch (error: Exception) {
                MockEngineStore.onEvent(MockEngineEvent.StopRequested)
                cleanupEngine(clearSession = true)
                sessionStore.markInterrupted(InterruptReason.ResumeFailed)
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
        overlayPreferences = OverlayPreferences(this)
        setupChecker = AndroidSetupChecker(this)
        overlays = SessionOverlayController(this)
        OverlayDump.clear(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == null) {
            return handleStickyRestart()
        }
        when (intent.action) {
            ACTION_STOP -> {
                userStopRequested = true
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
            ACTION_RESUME_SESSION -> resumeFromRecord(sessionStore.read())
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
            ACTION_JOYSTICK_START -> worker.post { startJoystick() }
            ACTION_JOYSTICK_VECTOR -> {
                val x = intent.getFloatExtra(EXTRA_VECTOR_X, 0f)
                val y = intent.getFloatExtra(EXTRA_VECTOR_Y, 0f)
                worker.post { joystick?.setVector(x, y) }
            }
            ACTION_JOYSTICK_SPEED -> {
                val speed = intent.getDoubleExtra(EXTRA_SPEED_MPS, overlayPreferences.defaultSpeedMps)
                worker.post {
                    overlayPreferences.defaultSpeedMps = speed
                    joystick?.setSpeed(speed)
                    joystick?.snapshot()?.let { JoystickStore.publish(it, playback != null) }
                    overlays?.refresh()
                }
            }
            ACTION_JOYSTICK_CLOSE -> worker.post { closeJoystick(convertToFixed = true) }
            ACTION_RESUME_ROUTE -> worker.post { resumeRouteFromJoystick() }
            ACTION_SHOW_CONTROLS -> {
                overlayPreferences.widgetClosed = false
                overlays?.refresh()
                updateNotification()
            }
            ACTION_OVERLAYS_CHANGED -> {
                overlays?.rebuild()
                updateNotification()
            }
            else -> stopSelf()
        }
        return if (sessionStore.read().isLive || engine != null) START_STICKY else START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        overlays?.onConfigurationChanged()
    }

    override fun onDestroy() {
        worker.removeCallbacksAndMessages(null)
        overlays?.destroy()
        OverlayDump.clear(this)
        val keepRecord = !userStopRequested && sessionStore.read().isLive
        cleanupEngine(clearSession = !keepRecord)
        if (!keepRecord &&
            (
                MockEngineStore.current() is MockEngineStatus.Running ||
                    MockEngineStore.current() is MockEngineStatus.Starting ||
                    MockEngineStore.current() is MockEngineStatus.Stopping
                )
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
        closeJoystick(convertToFixed = false)
        sessionMode = SessionMode.Fixed
        userStopRequested = false
        if (MockEngineStore.current() is MockEngineStatus.Running) {
            coordinate = target
            persistRunning()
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
        routeReverse = reverse
        sessionMode = SessionMode.Route
        userStopRequested = false
        closeJoystick(convertToFixed = false)
        overlayPreferences.widgetClosed = false
        overlayPreferences.widgetCollapsed = false
        overlayPreferences.joystickCollapsed = false
        val controller = PlaybackController(waypoints, speed, loop, reverse).also {
            it.play()
            playback = it
        }
        val first = controller.tick(SystemClock.elapsedRealtime())
        lastFix = first
        PlaybackStore.attach(controller, routeName, routeId)
        sessionStore.write(
            currentRecord(first.coordinate, SessionState.Starting).copy(
                routeLatitudes = waypoints.map { it.latitude },
                routeLongitudes = waypoints.map { it.longitude },
                routeReverse = reverse,
                routeSpeedMps = speed,
                routeLoop = loop,
            ),
        )
        if (MockEngineStore.current() is MockEngineStatus.Running) {
            coordinate = first.coordinate
            persistRunning()
            startInForeground(first.coordinate)
            worker.post {
                try {
                    engine?.pushOnce(first.coordinate, first.speedMps, first.bearingDegrees)
                    MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(first.coordinate))
                    overlays?.refresh()
                } catch (error: SecurityException) {
                    handleSecurityFailure()
                }
            }
            return
        }
        beginSession(first.coordinate) { started ->
            started.start(first.coordinate, first.speedMps, first.bearingDegrees)
        }
        overlays?.refresh()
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
        persistStarting(target)
        renewWakeLock()
        worker.post {
            try {
                val started = MockLocationEngine(this).also { engine = it }
                startEngine(started)
                lastEmitElapsedMs = SystemClock.elapsedRealtime()
                persistRunning(fusedMockExpected = started.fusedMockActive)
                MockEngineStore.onEvent(
                    MockEngineEvent.StartSucceeded(fusedMockActive = started.fusedMockActive),
                )
                overlays?.refresh()
                worker.postDelayed(tick, schedule.intervalMs)
            } catch (error: SecurityException) {
                handleSecurityFailure()
            } catch (error: Exception) {
                cleanupEngine(clearSession = true)
                MockEngineStore.onEvent(
                    MockEngineEvent.StartFailed(error.message ?: "Could not start mock location"),
                )
                stopForegroundAndSelf()
            }
        }
    }

    private fun nextSample(): MotionSample {
        val stick = joystick
        if (stick != null) {
            val fix = stick.tick(SystemClock.elapsedRealtime())
            JoystickStore.publish(fix, routePausedForJoystick = playback != null)
            coordinate = fix.coordinate
            return MotionSample(fix.coordinate, fix.speedMps, fix.bearingDegrees)
        }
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
        if (joystick != null) return
        block(controller)
        val fix = controller.snapshot()
        lastFix = fix
        PlaybackStore.publish(routeName, routeId, fix)
        coordinate = fix.coordinate
        try {
            engine?.pushOnce(fix.coordinate, fix.speedMps, fix.bearingDegrees)
            MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(fix.coordinate))
            updateNotification()
            overlays?.refresh()
        } catch (error: SecurityException) {
            handleSecurityFailure()
        }
    }

    private fun startJoystick() {
        val start = coordinate ?: return
        playback?.pause()
        playback?.snapshot()?.let { lastFix = it; PlaybackStore.publish(routeName, routeId, it) }
        val controller = JoystickController(start, overlayPreferences.defaultSpeedMps)
        joystick = controller
        overlayPreferences.joystickEnabled = true
        sessionMode = SessionMode.Joystick
        persistRunning()
        JoystickStore.publish(controller.snapshot(), routePausedForJoystick = playback != null)
        try {
            engine?.pushOnce(start, 0f, 0f)
            updateNotification()
            overlays?.refresh()
        } catch (error: SecurityException) {
            handleSecurityFailure()
        }
    }

    private fun closeJoystick(convertToFixed: Boolean) {
        val held = joystick?.coordinate ?: coordinate
        joystick?.hold()
        joystick = null
        JoystickStore.clear()
        overlayPreferences.joystickEnabled = false
        overlayPreferences.joystickCollapsed = false
        if (convertToFixed && held != null) {
            playback = null
            lastFix = null
            PlaybackStore.clear()
            coordinate = held
            sessionMode = SessionMode.Fixed
            persistRunning()
            try {
                engine?.pushOnce(held, 0f, 0f)
                MockEngineStore.onEvent(MockEngineEvent.CoordinateUpdated(held))
            } catch (error: SecurityException) {
                handleSecurityFailure()
            }
        }
        updateNotification()
        overlays?.refresh()
    }

    private fun resumeRouteFromJoystick() {
        val controller = playback ?: return
        joystick?.hold()
        joystick = null
        JoystickStore.clear()
        overlayPreferences.joystickEnabled = false
        sessionMode = SessionMode.Route
        controller.resume()
        val fix = controller.snapshot()
        lastFix = fix
        PlaybackStore.publish(routeName, routeId, fix)
        coordinate = fix.coordinate
        try {
            engine?.pushOnce(fix.coordinate, fix.speedMps, fix.bearingDegrees)
            updateNotification()
            overlays?.refresh()
        } catch (error: SecurityException) {
            handleSecurityFailure()
        }
    }

    private fun stopMocking() {
        userStopRequested = true
        sessionStore.markStopping()
        MockEngineStore.onEvent(MockEngineEvent.StopRequested)
        worker.post {
            worker.removeCallbacks(tick)
            cleanupEngine(clearSession = true)
            Handler(Looper.getMainLooper()).post {
                MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
                stopForegroundAndSelf()
            }
        }
    }

    private fun handleSecurityFailure() {
        worker.removeCallbacks(tick)
        cleanupEngine(clearSession = true)
        sessionStore.markInterrupted(InterruptReason.MockAppRevoked)
        val current = MockEngineStore.current()
        if (current is MockEngineStatus.Starting) {
            MockEngineStore.onEvent(MockEngineEvent.StartFailedNotMockApp)
        } else {
            MockEngineStore.onEvent(MockEngineEvent.MockAppRevoked)
        }
        stopForegroundAndSelf()
    }

    private fun handlePermissionLoss() {
        worker.removeCallbacks(tick)
        cleanupEngine(clearSession = true)
        sessionStore.markInterrupted(InterruptReason.PermissionLost)
        MockEngineStore.onEvent(MockEngineEvent.StopRequested)
        MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
        stopForegroundAndSelf()
    }

    private fun handleLocationOff() {
        worker.removeCallbacks(tick)
        cleanupEngine(clearSession = true)
        sessionStore.markInterrupted(InterruptReason.LocationOff)
        MockEngineStore.onEvent(MockEngineEvent.StopRequested)
        MockEngineStore.onEvent(MockEngineEvent.StopCompleted)
        stopForegroundAndSelf()
    }

    private fun handleStickyRestart(): Int {
        val record = sessionStore.read()
        val canStart = setupChecker.isMockLocationAppSelected() &&
            setupChecker.snapshot(null).coarseLocationGranted &&
            setupChecker.isDeviceLocationEnabled()
        return when (
            SessionRestorePolicy.onStickyRestart(
                record = record,
                currentBootCount = BootIdentity.bootCount(this),
                currentElapsedRealtime = BootIdentity.elapsedRealtime(),
                canStartLocationForeground = canStart,
            )
        ) {
            StickyRestartAction.Resume -> {
                resumeFromRecord(record)
                START_STICKY
            }
            StickyRestartAction.CleanupAndStop -> {
                val coordinate = record.coordinate
                if (coordinate != null) {
                    try {
                        startInForeground(coordinate)
                    } catch (_: Exception) {
                        // Cleanup still runs if the foreground start is rejected.
                    }
                }
                cleanupEngine(clearSession = true)
                if (record.isLive) {
                    sessionStore.markInterrupted(InterruptReason.ResumeFailed)
                }
                stopForegroundAndSelf()
                START_NOT_STICKY
            }
        }
    }

    private fun resumeFromRecord(record: SessionRecord) {
        val target = record.coordinate ?: record.routeWaypoints().firstOrNull()
        if (target == null || !record.isLive) {
            cleanupEngine(clearSession = true)
            sessionStore.markInterrupted(InterruptReason.ResumeFailed)
            stopSelf()
            return
        }
        userStopRequested = false
        sessionMode = record.mode
        routeName = record.routeName
        routeId = record.routeId
        routeReverse = record.routeReverse
        if (record.mode == SessionMode.Route || record.routeWaypoints().size >= 2) {
            val waypoints = record.routeWaypoints()
            if (waypoints.size >= 2) {
                val controller = PlaybackController(
                    waypoints,
                    record.routeSpeedMps,
                    record.routeLoop,
                    record.routeReverse,
                ).also {
                    it.restore(
                        distanceAlongMeters = record.routeDistanceAlongMeters,
                        paused = record.routePaused,
                        rate = record.routeRate,
                        loopCount = record.routeLoopCount,
                        playing = record.routePlaying || record.mode == SessionMode.Route,
                    )
                    if (record.routePaused) it.pause()
                    playback = it
                }
                val snapshot = controller.snapshot()
                lastFix = snapshot
                PlaybackStore.attach(controller, routeName, routeId)
                PlaybackStore.publish(routeName, routeId, snapshot)
            }
        }
        if (record.mode == SessionMode.Joystick || record.joystickEnabled) {
            joystick = JoystickController(target, record.joystickSpeedMps)
            overlayPreferences.joystickEnabled = true
            playback?.pause()
        }
        if (engine != null && MockEngineStore.current() is MockEngineStatus.Running) {
            coordinate = target
            persistRunning()
            startInForeground(target)
            return
        }
        beginSession(target) { started ->
            val speed = lastFix?.speedMps ?: 0f
            val bearing = lastFix?.bearingDegrees ?: 0f
            started.start(target, speed, bearing)
        }
    }

    private fun currentHealth(): SessionHealthIssue {
        val facts = setupChecker.snapshot(null)
        return SessionHealth.evaluate(
            mockAppSelected = facts.mockLocationAppSelected,
            coarseLocationGranted = facts.coarseLocationGranted,
            deviceLocationEnabled = facts.deviceLocationEnabled,
        )
    }

    private fun persistStarting(target: GeoCoordinate) {
        sessionStore.markStarting(currentRecord(target, SessionState.Starting))
    }

    private fun persistRunning(fusedMockExpected: Boolean = engine?.fusedMockActive == true) {
        val target = coordinate ?: return
        sessionStore.markRunning(currentRecord(target, SessionState.Running, fusedMockExpected))
    }

    private fun currentRecord(
        target: GeoCoordinate,
        state: SessionState,
        fusedMockExpected: Boolean = engine?.fusedMockActive == true,
    ): SessionRecord {
        val existing = sessionStore.read()
        val routePoints = playbackWaypoints()
        val fix = lastFix ?: playback?.snapshot()
        return SessionRecord(
            state = state,
            mode = sessionMode,
            coordinate = target,
            fusedMockExpected = fusedMockExpected,
            startedAtElapsedRealtime = existing.startedAtElapsedRealtime.takeIf { it > 0L }
                ?: BootIdentity.elapsedRealtime(),
            bootCount = existing.bootCount.takeIf { it >= 0 } ?: BootIdentity.bootCount(this),
            routeId = routeId,
            routeName = routeName,
            routeLatitudes = routePoints.map { it.latitude },
            routeLongitudes = routePoints.map { it.longitude },
            routeSpeedMps = playback?.baseSpeedMps ?: existing.routeSpeedMps,
            routeLoop = playback?.loopEnabled ?: existing.routeLoop,
            routeReverse = routeReverse,
            routeDistanceAlongMeters = fix?.distanceAlongMeters ?: existing.routeDistanceAlongMeters,
            routePaused = fix?.paused ?: existing.routePaused,
            routeRate = fix?.rate ?: existing.routeRate,
            routeLoopCount = fix?.loopCount ?: existing.routeLoopCount,
            routePlaying = fix?.playing ?: existing.routePlaying,
            joystickEnabled = joystick != null,
            joystickSpeedMps = joystick?.speedMps ?: overlayPreferences.defaultSpeedMps,
        )
    }

    private fun playbackWaypoints(): List<io.github.vkrv.pinmover.domain.GeoCoordinate> {
        val stored = sessionStore.read().routeWaypoints()
        if (stored.size >= 2) return stored
        return emptyList()
    }

    @SuppressLint("NewApi")
    override fun onTimeout(startId: Int) {
        stopMocking()
    }

    @SuppressLint("NewApi")
    override fun onTimeout(startId: Int, fgsType: Int) {
        stopMocking()
    }

    private fun cleanupEngine(clearSession: Boolean = true) {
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
        joystick = null
        PlaybackStore.clear()
        JoystickStore.clear()
        overlayPreferences.clearSessionUi()
        overlays?.destroy()
        if (clearSession) {
            sessionStore.clear()
        }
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
            MockNotificationFactory.NOTIFICATION_ID,
            MockNotificationFactory.build(this, target, routeName, lastFix),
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
        manager.notify(
            MockNotificationFactory.NOTIFICATION_ID,
            MockNotificationFactory.build(this, target, routeName, lastFix),
        )
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            MockNotificationFactory.CHANNEL_ID,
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
        const val ACTION_RESUME_SESSION = "io.github.vkrv.pinmover.action.RESUME_MOCK"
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
        const val ACTION_JOYSTICK_START = "io.github.vkrv.pinmover.action.JOYSTICK_START"
        const val ACTION_JOYSTICK_VECTOR = "io.github.vkrv.pinmover.action.JOYSTICK_VECTOR"
        const val ACTION_JOYSTICK_SPEED = "io.github.vkrv.pinmover.action.JOYSTICK_SPEED"
        const val ACTION_JOYSTICK_CLOSE = "io.github.vkrv.pinmover.action.JOYSTICK_CLOSE"
        const val ACTION_RESUME_ROUTE = "io.github.vkrv.pinmover.action.RESUME_ROUTE_FROM_JOYSTICK"
        const val ACTION_SHOW_CONTROLS = "io.github.vkrv.pinmover.action.SHOW_CONTROLS"
        const val ACTION_OVERLAYS_CHANGED = "io.github.vkrv.pinmover.action.OVERLAYS_CHANGED"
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
        const val EXTRA_VECTOR_X = "vector_x"
        const val EXTRA_VECTOR_Y = "vector_y"
        private const val WAKE_LOCK_TAG = "pinmover:mock-session"
        private const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L

        fun start(context: Context, coordinate: GeoCoordinate) {
            MockSessionStore(context).markStarting(
                SessionRecord(
                    state = SessionState.Starting,
                    mode = SessionMode.Fixed,
                    coordinate = coordinate,
                    startedAtElapsedRealtime = BootIdentity.elapsedRealtime(),
                    bootCount = BootIdentity.bootCount(context),
                ),
            )
            val intent = Intent(context, MockLocationService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_LATITUDE, coordinate.latitude)
                .putExtra(EXTRA_LONGITUDE, coordinate.longitude)
            ContextCompat.startForegroundService(context, intent)
        }

        fun resumePersisted(context: Context) {
            val intent = Intent(context, MockLocationService::class.java).setAction(ACTION_RESUME_SESSION)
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
            MockSessionStore(context).markStarting(
                SessionRecord(
                    state = SessionState.Starting,
                    mode = SessionMode.Route,
                    coordinate = waypoints.first(),
                    startedAtElapsedRealtime = BootIdentity.elapsedRealtime(),
                    bootCount = BootIdentity.bootCount(context),
                    routeId = routeId,
                    routeName = name,
                    routeLatitudes = waypoints.map { it.latitude },
                    routeLongitudes = waypoints.map { it.longitude },
                    routeSpeedMps = speedMps,
                    routeLoop = loop,
                    routeReverse = reverse,
                    routePlaying = true,
                ),
            )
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

        fun startJoystick(context: Context) = send(context, ACTION_JOYSTICK_START)

        fun joystickVector(context: Context, x: Float, y: Float) {
            context.startService(
                Intent(context, MockLocationService::class.java)
                    .setAction(ACTION_JOYSTICK_VECTOR)
                    .putExtra(EXTRA_VECTOR_X, x)
                    .putExtra(EXTRA_VECTOR_Y, y),
            )
        }

        fun joystickSpeed(context: Context, speedMps: Double) {
            context.startService(
                Intent(context, MockLocationService::class.java)
                    .setAction(ACTION_JOYSTICK_SPEED)
                    .putExtra(EXTRA_SPEED_MPS, speedMps),
            )
        }

        fun closeJoystick(context: Context) = send(context, ACTION_JOYSTICK_CLOSE)

        fun resumeRouteFromJoystick(context: Context) = send(context, ACTION_RESUME_ROUTE)

        fun notifyOverlaysChanged(context: Context) = send(context, ACTION_OVERLAYS_CHANGED)

        private fun send(context: Context, action: String) {
            context.startService(Intent(context, MockLocationService::class.java).setAction(action))
        }
    }
}
