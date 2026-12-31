package io.github.vkrv.pinmover.data

import androidx.room.migration.Migration

/**
 * Schema migrations for [PlacesDatabase]. Version 1 is the first schema, so
 * this list is empty. Later versions must add a [Migration] here and must not
 * enable destructive fallback.
 */
object PlacesMigrations {
    val ALL: Array<Migration> = emptyArray()

    fun registeredFromVersions(): Set<Int> = ALL.map { it.startVersion }.toSet()

    fun coversUpgrade(fromVersion: Int, toVersion: Int): Boolean {
        if (fromVersion >= toVersion) return true
        var current = fromVersion
        val byStart = ALL.associateBy { it.startVersion }
        while (current < toVersion) {
            val step = byStart[current] ?: return false
            if (step.endVersion <= current) return false
            current = step.endVersion
        }
        return current == toVersion
    }
}
