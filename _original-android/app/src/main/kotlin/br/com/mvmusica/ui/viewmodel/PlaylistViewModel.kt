package br.com.mvmusica.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.mvmusica.data.local.Playlist
import br.com.mvmusica.data.repository.PlaylistRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PlaylistViewModel @Inject constructor(private val repository: PlaylistRepository) : ViewModel() {
    val playlists = repository.playlists()
    fun create(name: String) = viewModelScope.launch { repository.create(name) }
    fun rename(playlist: Playlist, name: String) = viewModelScope.launch { repository.rename(playlist, name) }
    fun delete(playlist: Playlist) = viewModelScope.launch { repository.delete(playlist) }
    fun addSong(playlistId: Long, songId: String) = viewModelScope.launch { repository.addSong(playlistId, songId) }
    fun removeSong(playlistId: Long, songId: String) = viewModelScope.launch { repository.removeSong(playlistId, songId) }
}
