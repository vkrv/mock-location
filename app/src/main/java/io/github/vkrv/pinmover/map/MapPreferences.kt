package io.github.vkrv.pinmover.map

import android.content.Context
import androidx.core.content.edit
import io.github.vkrv.pinmover.domain.GeoCoordinate

class MapPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun lastPin(): GeoCoordinate? {
        val latitude = prefs.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val longitude = prefs.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null
        return runCatching { GeoCoordinate(latitude, longitude) }.getOrNull()
    }

    fun lastLabel(): String? = prefs.getString(KEY_LABEL, null)?.takeIf { it.isNotBlank() }

    fun savePin(coordinate: GeoCoordinate, label: String?) {
        prefs.edit {
            putString(KEY_LAT, coordinate.latitude.toString())
            putString(KEY_LON, coordinate.longitude.toString())
            if (label.isNullOrBlank()) remove(KEY_LABEL) else putString(KEY_LABEL, label)
        }
    }

    fun recentSearches(): List<String> =
        prefs.getString(KEY_RECENTS, "")
            .orEmpty()
            .split('\u001f')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    fun clear() {
        prefs.edit { this.clear() }
    }

    fun rememberSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val next = (listOf(trimmed) + recentSearches().filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(MAX_RECENTS)
        prefs.edit { putString(KEY_RECENTS, next.joinToString("\u001f")) }
    }

    companion object {
        private const val PREFS = "pinmover_map"
        private const val KEY_LAT = "last_lat"
        private const val KEY_LON = "last_lon"
        private const val KEY_LABEL = "last_label"
        private const val KEY_RECENTS = "recent_searches"
        private const val MAX_RECENTS = 8
    }
}
