package br.com.mvmusica.data.repository

import androidx.room.withTransaction
import android.net.Uri
import br.com.mvmusica.data.local.AppDatabase
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.provider.DownloadFileWatcher
import br.com.mvmusica.data.provider.DownloadStorage
import br.com.mvmusica.data.provider.MediaStoreManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Backs the "Músicas Baixadas / Meus MP3" page and every delete of a downloaded MP3.
 *
 * Invariants that keep the list honest:
 *  - a song is only listed while its .mp3 is still on disk (existence is checked
 *    before display, so a file deleted outside the app can never be shown or played);
 *  - [pruneMissing] only *removes* rows and never re-inserts anything, so a deleted
 *    file cannot bounce back into the list by itself;
 *  - covers live in the private cache and die together with the MP3 they belong to;
 *  - a delete also drops the song from playlists, favourites and every count.
 */
@Singleton
class DownloadedSongsRepository @Inject constructor(
    private val database: AppDatabase,
    private val storage: DownloadStorage,
    private val watcher: DownloadFileWatcher,
    private val mediaStoreManager: MediaStoreManager
) {
    private val migrationReady = kotlinx.coroutines.CompletableDeferred<Unit>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val songDao get() = database.songDao()
    private val playlistDao get() = database.playlistDao()

    /** Covers written next to the MP3 by older versions are relocated once per process. */
    @Volatile
    private var legacyArtworkHandled = false

    init {
        // Order matters. The migration has to finish before anything calls
        // pruneMissing(): mid-migration a row still points at the old location while
        // the file has already moved, and pruneMissing would read that as "deleted by
        // the user" and drop the song for good.
        scope.launch {
            try { migrateLegacyDownloads() } finally { migrationReady.complete(Unit) }
            watcher.start()
            // Manual deletion outside the app: re-validate the folder, once.
            launch { watcher.changes.collect { runCatching { refresh() } } }
            // Catches deletions made while the app was not running (single cheap pass).
            runCatching { refresh() }
        }
    }

    /**
     * Downloads used to live under Android/data/, which is wiped on uninstall.
     * Relocates them into the shared folder and repoints their rows. Only the path
     * changes: the existing row already holds the title, duration and cover read
     * from the file itself.
     */
    private suspend fun migrateLegacyDownloads() {
        val moved = mutableListOf<Pair<String, Uri>>()
        runCatching { storage.migrateLegacyDownloads { moved.addAll(it) } }
        if (moved.isEmpty()) return
        moved.forEach { (id, file) ->
            songDao.getSongById(id)?.let { existing ->
                songDao.updateSong(existing.copy(path = file.toString()))
            }
        }
    }

    suspend fun syncPublicSongs(fresh: List<Song>) {
        migrationReady.await()
        val existing = songDao.getDownloadedSongs()
        val byId = existing.associateBy { it.id }
        val plan = planDeviceSync(existing, fresh.map { song ->
            val oldCover = byId[song.id]?.artworkUri
            song.copy(artworkUri = oldCover?.takeIf { it.startsWith("file://") && java.io.File(Uri.parse(it).path.orEmpty()).isFile } ?: song.artworkUri)
        })
        songDao.insertNewSongs(plan.toInsert)
        if (plan.toUpdate.isNotEmpty()) songDao.updateSongs(plan.toUpdate)
        // planDeviceSync deliberately computes deletions; dropping them here left
        // stale rows in the library (and playable songs whose file is gone).
        if (plan.toDelete.isNotEmpty()) {
            val staleIds = plan.toDelete.toHashSet()
            forget(existing.filter { it.id in staleIds })
        }
    }

    suspend fun refresh() {
        syncPublicSongs(mediaStoreManager.getLocalSongs().filter { it.isDownload })
        pruneMissing()
    }

    /** Downloads whose .mp3 still exists, newest first. */
    fun observeDownloads(): Flow<List<Song>> = songDao.observeDownloadedSongs()
        .map { songs -> songs.filter { runCatching { isListedDownload(it) }.getOrDefault(true) } }
        .flowOn(Dispatchers.IO)

    /** How many MP3s are available, for the "Meus MP3" summary on the download page. */
    fun observeDownloadCount(): Flow<Int> = observeDownloads()
        .map { it.size }
        .distinctUntilChanged()

    /**
     * Cheap existence pass: forgets rows whose file is gone (and cleans their covers).
     * Safe to call as often as needed — it never inserts, and it is a no-op when
     * everything on disk is already in the database.
     *
     * Loop safety: the files deleted here all live in the private artwork cache,
     * never inside the watched download folder, so this pass can never trigger the
     * watcher that calls it again.
     */
    suspend fun pruneMissing(): Int = withContext(Dispatchers.IO) {
        migrationReady.await()
        val (alive, missing) = songDao.getDownloadedSongs().partition { storage.hasAudioFile(it) }

        if (missing.isNotEmpty()) {
            missing.forEach { song -> storage.audioFileOf(song)?.let(storage::deleteArtwork) }
            forget(missing)
        }
        adoptLegacyArtwork(alive)
        // Keep the actual file referenced by each row. The cover name is allowed
        // to differ from the published MP3 name because downloads are staged in a
        // private UUID directory and two equal titles must remain independent.
        storage.purgeOrphanArtwork(alive.mapNotNull { artworkNameOf(it) }.toSet())
        missing.size
    }

    /**
     * Deletes the .mp3, its cover and every trace of the song (playlists included).
     * Refuses anything that is not an app download, so a device file can never be
     * removed from here. Returns false when nothing was deleted.
     */
    suspend fun delete(song: Song): Boolean = withContext(Dispatchers.IO) {
        if (!song.isDownload) return@withContext false
        if (!storage.deleteAudioFile(song)) return@withContext false
        forget(listOf(song))
        songDao.getSongById(song.id) == null
    }

    /** A download is listed only if it is an app download of type .mp3 that still exists. */
    private fun isListedDownload(song: Song): Boolean =
        song.isDownload && storage.hasAudioFile(song)

    private fun artworkNameOf(song: Song): String? {
        val raw = song.artworkUri?.takeIf { it.startsWith("file://") } ?: return null
        return Uri.parse(raw).path?.let { File(it) }?.takeIf { it.parentFile == storage.artworkDirectory }?.name
    }

    /** Removes rows (and their playlist links) in a single transaction. */
    private suspend fun forget(songs: List<Song>) {
        if (songs.isEmpty()) return
        database.withTransaction {
            songs.forEach { song ->
                playlistDao.removeSongFromEverywhere(song.id)
                songDao.deleteSong(song.id)
            }
        }
    }

    /**
     * One-shot migration of covers stored next to the MP3 into the private cache, so
     * already downloaded songs also obey the "hidden artwork" rule. Best effort: a
     * failure just leaves the old uri in place, which still renders.
     */
    private suspend fun adoptLegacyArtwork(songs: List<Song>) {
        if (legacyArtworkHandled) return
        legacyArtworkHandled = true
        songs.forEach { song ->
            val legacyUri = song.artworkUri ?: return@forEach
            val audioFile = storage.audioFileOf(song) ?: return@forEach
            val movedUri = storage.migrateLegacyArtwork(audioFile, legacyUri) ?: return@forEach
            if (movedUri != legacyUri) songDao.updateSong(song.copy(artworkUri = movedUri))
        }
    }

    private companion object {
        const val MP3_EXTENSION = ".mp3"
    }
}
