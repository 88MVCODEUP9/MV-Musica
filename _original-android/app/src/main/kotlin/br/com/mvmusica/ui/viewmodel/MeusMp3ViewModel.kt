package br.com.mvmusica.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.repository.DownloadedSongsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * State of the "Músicas Baixadas / Meus MP3" page.
 *
 * The list itself already excludes songs whose .mp3 is gone, so a file deleted in
 * the system file manager simply stops being shown.
 */
@HiltViewModel
class MeusMp3ViewModel @Inject constructor(
    private val downloadedSongs: DownloadedSongsRepository
) : ViewModel() {

    val downloads: StateFlow<List<Song>> = downloadedSongs.observeDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    /**
     * One cheap existence check when the page comes back to the foreground, which
     * also finalises the removal from the database (and from playlists/counts).
     */
    fun refresh() {
        viewModelScope.launch { runCatching { downloadedSongs.refresh() } }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}