package br.com.mvmusica.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.components.MusicArtwork
import br.com.mvmusica.ui.components.formatDuration
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.DangerRed
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.SurfaceVariantDark
import br.com.mvmusica.ui.theme.TextDim
import br.com.mvmusica.ui.util.songCountLabel
import br.com.mvmusica.ui.viewmodel.MeusMp3ViewModel
import kotlinx.coroutines.delay

/**
 * Página "Músicas Baixadas / Meus MP3": apenas os .mp3 baixados pelo app.
 *
 * Cada item mostra capa, nome, artista e duração, e traz um botãozinho de lixeira
 * que pede confirmação e apaga o arquivo, a capa e todos os vestígios da música.
 * A lista só recebe músicas cujo arquivo ainda existe, e uma verificação rápida é
 * feita ao voltar para a tela — sem recarregar a biblioteca em laço.
 */
@Composable
fun MeusMp3Screen(
    onBack: () -> Unit,
    onPlay: (Song) -> Unit,
    onDelete: (Song) -> Unit,
    onGoToDownload: () -> Unit,
    viewModel: MeusMp3ViewModel = hiltViewModel()
) {
    val songs by viewModel.downloads.collectAsState(initial = emptyList())
    var pendingDelete by remember { mutableStateOf<Song?>(null) }
    var notice by remember { mutableStateOf<String?>(null) }

    // Re-validate the folder when the page returns to the foreground: a single
    // existence pass instead of a recurring reload.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // The confirmation banner fades away on its own.
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(NOTICE_MS)
            notice = null
        }
    }

    Surface(color = BackgroundDark) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 14.dp, end = 20.dp, top = 18.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text("Músicas Baixadas", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (songs.isEmpty()) "Meus MP3 neste aparelho"
                        else "Meus MP3 · ${songCountLabel(songs.size)}",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            Box(Modifier.weight(1f)) {
                if (songs.isEmpty()) {
                    EmptyDownloads(onGoToDownload)
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(songs, key = { it.id }) { song ->
                            DownloadedSongRow(
                                song = song,
                                onPlay = { onPlay(song) },
                                onDelete = { pendingDelete = song }
                            )
                        }
                    }
                }
            }

            notice?.let { message ->
                Surface(color = SurfaceVariantDark, shape = RoundedCornerShape(14.dp), modifier = Modifier.padding(16.dp)) {
                    Text(message, Modifier.padding(14.dp), color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }

    // Confirmação antes de apagar o arquivo .mp3 e a capa.
    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir música?") },
            text = {
                Text("\"${target.title}\" será apagada deste aparelho: o arquivo .mp3 e a capa. Não é possível desfazer.")
            },
            confirmButton = {
                TextButton(onClick = {
                    onDelete(target)
                    notice = "Arquivo e capa excluídos."
                    pendingDelete = null
                }) { Text("Excluir", color = DangerRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") }
            }
        )
    }
}

/** Item da lista: capa, nome, artista, duração e o botãozinho de excluir. */
@Composable
private fun DownloadedSongRow(
    song: Song,
    onPlay: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay).padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MusicArtwork(song.artworkUri, song.title, Modifier.size(56.dp))
        Column(Modifier.weight(1f).padding(start = 14.dp, end = 4.dp)) {
            Text(song.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(song.artist, color = TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            Text(formatDuration(song.durationMs), color = TextDim, style = MaterialTheme.typography.labelSmall)
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Default.DeleteOutline, "Excluir música", tint = DangerRed)
        }
    }
}

@Composable
private fun EmptyDownloads(onGoToDownload: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(Icons.Default.LibraryMusic, null, tint = PrimaryBlue, modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(12.dp))
        Text("Nenhum MP3 baixado ainda", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "As músicas baixadas pelo app aparecem aqui com capa, artista e duração.",
            color = TextDim,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(18.dp))
        Button(
            onClick = onGoToDownload,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = Color(0xFF08100B))
        ) { Text("  Baixar música", fontWeight = FontWeight.Bold) }
    }
}

private const val NOTICE_MS = 2_600L