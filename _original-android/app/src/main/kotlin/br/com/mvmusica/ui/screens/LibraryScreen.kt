package br.com.mvmusica.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.components.EmptyState
import br.com.mvmusica.ui.components.SongRow
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.DangerRed
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.TextDim
import br.com.mvmusica.ui.util.songCountLabel

@Composable
fun LibraryScreen(
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onFavorite: (Song) -> Unit,
    onRefresh: () -> Unit,
    onDeleteDownload: ((Song) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false
) {
    var favoritesOnly by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Song?>(null) }
    val visible = songs.filter { it.durationMs > Song.MIN_LISTED_DURATION_MS && (!favoritesOnly || it.isFavorite) }
    Surface(color = BackgroundDark) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(start = 22.dp, end = 14.dp, top = 20.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Sua coleção", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${songCountLabel(visible.size)} · mais de 1 min e 20 s",
                        color = TextDim,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, "Atualizar biblioteca", tint = PrimaryBlue) }
            }
            Row(Modifier.padding(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !favoritesOnly, onClick = { favoritesOnly = false }, label = { Text("Todas") })
                FilterChip(selected = favoritesOnly, onClick = { favoritesOnly = true }, label = { Text("Favoritas") })
            }
            if (visible.isEmpty()) {
                EmptyState(
                    title = if (favoritesOnly) "Ainda sem favoritas" else "Nenhuma música encontrada",
                    message = "Use atualizar para procurar arquivos de áudio neste aparelho."
                )
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(top = 6.dp)) {
                    items(visible, key = { it.id }) { song ->
                        SongRow(song, onClick = { onPlay(song) }, isCurrent = song.id == currentSongId, isPlaying = isPlaying, trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                // A lixeira só aparece nos MP3s baixados pelo app: as
                                // músicas do próprio aparelho não podem ser apagadas daqui.
                                if (song.isDownload && onDeleteDownload != null) {
                                    IconButton(onClick = { pendingDelete = song }) {
                                        Icon(Icons.Default.DeleteOutline, "Excluir música", tint = DangerRed)
                                    }
                                }
                                IconButton(onClick = { onFavorite(song) }) {
                                    Icon(
                                        if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                                        contentDescription = if (song.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                                        tint = if (song.isFavorite) PrimaryBlue else TextDim
                                    )
                                }
                            }
                        })
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Excluir música?") },
            text = { Text("\"${target.title}\" será apagada deste aparelho: o arquivo .mp3 e a capa. Não é possível desfazer.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteDownload?.invoke(target)
                    pendingDelete = null
                }) { Text("Excluir", color = DangerRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancelar") } }
        )
    }
}
