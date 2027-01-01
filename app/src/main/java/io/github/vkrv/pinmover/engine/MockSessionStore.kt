package io.github.vkrv.pinmover.engine

import android.content.Context
import io.github.vkrv.pinmover.domain.GeoCoordinate
import org.json.JSONArray
import org.json.JSONObject

/**
 * App-private persisted session record. Step 2 stored only an active flag and
 * a coordinate. Step 8 stores state, mode, route progress, boot count, and
 * the interrupted flag used by recovery UI.
 */
class MockSessionStore(
    context: Context,
) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun read(): SessionRecord {
        val raw = prefs.getString(KEY_RECORD, null)
        if (raw != null) {
            return decode(raw) ?: migrateLegacy()
        }
        return migrateLegacy()
    }

    fun write(record: SessionRecord) {
        // commit() so a crash right after Start still leaves a recoverable record.
        prefs.edit()
            .putString(KEY_RECORD, encode(record))
            .putBoolean(KEY_ACTIVE, record.isLive)
            .commit()
    }

    fun markStarting(record: SessionRecord) {
        write(record.copy(state = SessionState.Starting, interrupted = false, interruptReason = InterruptReason.None))
    }

    fun markRunning(record: SessionRecord) {
        write(record.copy(state = SessionState.Running, interrupted = false, interruptReason = InterruptReason.None))
    }

    fun markStopping() {
        write(read().copy(state = SessionState.Stopping))
    }

    fun markActive(coordinate: GeoCoordinate) {
        val current = read()
        write(
            current.copy(
                state = if (current.state == SessionState.Idle) SessionState.Running else current.state,
                coordinate = coordinate,
            ),
        )
    }

    fun markInterrupted(reason: InterruptReason) {
        write(
            SessionRecord(
                state = SessionState.Idle,
                interrupted = true,
                interruptReason = reason,
            ),
        )
    }

    fun consumeInterrupted(): SessionRecord {
        val current = read()
        if (current.interrupted) {
            write(SessionRecord.IDLE)
        }
        return current
    }

    fun clear() {
        prefs.edit().clear().commit()
    }

    fun wasActive(): Boolean = read().isLive || prefs.getBoolean(KEY_ACTIVE, false)

    private fun migrateLegacy(): SessionRecord {
        if (!prefs.getBoolean(KEY_ACTIVE, false)) {
            return SessionRecord.IDLE
        }
        val latitude = Double.fromBits(prefs.getLong(KEY_LAT, 0L))
        val longitude = Double.fromBits(prefs.getLong(KEY_LON, 0L))
        val coordinate = runCatching { GeoCoordinate(latitude, longitude) }.getOrNull()
        return SessionRecord(
            state = SessionState.Running,
            mode = SessionMode.Fixed,
            coordinate = coordinate,
        )
    }

    companion object {
        private const val PREFS = "pinmover_mock_session"
        private const val KEY_RECORD = "record_json"
        private const val KEY_ACTIVE = "active"
        private const val KEY_LAT = "lat_bits"
        private const val KEY_LON = "lon_bits"

        fun encode(record: SessionRecord): String {
            val json = JSONObject()
            json.put("state", record.state.name)
            json.put("mode", record.mode.name)
            record.coordinate?.let {
                json.put("lat", it.latitude)
                json.put("lon", it.longitude)
            }
            json.put("fusedMockExpected", record.fusedMockExpected)
            json.put("startedAtElapsedRealtime", record.startedAtElapsedRealtime)
            json.put("bootCount", record.bootCount)
            json.put("interrupted", record.interrupted)
            json.put("interruptReason", record.interruptReason.name)
            json.put("routeId", record.routeId)
            json.put("routeName", record.routeName)
            json.put("routeLatitudes", JSONArray(record.routeLatitudes))
            json.put("routeLongitudes", JSONArray(record.routeLongitudes))
            json.put("routeSpeedMps", record.routeSpeedMps)
            json.put("routeLoop", record.routeLoop)
            json.put("routeReverse", record.routeReverse)
            json.put("routeDistanceAlongMeters", record.routeDistanceAlongMeters)
            json.put("routePaused", record.routePaused)
            json.put("routeRate", record.routeRate)
            json.put("routeLoopCount", record.routeLoopCount)
            json.put("routePlaying", record.routePlaying)
            json.put("joystickEnabled", record.joystickEnabled)
            json.put("joystickSpeedMps", record.joystickSpeedMps)
            return json.toString()
        }

        fun decode(raw: String): SessionRecord? = runCatching {
            val json = JSONObject(raw)
            val coordinate = if (json.has("lat") && json.has("lon")) {
                runCatching { GeoCoordinate(json.getDouble("lat"), json.getDouble("lon")) }.getOrNull()
            } else {
                null
            }
            SessionRecord(
                state = enumValueOr(json.optString("state"), SessionState.Idle),
                mode = enumValueOr(json.optString("mode"), SessionMode.Fixed),
                coordinate = coordinate,
                fusedMockExpected = json.optBoolean("fusedMockExpected"),
                startedAtElapsedRealtime = json.optLong("startedAtElapsedRealtime"),
                bootCount = json.optInt("bootCount", -1),
                interrupted = json.optBoolean("interrupted"),
                interruptReason = enumValueOr(json.optString("interruptReason"), InterruptReason.None),
                routeId = json.optLong("routeId"),
                routeName = json.optString("routeName"),
                routeLatitudes = json.optJSONArray("routeLatitudes").toDoubleList(),
                routeLongitudes = json.optJSONArray("routeLongitudes").toDoubleList(),
                routeSpeedMps = json.optDouble("routeSpeedMps", 1.4),
                routeLoop = json.optBoolean("routeLoop"),
                routeReverse = json.optBoolean("routeReverse"),
                routeDistanceAlongMeters = json.optDouble("routeDistanceAlongMeters"),
                routePaused = json.optBoolean("routePaused"),
                routeRate = json.optDouble("routeRate", 1.0),
                routeLoopCount = json.optInt("routeLoopCount"),
                routePlaying = json.optBoolean("routePlaying"),
                joystickEnabled = json.optBoolean("joystickEnabled"),
                joystickSpeedMps = json.optDouble("joystickSpeedMps", 1.4),
            )
        }.getOrNull()

        private inline fun <reified T : Enum<T>> enumValueOr(raw: String, fallback: T): T =
            runCatching { java.lang.Enum.valueOf(T::class.java, raw) }.getOrDefault(fallback)

        private fun JSONArray?.toDoubleList(): List<Double> {
            if (this == null) return emptyList()
            return (0 until length()).map { index -> getDouble(index) }
        }
    }
}
