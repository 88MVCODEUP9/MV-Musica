package br.com.mvmusica.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage

private val ArtColors = listOf(
    Color(0xFF284B63), Color(0xFF59355A), Color(0xFF245B4A),
    Color(0xFF694F36), Color(0xFF2B3A67), Color(0xFF743E4D)
)

@Composable
fun MusicArtwork(
    artworkUri: String?,
    seed: String,
    modifier: Modifier = Modifier,
    large: Boolean = false
) {
    val base = ArtColors[(seed.hashCode().ushr(1) % ArtColors.size)]
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(if (large) 22.dp else 12.dp))
            .background(Brush.linearGradient(listOf(base, Color(0xFF15151A)))),
        contentAlignment = Alignment.Center
    ) {
        if (!artworkUri.isNullOrBlank()) {
            AsyncImage(
                model = artworkUri,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else {
            Icon(
                imageVector = Icons.Default.MusicNote,
                contentDescription = null,
                tint = Color.White.copy(alpha = .78f),
                modifier = Modifier.fillMaxSize(.38f)
            )
        }
    }
}
