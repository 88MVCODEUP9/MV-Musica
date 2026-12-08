package br.com.mvmusica.ui.playback

import br.com.mvmusica.data.local.Song

/**
 * Position of [song] inside [queue]. A song that is not part of the queue starts the
 * queue from its first item, exactly as the player always did.
 */
fun startIndexOf(queue: List<Song>, song: Song): Int =
    queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)

/**
 * The queue actually loaded into the player. A tapped song may not be in the list
 * yet (cold start, or right after a download: the Room Flow has not emitted it),
 * so put it first instead of playing an unrelated song from index 0.
 */
fun queueFor(song: Song, queue: List<Song>): List<Song> =
    if (queue.any { it.id == song.id }) queue else listOf(song) + queue

/** The version of [current] that is up to date in [songs] (favorite flag etc.). */
fun liveVersionOf(current: Song?, songs: List<Song>): Song? =
    current?.let { snapshot -> songs.firstOrNull { it.id == snapshot.id } ?: snapshot }
