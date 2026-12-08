package br.com.mvmusica.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.mvmusica.ui.components.formatDuration
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.SurfaceVariantDark
import br.com.mvmusica.ui.theme.TextDim
import br.com.mvmusica.ui.viewmodel.DownloadViewModel
import br.com.mvmusica.data.local.Song

@Composable
fun DownloadScreen(
    onBack: () -> Unit,
    viewModel: DownloadViewModel = hiltViewModel(),
    initialUrl: String? = null,
    onInitialUrlConsumed: () -> Unit = {},
    onPlayDownloaded: (Song) -> Unit,
    onOpenMyMp3: () -> Unit = {}
) {
    var url by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    val state by viewModel.state.collectAsState()
    val downloadedCount by viewModel.downloadCount.collectAsState(initial = 0)

    LaunchedEffect(initialUrl) {
        if (!initialUrl.isNullOrBlank()) {
            url = initialUrl
            onInitialUrlConsumed()
        }
    }
    Surface(color = BackgroundDark) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White) }
                Text("Baixar música", color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
            Text("Cole o link de um vídeo público do YouTube. O áudio é processado e salvo neste aparelho.", color = TextDim, style = MaterialTheme.typography.bodyMedium)
            Text("Salvo em Music/MV Musica. Os MP3 permanecem após desinstalar o app.", color = TextDim, style = MaterialTheme.typography.bodySmall)
            // Entrada da página "Músicas Baixadas / Meus MP3": a lista completa
            // (com capa, duração e botão de excluir) mora na página própria.
            Surface(color = SurfaceVariantDark, shape = RoundedCornerShape(16.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { onOpenMyMp3() }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.LibraryMusic, null, tint = PrimaryBlue, modifier = Modifier.size(26.dp))
                    Column(Modifier.weight(1f).padding(start = 12.dp)) {
                        Text("Músicas Baixadas", color = Color.White, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            if (downloadedCount == 0) "Meus MP3 · nenhum arquivo ainda"
                            else "Meus MP3 · $downloadedCount ${if (downloadedCount == 1) "arquivo" else "arquivos"}",
                            color = TextDim,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Icon(Icons.Default.ChevronRight, null, tint = TextDim)
                }
            }
            Button(
                onClick = viewModel::updateTools,
                enabled = !state.updatingTools && !state.downloading,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariantDark, contentColor = Color.White)
            ) {
                if (state.updatingTools) {
                    CircularProgressIndicator(modifier = Modifier.size(19.dp), color = PrimaryBlue, strokeWidth = 2.dp)
                    Text("  Atualizando yt-dlp…", fontWeight = FontWeight.SemiBold)
                } else {
                    Icon(Icons.Default.SystemUpdateAlt, contentDescription = null, tint = PrimaryBlue)
                    Text("  Atualizar ferramentas", fontWeight = FontWeight.SemiBold)
                }
            }
            Text(
                "Baixa a versão estável mais recente do yt-dlp. O FFmpeg vem incluído na versão atual do app; atualizar o pacote FFmpeg exige uma nova compilação.",
                color = TextDim,
                style = MaterialTheme.typography.bodySmall
            )
            state.toolsMessage?.let { message ->
                Surface(
                    color = if (state.toolsUpdateFailed) Color(0xFF3B2024) else Color(0xFF183222),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        message,
                        Modifier.padding(14.dp),
                        color = if (state.toolsUpdateFailed) Color(0xFFFFB4AB) else PrimaryBlue,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            OutlinedTextField(
                value = url,
                onValueChange = { url = it; if (state.error != null) viewModel.dismissMessage() },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Link do YouTube") },
                placeholder = { Text("https://youtu.be/…", color = TextDim) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryBlue,
                    unfocusedBorderColor = SurfaceVariantDark,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = PrimaryBlue,
                    cursorColor = PrimaryBlue
                )
            )
            Button(
                onClick = { viewModel.downloadUrl(url) },
                enabled = !state.downloading && !state.updatingTools,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(15.dp),
                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = Color(0xFF08100B))
            ) {
                if (state.downloading) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = Color.Black, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Download, null)
                    Text("  Baixar para o aparelho", fontWeight = FontWeight.Bold)
                }
            }
            if (state.downloading) {
                LinearProgressIndicator(progress = { state.progress / 100f }, modifier = Modifier.fillMaxWidth(), color = PrimaryBlue)
                Text(if (state.progress > 0) "Baixando ${state.progress}%" else "Preparando o download…", color = Color.White)
                if (state.etaSeconds > 0) Text("Tempo estimado: ${state.etaSeconds} s", color = TextDim, style = MaterialTheme.typography.bodySmall)
            }
            state.error?.let { message ->
                Surface(color = Color(0xFF3B2024), shape = RoundedCornerShape(12.dp)) {
                    Text(message, Modifier.padding(14.dp), color = Color(0xFFFFB4AB), style = MaterialTheme.typography.bodyMedium)
                }
            }
            state.completedSong?.let { song ->
                Surface(color = SurfaceVariantDark, shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("Download concluído", color = PrimaryBlue, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(song.title, color = Color.White, style = MaterialTheme.typography.titleSmall, maxLines = 2)
                        Text("${song.artist} · ${formatDuration(song.durationMs)}", color = TextDim, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { onPlayDownloaded(song) }, colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)) {
                            Text("Ouvir agora", color = Color.Black)
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("Use esta opção apenas para áudio que você tem autorização para salvar.", color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
    }
}
