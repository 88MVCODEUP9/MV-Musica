package br.com.mvmusica.ui.screens

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import br.com.mvmusica.R
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.SurfaceVariantDark
import br.com.mvmusica.ui.theme.TextDim

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    // Sleep timer: epoch millis when playback will pause, or null when off.
    timerEndAtMillis: Long? = null,
    /** Minutes to wait before pausing, or null to turn the timer off. */
    onTimerSelect: (Int?) -> Unit,
    // Opens the system equalizer
    onOpenEqualizer: () -> Unit,
    // Find files
    onFindFiles: () -> Unit,
    // Concurrent audio
    varAllowConcurrent: Boolean = false,
    onAllowConcurrentToggle: (Boolean) -> Unit,
    // Change photo
    varOnChangePhoto: () -> Unit,
    /** Absolute path of the custom background photo, or null for the default look. */
    backgroundPhoto: String? = null
) {
    var showTimerDialog by remember { mutableStateOf(false) }

    if (showTimerDialog) {
        TimerDialog(
            active = timerEndAtMillis != null,
            onSelect = { minutes ->
                onTimerSelect(minutes)
                showTimerDialog = false
            },
            onDismiss = { showTimerDialog = false }
        )
    }

    Surface(color = BackgroundDark) {
        Box(Modifier.fillMaxSize()) {
            if (backgroundPhoto != null) {
                AsyncImage(
                    model = backgroundPhoto,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                // Keeps the white text readable over any photo.
                Box(Modifier.fillMaxSize().background(Color(0xD90A0A0C)))
            }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    androidx.compose.material3.IconButton(onClick = onBack) {
                        androidx.compose.material3.Icon(
                            painter = painterResource(R.drawable.ic_arrow_back),
                            contentDescription = "Voltar",
                            tint = Color.White
                        )
                    }
                    Text("Configurações", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                }

                // Seção "Ferramentas"
                Surface(color = SurfaceVariantDark, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        SectionLabel("Ferramentas", "Configurações avançadas de áudio")
                        SettingRow(
                            title = "Temporizador",
                            subtitle = if (timerEndAtMillis != null) {
                                "Pausa às ${SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timerEndAtMillis))}"
                            } else {
                                "Desligado"
                            },
                            onClick = { showTimerDialog = true }
                        ) { Chevron() }
                        SettingRow(
                            title = "Equalizador",
                            subtitle = "Abre o equalizador do sistema",
                            onClick = onOpenEqualizer
                        ) { Chevron() }
                        SettingRow("Procurar arquivos de áudio", onClick = onFindFiles) { Chevron() }
                    }
                }

                // Seção "Configurações gerais"
                Surface(color = SurfaceVariantDark, shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        SectionLabel("Configurações gerais", "Configurações de aplicação e exibição")
                        SettingRow(
                            "Permitir áudio simultâneo",
                            subtitle = if (varAllowConcurrent) {
                                "Toca junto com outros apps"
                            } else {
                                "Pausa quando outro app tocar áudio"
                            }
                        ) {
                            Switch(checked = varAllowConcurrent, onCheckedChange = onAllowConcurrentToggle)
                        }
                        SettingRow(
                            title = "Alterar Foto",
                            subtitle = if (backgroundPhoto != null) "Foto personalizada ativa" else "Usando o fundo padrão",
                            onClick = varOnChangePhoto
                        ) { Chevron() }
                    }
                }

                // Footer so the scrollable column never ends flush against the edge.
                Spacer(Modifier.padding(bottom = 8.dp))
            }
        }
    }
}

@Composable
private fun TimerDialog(active: Boolean, onSelect: (Int?) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceVariantDark,
        title = { Text("Temporizador", color = Color.White) },
        text = {
            Column {
                listOf(15, 30, 45, 60, 90).forEach { minutes ->
                    Text(
                        "Pausar em $minutes min",
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onSelect(minutes) }
                            .padding(vertical = 12.dp)
                    )
                }
                if (active) {
                    Text(
                        "Desligar temporizador",
                        color = PrimaryBlue,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth()
                            .clickable { onSelect(null) }
                            .padding(vertical = 12.dp)
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Fechar", color = PrimaryBlue) } }
    )
}

@Composable
private fun SectionLabel(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)) {
        Text(title, color = Color.White, style = MaterialTheme.typography.titleMedium)
        Text(subtitle, color = TextDim, style = MaterialTheme.typography.bodySmall)
    }
}

/** One settings line: optional tap target, optional trailing control. */
@Composable
private fun SettingRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(start = 18.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(subtitle, color = TextDim, style = MaterialTheme.typography.bodySmall)
            }
        }
        trailing()
    }
}

@Composable
private fun Chevron() {
    androidx.compose.material3.Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = PrimaryBlue
    )
}