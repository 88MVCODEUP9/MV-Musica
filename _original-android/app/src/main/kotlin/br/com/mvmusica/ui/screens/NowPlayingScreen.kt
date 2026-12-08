package br.com.mvmusica.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.media3.exoplayer.ExoPlayer
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.components.MusicArtwork
import br.com.mvmusica.ui.components.formatDuration
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.TextDim
import kotlinx.coroutines.delay

@Composable
fun NowPlayingScreen(
    song: Song?,
    isPlaying: Boolean,
    player: ExoPlayer,
    onBack: () -> Unit,
    onToggle: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    shuffleEnabled: Boolean,
    repeatEnabled: Boolean,
    onToggleShuffle: () -> Unit,
    onToggleRepeat: () -> Unit,
    onFavorite: (() -> Unit)? = null
) {
    var positionMs by remember(player) { mutableStateOf(0L) }
    var durationMs by remember(player) { mutableStateOf(song?.durationMs ?: 0L) }
    // While the thumb is being dragged the slider follows the finger (not the polled
    // position) and the player is sought once, on release. Seeking on every drag tick
    // made playback stutter and the thumb jump back.
    var dragPositionMs by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(player, isPlaying, song?.id) {
        while (true) {
            if (dragPositionMs == null) {
                positionMs = runCatching { player.currentPosition }.getOrDefault(0L).coerceAtLeast(0L)
            }
            val actualDuration = runCatching { player.duration }.getOrDefault(0L)
            durationMs = actualDuration.takeIf { it > 0L } ?: song?.durationMs ?: 0L
            delay(if (isPlaying) 500L else 1_000L)
        }
    }
    Surface(color = BackgroundDark) {
        Column(
            Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White) }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("TOCANDO AGORA", color = TextDim, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    Text("MV MÚSICA", color = PrimaryBlue, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = onToggleShuffle) { Icon(Icons.Default.Shuffle, "Aleatório", tint = if (shuffleEnabled) PrimaryBlue else TextDim) }
            }
            Spacer(Modifier.weight(.7f))
            MusicArtwork(song?.artworkUri, song?.title ?: "MV Música", Modifier.fillMaxWidth().weight(5f), large = true)
            Spacer(Modifier.height(28.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(song?.title ?: "Escolha uma música", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 2)
                    Text(song?.artist ?: "Sua biblioteca", color = TextDim, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                }
                IconButton(onClick = { onFavorite?.invoke() }, enabled = song != null) {
                    Icon(
                        if (song?.isFavorite == true) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = "Favoritar",
                        tint = if (song?.isFavorite == true) PrimaryBlue else Color.White,
                        modifier = Modifier.size(27.dp)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Slider(
                value = (dragPositionMs ?: positionMs).coerceIn(0L, durationMs.coerceAtLeast(1L)).toFloat(),
                onValueChange = { dragPositionMs = it.toLong() },
                onValueChangeFinished = {
                    dragPositionMs?.let { target ->
                        onSeek(target)
                        positionMs = target
                    }
                    dragPositionMs = null
                },
                valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
                enabled = song != null,
                colors = androidx.compose.material3.SliderDefaults.colors(thumbColor = PrimaryBlue, activeTrackColor = PrimaryBlue)
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatDuration(dragPositionMs ?: positionMs), color = TextDim, style = MaterialTheme.typography.labelSmall)
                Text(formatDuration(durationMs), color = TextDim, style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(4.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onToggleRepeat) { Icon(Icons.Default.Repeat, "Repetir faixa", tint = if (repeatEnabled) PrimaryBlue else TextDim) }
                IconButton(onClick = onPrevious, enabled = song != null) { Icon(Icons.Default.SkipPrevious, "Anterior", tint = Color.White, modifier = Modifier.size(34.dp)) }
                IconButton(
                    onClick = onToggle,
                    enabled = song != null,
                    modifier = Modifier.size(72.dp).background(PrimaryBlue, CircleShape)
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = if (isPlaying) "Pausar" else "Reproduzir",
                        tint = Color(0xFF08100B),
                        modifier = Modifier.size(44.dp)
                    )
                }
                IconButton(onClick = onNext, enabled = song != null) { Icon(Icons.Default.SkipNext, "Próxima", tint = Color.White, modifier = Modifier.size(34.dp)) }
                IconButton(onClick = onToggleShuffle) { Icon(Icons.Default.Shuffle, "Aleatório", tint = if (shuffleEnabled) PrimaryBlue else TextDim) }
            }
            Spacer(Modifier.weight(1f))
            Text("Seu player local", color = TextDim, style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(14.dp))
        }
    }
}
