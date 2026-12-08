package br.com.mvmusica.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.repository.DownloadedSongsRepository
import br.com.mvmusica.data.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BibliotecaViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val downloadedSongs: DownloadedSongsRepository
) : ViewModel() {
    val songs = libraryRepository.getAllSongs()
    val favorites = libraryRepository.getFavorites()
    val recentlyPlayed = libraryRepository.getRecentlyPlayed()

    fun syncSongs(onComplete: ((Int) -> Unit)? = null) {
        viewModelScope.launch {
            val count = runCatching { libraryRepository.syncLocalSongs() }.getOrDefault(0)
            onComplete?.invoke(count)
        }
    }

    fun search(query: String): Flow<List<Song>> = libraryRepository.search(query)

    fun markPlayed(song: Song) {
        viewModelScope.launch { libraryRepository.markPlayed(song) }
    }

    fun toggleFavorite(song: Song) {
        viewModelScope.launch { libraryRepository.toggleFavorite(song) }
    }

    /**
     * Deletes a downloaded MP3 for good: file, cover and database row, so the song
     * leaves every list, playlist and count at once.
     */
    fun deleteDownloadedSong(song: Song) {
        viewModelScope.launch { downloadedSongs.delete(song) }
    }
}
