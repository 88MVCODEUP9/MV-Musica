package br.com.mvmusica.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.components.MusicArtwork
import br.com.mvmusica.ui.components.SongRow
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.SurfaceVariantDark
import br.com.mvmusica.ui.theme.TextDim

@Composable
fun HomeScreen(
    songs: List<Song>,
    recentlyPlayed: List<Song>,
    onPlay: (Song) -> Unit,
    onSearch: () -> Unit,
    onPlaylists: () -> Unit,
    onDownloads: () -> Unit,
    onSettings: () -> Unit,
    onFavorite: (Song) -> Unit,
    /** Absolute path of the custom background photo, or null for the default look. */
    backgroundPhoto: String? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false
) {
    val music = songs.filter { it.durationMs > Song.MIN_LISTED_DURATION_MS }
    val recent = recentlyPlayed.filter { it.durationMs > Song.MIN_LISTED_DURATION_MS }
    val first = music.firstOrNull()
    Surface(color = BackgroundDark) {
        Box(Modifier.fillMaxSize()) {
        if (backgroundPhoto != null) {
            coil.compose.AsyncImage(
                model = backgroundPhoto,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop
            )
            // Keeps the white text readable over any photo.
            Box(Modifier.fillMaxSize().background(Color(0xD90A0A0C)))
        }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 22.dp, end = 12.dp, top = 18.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("MV MÚSICA", color = PrimaryBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("Sua música, do seu jeito", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onSearch) { Icon(Icons.Default.Search, "Buscar", tint = Color.White) }
                    IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Configurações", tint = Color.White) }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onDownloads, colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariantDark)) {
                        Icon(Icons.Default.Download, null, tint = PrimaryBlue)
                        Text("  Baixar música", color = Color.White)
                    }
                    Button(onClick = onPlaylists, colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariantDark)) {
                        Icon(Icons.Default.QueueMusic, null, tint = PrimaryBlue)
                        Text("  Playlists", color = Color.White)
                    }
                }
            }
            item {
                Box(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp).height(218.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Brush.linearGradient(listOf(Color(0xFF234E43), Color(0xFF17221F), Color(0xFF101012))))
                ) {
                    if (first != null) {
                        MusicArtwork(first.artworkUri, first.title, Modifier.fillMaxSize(), large = true)
                    }
                    Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(0xEE090B0A), Color(0x55090B0A), Color.Transparent))))
                    Column(Modifier.align(Alignment.CenterStart).padding(22.dp)) {
                        Text("SUA TRILHA SONORA", color = PrimaryBlue, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(7.dp))
                        Text("A música\nacompanha você.", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = { first?.let(onPlay) ?: onDownloads() }, colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)) {
                            Text(if (first == null) "Adicionar músicas" else "Ouvir agora", color = Color(0xFF07110D))
                        }
                    }
                }
                Spacer(Modifier.height(25.dp))
            }
            item { SectionHeader("Tocadas para você", "Feitas para o seu momento") }
            if (music.isEmpty()) {
                item {
                    EmptyHome(onDownloads)
                }
            } else {
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, bottom = 22.dp)) {
                        music.take(8).forEach { song ->
                            Column(Modifier.width(142.dp).clickable { onPlay(song) }) {
                                MusicArtwork(song.artworkUri, song.title, Modifier.size(142.dp))
                                Spacer(Modifier.height(9.dp))
                                Text(song.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(song.artist, color = TextDim, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                            Spacer(Modifier.width(13.dp))
                        }
                    }
                }
                item { SectionHeader("Artistas", "Sua biblioteca") }
                item {
                    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp)) {
                        music.map { it.artist }.distinct().take(10).forEach { artist ->
                            Column(Modifier.width(92.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.size(70.dp).clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(PrimaryBlue.copy(alpha = .85f), Color(0xFF26352F)))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(artist.firstOrNull()?.uppercase() ?: "♪", color = Color.White, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(artist, color = Color.White, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                            }
                        }
                    }
                }
                if (recent.isNotEmpty()) {
                    item { SectionHeader("Ouvidas recentemente", "Continue de onde parou") }
                    items(recent.take(6), key = { "recent-${it.id}" }) { song ->
                        SongRow(song, onClick = { onPlay(song) }, onFavorite = { onFavorite(song) }, isCurrent = song.id == currentSongId, isPlaying = isPlaying)
                    }
                }
                item { SectionHeader("Todas as músicas", "Sua coleção completa") }
                items(music, key = { "home-${it.id}" }) { song ->
                    SongRow(song, onClick = { onPlay(song) }, onFavorite = { onFavorite(song) }, isCurrent = song.id == currentSongId, isPlaying = isPlaying)
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
        }
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 2.dp, bottom = 12.dp)) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(subtitle, color = TextDim, style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun EmptyHome(onDownloads: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Sua biblioteca começa aqui", color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text("Baixe uma música ou permita que o app encontre os arquivos de áudio do aparelho.", color = TextDim, style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(12.dp))
        Button(onClick = onDownloads, colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)) { Text("Abrir downloads", color = Color.Black) }
    }
}
