package io.github.vkrv.pinmover.engine

import io.github.vkrv.pinmover.domain.GeoCoordinate
import io.github.vkrv.pinmover.domain.RouteGeometry
import io.github.vkrv.pinmover.domain.RouteSpeed

enum class ScanDirection {
    Backward,
    Forward,
}

/**
 * One playback session for a route. The in-app sheet, notification, and later
 * overlay all call this controller. It never talks to mock providers.
 *
 * Pause holds the current coordinate. Seek uses 30 seconds of route time at
 * the current rate. Hold-to-scan travels at 4x until [holdScan] is cleared.
 */
class PlaybackController(
    waypoints: List<GeoCoordinate>,
    speedMps: Double,
    loop: Boolean,
    reverse: Boolean = false,
) {
    private val points: List<GeoCoordinate> =
        (if (reverse) waypoints.asReversed() else waypoints).also {
            require(it.size >= 2) { "A route needs at least two waypoints" }
        }
    private val totalDistanceMeters: Double = RouteGeometry.totalDistanceMeters(points)
    val baseSpeedMps: Double = RouteSpeed.clamp(speedMps)
    val loopEnabled: Boolean = loop

    var playing: Boolean = false
        private set
    var paused: Boolean = false
        private set
    var rate: Double = 1.0
        private set
    var scanDirection: ScanDirection? = null
        private set
    var loopCount: Int = 0
        private set
    var distanceAlongMeters: Double = 0.0
        private set

    private var lastTickElapsedMs: Long? = null
    private var pausedBeforeScan: Boolean = false
    private var playingBeforeScan: Boolean = false

    fun play() {
        playing = true
        paused = false
        scanDirection = null
        lastTickElapsedMs = null
    }

    fun restore(
        distanceAlongMeters: Double,
        paused: Boolean,
        rate: Double,
        loopCount: Int,
        playing: Boolean,
    ) {
        this.distanceAlongMeters = if (totalDistanceMeters <= 0.0) {
            0.0
        } else if (loopEnabled) {
            distanceAlongMeters.coerceAtLeast(0.0) % totalDistanceMeters
        } else {
            distanceAlongMeters.coerceIn(0.0, totalDistanceMeters)
        }
        this.paused = paused
        this.rate = if (rate in ALLOWED_RATES) rate else 1.0
        this.loopCount = loopCount.coerceAtLeast(0)
        this.playing = playing || paused
        scanDirection = null
        lastTickElapsedMs = null
    }

    fun pause() {
        if (!playing) return
        paused = true
        scanDirection = null
        lastTickElapsedMs = null
    }

    fun resume() {
        if (!playing) {
            play()
            return
        }
        paused = false
        scanDirection = null
        lastTickElapsedMs = null
    }

    fun setRate(multiplier: Double) {
        require(multiplier in ALLOWED_RATES) { "Rate must be 0.5, 1, 2, or 4" }
        rate = multiplier
    }

    fun seekBy(seconds: Double) {
        val delta = seconds * effectiveSpeedMps()
        moveBy(delta)
        lastTickElapsedMs = null
    }

    fun seekToProgress(progress: Float) {
        distanceAlongMeters = (progress.coerceIn(0f, 1f) * totalDistanceMeters)
        lastTickElapsedMs = null
    }

    fun holdScan(direction: ScanDirection?) {
        if (direction == null) {
            if (scanDirection != null) {
                scanDirection = null
                paused = pausedBeforeScan
                playing = playingBeforeScan || playing
                lastTickElapsedMs = null
            }
            return
        }
        if (scanDirection == null) {
            pausedBeforeScan = paused
            playingBeforeScan = playing
        }
        playing = true
        paused = false
        scanDirection = direction
        lastTickElapsedMs = null
    }

    fun tick(nowElapsedMs: Long): PlaybackFix {
        val previous = lastTickElapsedMs
        lastTickElapsedMs = nowElapsedMs
        if (previous != null && playing) {
            val dtSeconds = ((nowElapsedMs - previous).coerceAtLeast(0L)) / 1_000.0
            val scanning = scanDirection
            when {
                scanning != null -> {
                    val signed = if (scanning == ScanDirection.Forward) 1.0 else -1.0
                    moveBy(signed * SCAN_RATE * baseSpeedMps * dtSeconds)
                }
                !paused -> moveBy(rate * baseSpeedMps * dtSeconds)
            }
        }
        return snapshot()
    }

    fun snapshot(): PlaybackFix {
        val position = RouteGeometry.positionAt(points, distanceAlongMeters)
        val remaining = (totalDistanceMeters - distanceAlongMeters).coerceAtLeast(0.0)
        val moving = playing && !paused && scanDirection == null &&
            (loopEnabled || distanceAlongMeters < totalDistanceMeters)
        val scanning = scanDirection != null
        val speed = when {
            scanning -> (SCAN_RATE * baseSpeedMps).toFloat()
            moving -> (rate * baseSpeedMps).toFloat()
            else -> 0f
        }
        val bearing = if (scanDirection == ScanDirection.Backward) {
            (position.bearingDegrees + 180f) % 360f
        } else {
            position.bearingDegrees
        }
        return PlaybackFix(
            coordinate = position.coordinate,
            bearingDegrees = bearing,
            speedMps = speed,
            distanceAlongMeters = distanceAlongMeters,
            distanceRemainingMeters = remaining,
            totalDistanceMeters = totalDistanceMeters,
            waypointIndex = RouteGeometry.waypointIndexAt(points, distanceAlongMeters),
            waypointCount = points.size,
            progress = if (totalDistanceMeters <= 0.0) {
                0f
            } else {
                (distanceAlongMeters / totalDistanceMeters).toFloat().coerceIn(0f, 1f)
            },
            loopCount = loopCount,
            paused = paused,
            playing = playing,
            rate = rate,
            scanning = scanning,
            finished = !loopEnabled && distanceAlongMeters >= totalDistanceMeters && totalDistanceMeters > 0.0,
        )
    }

    private fun effectiveSpeedMps(): Double = rate * baseSpeedMps

    private fun moveBy(deltaMeters: Double) {
        if (totalDistanceMeters <= 0.0) {
            distanceAlongMeters = 0.0
            return
        }
        var next = distanceAlongMeters + deltaMeters
        if (loopEnabled) {
            while (next > totalDistanceMeters) {
                next -= totalDistanceMeters
                loopCount += 1
            }
            while (next < 0.0) {
                next += totalDistanceMeters
                if (loopCount > 0) loopCount -= 1
            }
        } else {
            next = next.coerceIn(0.0, totalDistanceMeters)
        }
        distanceAlongMeters = next
    }

    companion object {
        const val SEEK_SECONDS = 30.0
        const val SCAN_RATE = 4.0
        val ALLOWED_RATES = setOf(0.5, 1.0, 2.0, 4.0)
    }
}

data class PlaybackFix(
    val coordinate: GeoCoordinate,
    val bearingDegrees: Float,
    val speedMps: Float,
    val distanceAlongMeters: Double,
    val distanceRemainingMeters: Double,
    val totalDistanceMeters: Double,
    val waypointIndex: Int,
    val waypointCount: Int,
    val progress: Float,
    val loopCount: Int,
    val paused: Boolean,
    val playing: Boolean,
    val rate: Double,
    val scanning: Boolean,
    val finished: Boolean,
)
