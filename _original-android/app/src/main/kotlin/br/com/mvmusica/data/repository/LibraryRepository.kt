package br.com.mvmusica.data.repository

import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.local.SongDao
import br.com.mvmusica.data.provider.MediaStoreManager
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class LibraryRepository @Inject constructor(
    private val songDao: SongDao,
    private val mediaStoreManager: MediaStoreManager,
    private val downloadedSongs: DownloadedSongsRepository
) {
    /** Inserts a download or refreshes its file metadata without losing user state. */
    suspend fun addSong(song: Song) {
        songDao.insertNewSongs(listOf(song))
        songDao.updateDownloadedSongFile(
            id = song.id,
            path = song.path,
            title = song.title,
            artist = song.artist,
            durationMs = song.durationMs,
            artworkUri = song.artworkUri
        )
    }
    suspend fun addSongs(songs: List<Song>) = songDao.insertSongs(songs)
    fun getAllSongs(): Flow<List<Song>> = songDao.getAllSongs()
    fun getFavorites(): Flow<List<Song>> = songDao.getFavorites()
    fun getRecentlyPlayed(): Flow<List<Song>> = songDao.getRecentlyPlayed()
    fun search(query: String): Flow<List<Song>> = songDao.search(query)

    suspend fun toggleFavorite(song: Song) = songDao.toggleFavorite(song.id)
    suspend fun markPlayed(song: Song) = songDao.markPlayed(song.id, System.currentTimeMillis())

    // The scan is triggered from several places at once (app start, resume, permission
    // result, manual refresh). One at a time keeps the database consistent.
    private val syncMutex = Mutex()

    suspend fun syncLocalSongs(): Int = syncMutex.withLock {
        val songs = mediaStoreManager.getLocalSongs()
        val plan = planDeviceSync(songDao.getDeviceSongs(), songs.filterNot { it.isDownload })
        downloadedSongs.syncPublicSongs(songs.filter { it.isDownload })
        if (plan.toInsert.isNotEmpty()) songDao.insertNewSongs(plan.toInsert)
        if (plan.toUpdate.isNotEmpty()) songDao.updateSongs(plan.toUpdate)
        plan.toDelete.forEach { songDao.deleteSong(it) }
        songs.size
    }
}
