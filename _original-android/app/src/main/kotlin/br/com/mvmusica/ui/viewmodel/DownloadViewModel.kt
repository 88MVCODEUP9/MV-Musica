package br.com.mvmusica.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.repository.DownloadRepository
import br.com.mvmusica.data.repository.DownloadedSongsRepository
import br.com.mvmusica.data.repository.LibraryRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadUiState(
    val downloading: Boolean = false,
    val updatingTools: Boolean = false,
    val progress: Int = 0,
    val etaSeconds: Long = 0L,
    val error: String? = null,
    val toolsMessage: String? = null,
    val toolsUpdateFailed: Boolean = false,
    val completedSong: Song? = null
)

@HiltViewModel
class DownloadViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    private val libraryRepository: LibraryRepository,
    private val downloadedSongs: DownloadedSongsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(DownloadUiState())
    val state: StateFlow<DownloadUiState> = _state.asStateFlow()
    @Volatile private var activeProcessId: String? = null

    /** How many MP3s the "Meus MP3" page currently lists (already checked on disk). */
    val downloadCount: StateFlow<Int> = downloadedSongs.observeDownloadCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), 0)

    fun downloadUrl(rawUrl: String) {
        val url = rawUrl.trim()
        if (_state.value.downloading || _state.value.updatingTools) return
        if (url.isBlank()) {
            _state.value = DownloadUiState(error = "Cole o link de um vídeo do YouTube.")
            return
        }
        _state.value = DownloadUiState(downloading = true)
        val job = viewModelScope.launch {
            try {
                val song = downloadRepository.download(
                    url,
                    onProgress = { progress, eta ->
                        _state.value = _state.value.copy(progress = progress, etaSeconds = eta)
                    },
                    onProcessId = { activeProcessId = it }
                )
                libraryRepository.addSong(song)
                _state.value = DownloadUiState(progress = 100, completedSong = song)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _state.value = DownloadUiState(error = error.message ?: "Não foi possível baixar este link.")
            }
        }
        // hiltViewModel() is scoped to the back stack entry: pressing Back cancels
        // viewModelScope. Kill the native process too, otherwise yt-dlp keeps
        // writing the file after the temporary folder has been cleaned up.
        job.invokeOnCompletion {
            if (it is CancellationException) activeProcessId?.let(downloadRepository::cancel)
        }
    }

    fun updateTools() {
        if (_state.value.downloading || _state.value.updatingTools) return
        _state.value = _state.value.copy(updatingTools = true, toolsMessage = null, toolsUpdateFailed = false)
        viewModelScope.launch {
            try {
                val message = downloadRepository.updateTools()
                _state.value = _state.value.copy(updatingTools = false, toolsMessage = message)
            } catch (error: Exception) {
                _state.value = _state.value.copy(
                    updatingTools = false,
                    toolsMessage = error.message ?: "Não foi possível atualizar as ferramentas. Verifique a conexão e tente novamente.",
                    toolsUpdateFailed = true
                )
            }
        }
    }

    fun dismissMessage() {
        val current = _state.value
        // Typing in the URL field must not reset an in-flight tools update (or a
        // download): keep the execution flags and clear only the messages/event.
        if (!current.downloading && !current.updatingTools) {
            _state.value = current.copy(
                error = null,
                toolsMessage = null,
                toolsUpdateFailed = false,
                completedSong = null
            )
        }
    }
}
