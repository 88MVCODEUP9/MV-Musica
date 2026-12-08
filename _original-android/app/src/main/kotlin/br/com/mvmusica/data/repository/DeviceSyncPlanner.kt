package br.com.mvmusica.data.repository

import br.com.mvmusica.data.local.Song

/** What a library sync has to do to bring the database in line with the device. */
data class DeviceSyncPlan(
    val toInsert: List<Song>,
    val toUpdate: List<Song>,
    val toDelete: List<String>
)

/**
 * Compares the "device:" rows already stored with what MediaStore reports now.
 *
 * Why not just `INSERT OR REPLACE` everything (the old behaviour)? REPLACE deletes
 * the old row first, which (1) reset favorites and "recently played" on every app
 * start and (2) fired the foreign-key CASCADE that removed the song from every
 * playlist. Here existing rows are only UPDATEd, keeping favorite / last played.
 *
 * Rows missing from [fresh] are deleted, but only when [fresh] is not empty: an
 * empty result usually means "permission not granted", not "no music at all", and
 * must never wipe the user's library and playlists.
 */
fun planDeviceSync(existing: List<Song>, fresh: List<Song>): DeviceSyncPlan {
    val existingById = existing.associateBy { it.id }
    val toInsert = mutableListOf<Song>()
    val toUpdate = mutableListOf<Song>()
    for (song in fresh) {
        val old = existingById[song.id]
        if (old == null) {
            toInsert += song
        } else {
            val merged = song.copy(isFavorite = old.isFavorite, lastPlayedAt = old.lastPlayedAt)
            if (merged != old) toUpdate += merged
        }
    }
    val toDelete = if (fresh.isEmpty()) {
        emptyList()
    } else {
        val freshIds = fresh.mapTo(HashSet()) { it.id }
        existing.filter { it.id !in freshIds }.map { it.id }
    }
    return DeviceSyncPlan(toInsert, toUpdate, toDelete)
}
