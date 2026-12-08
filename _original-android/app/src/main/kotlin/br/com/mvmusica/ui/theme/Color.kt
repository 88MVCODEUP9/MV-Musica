package br.com.mvmusica.ui.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color

// Paleta premium Dark Theme estilo Spotify
val BackgroundDark = Color(0xFF04060C)
val SurfaceDark = Color(0xFF0B1124)
val SurfaceVariantDark = Color(0xFF161E38)
val PrimaryBlue = Color(0xFF2F6BFF)
val TextLight = Color(0xFFFFFFFF)
val TextDim = Color(0xFF9FAACE)

/** Vermelho de ação destrutiva (lixeira / confirmação de exclusão). */
val DangerRed = Color(0xFFE05252)

val MVMusicaDarkColorScheme = darkColorScheme(
    background = BackgroundDark,
    surface = SurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    primary = PrimaryBlue,
    onBackground = TextLight,
    onSurface = TextLight,
    onSurfaceVariant = TextLight
)
