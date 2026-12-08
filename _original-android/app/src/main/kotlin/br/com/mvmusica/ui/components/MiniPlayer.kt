package br.com.mvmusica.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.TextDim

@Composable
fun MiniPlayer(song: Song?, isPlaying: Boolean, onOpen: () -> Unit, onToggle: () -> Unit) {
    if (song == null) return
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 5.dp).height(64.dp)
            .clickable(onClick = onOpen),
        color = Color(0xFF25272A),
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(Modifier.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            MusicArtwork(song.artworkUri, song.title, Modifier.size(44.dp))
            Spacer(Modifier.width(10.dp))
            androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
                Text(song.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Text(song.artist, color = TextDim, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
            IconButton(onClick = onToggle) {
                Icon(if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow, if (isPlaying) "Pausar" else "Reproduzir", tint = PrimaryBlue, modifier = Modifier.size(27.dp))
            }
        }
    }
}
