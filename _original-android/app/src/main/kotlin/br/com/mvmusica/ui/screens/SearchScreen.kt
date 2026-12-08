package br.com.mvmusica.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.components.SongRow
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.SurfaceVariantDark
import br.com.mvmusica.ui.theme.TextDim

@Composable
fun SearchScreen(
    songs: List<Song>,
    onPlay: (Song) -> Unit,
    onFavorite: (Song) -> Unit,
    onBack: () -> Unit,
    currentSongId: String? = null,
    isPlaying: Boolean = false
) {
    var query by remember { mutableStateOf("") }
    val results = if (query.isBlank()) emptyList() else songs.filter { it.durationMs > Song.MIN_LISTED_DURATION_MS }.filter {
        it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
    }
    Surface(color = BackgroundDark) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 22.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White) }
                Text("Buscar", color = Color.White, style = MaterialTheme.typography.headlineSmall)
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                leadingIcon = { Icon(Icons.Default.Search, null, tint = PrimaryBlue) },
                placeholder = { Text("Música ou artista", color = TextDim) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryBlue,
                    unfocusedBorderColor = SurfaceVariantDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = PrimaryBlue
                )
            )
            if (query.isBlank()) {
                Text("Pesquise na sua biblioteca", Modifier.padding(22.dp), color = TextDim, style = MaterialTheme.typography.bodyMedium)
            } else if (results.isEmpty()) {
                Text("Nenhuma música encontrada", Modifier.padding(22.dp), color = TextDim, style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    items(results, key = { it.id }) { song -> SongRow(song, onClick = { onPlay(song) }, onFavorite = { onFavorite(song) }, isCurrent = song.id == currentSongId, isPlaying = isPlaying) }
                }
            }
        }
    }
}
