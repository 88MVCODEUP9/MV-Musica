package br.com.mvmusica.data.repository

import br.com.mvmusica.data.local.Playlist
import br.com.mvmusica.data.local.PlaylistDao
import br.com.mvmusica.data.local.PlaylistSongCrossRef
import br.com.mvmusica.data.local.PlaylistWithSongs
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PlaylistRepository @Inject constructor(private val dao: PlaylistDao) {
    fun playlists(): Flow<List<PlaylistWithSongs>> = dao.observeAll()
    suspend fun create(name: String) { cleanPlaylistName(name)?.let { dao.create(Playlist(name = it)) } }
    suspend fun rename(playlist: Playlist, name: String) { cleanPlaylistName(name)?.let { dao.rename(playlist.id, it) } }
    suspend fun delete(playlist: Playlist) = dao.delete(playlist)
    suspend fun addSong(playlistId: Long, songId: String) = dao.addSong(PlaylistSongCrossRef(playlistId, songId))
    suspend fun removeSong(playlistId: Long, songId: String) = dao.removeSong(playlistId, songId)
}
