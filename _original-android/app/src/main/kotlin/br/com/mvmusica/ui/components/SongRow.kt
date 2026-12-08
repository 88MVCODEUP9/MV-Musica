package br.com.mvmusica.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.TextDim

@Composable
fun SongRow(
    song: Song,
    onClick: () -> Unit,
    onFavorite: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    /** True for the song that is loaded in the player right now. */
    isCurrent: Boolean = false,
    /** Whether the player is actually playing (only matters when [isCurrent]). */
    isPlaying: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MusicArtwork(song.artworkUri, song.title, Modifier.size(54.dp))
        Spacer(Modifier.width(14.dp))
        androidx.compose.foundation.layout.Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isCurrent) {
                    Icon(
                        Icons.Default.GraphicEq,
                        contentDescription = if (isPlaying) "Tocando agora" else "Música atual",
                        tint = PrimaryBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    song.title,
                    color = if (isCurrent) PrimaryBlue else Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                if (song.durationMs > 0L) "${song.artist} · ${formatDuration(song.durationMs)}" else song.artist,
                color = TextDim,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke() ?: if (onFavorite != null) {
            IconButton(onClick = onFavorite) {
                Icon(
                    if (song.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                    contentDescription = if (song.isFavorite) "Remover dos favoritos" else "Adicionar aos favoritos",
                    tint = if (song.isFavorite) PrimaryBlue else TextDim
                )
            }
        } else {
            IconButton(onClick = onClick) {
                Icon(Icons.Default.MoreHoriz, contentDescription = "Tocar música", tint = TextDim)
            }
        }
    }
}

fun formatDuration(milliseconds: Long): String {
    val seconds = (milliseconds / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(seconds / 60, seconds % 60)
}
