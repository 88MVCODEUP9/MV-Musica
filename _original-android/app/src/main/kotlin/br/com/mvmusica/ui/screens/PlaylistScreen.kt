package br.com.mvmusica.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.mvmusica.data.local.Playlist
import br.com.mvmusica.data.local.PlaylistWithSongs
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.ui.components.EmptyState
import br.com.mvmusica.ui.components.MusicArtwork
import br.com.mvmusica.ui.components.SongRow
import br.com.mvmusica.ui.theme.BackgroundDark
import br.com.mvmusica.ui.theme.DangerRed
import br.com.mvmusica.ui.theme.PrimaryBlue
import br.com.mvmusica.ui.theme.SurfaceVariantDark
import br.com.mvmusica.ui.theme.TextDim
import br.com.mvmusica.ui.util.songCountLabel
import br.com.mvmusica.ui.viewmodel.PlaylistViewModel

/**
 * "Minhas Playlists": every playlist the user created, and the songs inside the one
 * that is open. Create, rename, delete (with confirmation), add/remove songs, play
 * the whole list or shuffle it - all on top of the same Room tables as before.
 */
@Composable
fun PlaylistScreen(
    songs: List<Song>,
    onPlay: (Song, List<Song>) -> Unit,
    onBack: () -> Unit,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    viewModel: PlaylistViewModel = hiltViewModel()
) {
    val playlists by viewModel.playlists.collectAsState(initial = emptyList())
    var selectedId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showCreate by remember { mutableStateOf(false) }
    var showAddSongs by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Playlist?>(null) }
    var deleteTarget by remember { mutableStateOf<Playlist?>(null) }
    val selected = playlists.firstOrNull { it.playlist.id == selectedId }

    // Inside a playlist the system back gesture returns to the list of playlists.
    BackHandler(enabled = selected != null) { selectedId = null }

    Surface(color = BackgroundDark) {
        Column(Modifier.fillMaxSize()) {
            PlaylistHeader(
                selected = selected,
                onBack = { if (selected != null) selectedId = null else onBack() },
                onCreate = { showCreate = true },
                onAddSongs = { showAddSongs = true },
                onRename = { selected?.let { renameTarget = it.playlist } },
                onDelete = { selected?.let { deleteTarget = it.playlist } }
            )
            if (selected == null) {
                if (playlists.isEmpty()) {
                    EmptyState(
                        title = "Crie sua primeira playlist",
                        message = "Toque no + para começar.",
                        icon = Icons.Default.QueueMusic
                    )
                } else {
                    LazyColumn {
                        items(playlists, key = { it.playlist.id }) { item ->
                            PlaylistCard(
                                item = item,
                                onOpen = { selectedId = item.playlist.id },
                                onPlay = { onPlay(item.songs.first(), item.songs) },
                                onRename = { renameTarget = item.playlist },
                                onDelete = { deleteTarget = item.playlist }
                            )
                        }
                    }
                }
            } else if (selected.songs.isEmpty()) {
                EmptyState(
                    title = "Playlist vazia",
                    message = "Use + para escolher músicas da sua biblioteca."
                )
            } else {
                PlayActions(
                    onPlayAll = { onPlay(selected.songs.first(), selected.songs) },
                    onShuffle = {
                        val shuffled = selected.songs.shuffled()
                        onPlay(shuffled.first(), shuffled)
                    }
                )
                LazyColumn {
                    items(selected.songs, key = { it.id }) { song ->
                        SongRow(
                            song,
                            onClick = { onPlay(song, selected.songs) },
                            isCurrent = song.id == currentSongId,
                            isPlaying = isPlaying,
                            trailing = {
                                IconButton(onClick = { viewModel.removeSong(selected.playlist.id, song.id) }) {
                                    Icon(Icons.Default.DeleteOutline, "Remover da playlist", tint = TextDim)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    if (showCreate) {
        PlaylistNameDialog(
            title = "Nova playlist",
            confirmLabel = "Criar",
            initialName = "",
            onConfirm = { name ->
                viewModel.create(name)
                showCreate = false
            },
            onDismiss = { showCreate = false }
        )
    }
    renameTarget?.let { target ->
        PlaylistNameDialog(
            title = "Renomear playlist",
            confirmLabel = "Salvar",
            initialName = target.name,
            onConfirm = { name ->
                viewModel.rename(target, name)
                renameTarget = null
            },
            onDismiss = { renameTarget = null }
        )
    }
    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Excluir playlist?") },
            text = { Text("\"${target.name}\" será excluída. As músicas continuam na sua biblioteca.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(target)
                    if (selectedId == target.id) selectedId = null
                    deleteTarget = null
                }) { Text("Excluir", color = DangerRed, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancelar") } }
        )
    }
    if (showAddSongs && selected != null) {
        AddSongsDialog(
            candidates = songs.filterNot { candidate -> selected.songs.any { it.id == candidate.id } },
            onAdd = { song -> viewModel.addSong(selected.playlist.id, song.id) },
            onDone = { showAddSongs = false }
        )
    }
}

@Composable
private fun PlaylistHeader(
    selected: PlaylistWithSongs?,
    onBack: () -> Unit,
    onCreate: () -> Unit,
    onAddSongs: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 10.dp, top = 18.dp, bottom = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar", tint = Color.White)
        }
        Column(Modifier.weight(1f)) {
            Text(
                selected?.playlist?.name ?: "Minhas playlists",
                color = Color.White,
                style = MaterialTheme.typography.headlineSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (selected == null) "Organize suas músicas" else songCountLabel(selected.songs.size),
                color = TextDim,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (selected == null) {
            IconButton(onClick = onCreate) { Icon(Icons.Default.Add, "Criar playlist", tint = PrimaryBlue) }
        } else {
            IconButton(onClick = onAddSongs) { Icon(Icons.Default.Add, "Adicionar músicas", tint = PrimaryBlue) }
            IconButton(onClick = onRename) { Icon(Icons.Default.Edit, "Renomear playlist", tint = TextDim) }
            IconButton(onClick = onDelete) { Icon(Icons.Default.DeleteOutline, "Excluir playlist", tint = TextDim) }
        }
    }
}

/** "Reproduzir" and "Aleatório": start the whole open playlist. */
@Composable
private fun PlayActions(onPlayAll: () -> Unit, onShuffle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(
            onClick = onPlayAll,
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue, contentColor = Color.White)
        ) {
            Icon(Icons.Default.PlayArrow, null)
            Spacer(Modifier.width(6.dp))
            Text("Reproduzir")
        }
        Button(
            onClick = onShuffle,
            colors = ButtonDefaults.buttonColors(containerColor = SurfaceVariantDark, contentColor = Color.White)
        ) {
            Icon(Icons.Default.Shuffle, null, tint = PrimaryBlue)
            Spacer(Modifier.width(6.dp))
            Text("Aleatório")
        }
    }
}

@Composable
private fun PlaylistCard(
    item: PlaylistWithSongs,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(color = SurfaceVariantDark, shape = RoundedCornerShape(12.dp), modifier = Modifier.size(56.dp)) {
            Icon(Icons.Default.QueueMusic, null, tint = PrimaryBlue, modifier = Modifier.padding(14.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                item.playlist.name,
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(songCountLabel(item.songs.size), color = TextDim, style = MaterialTheme.typography.bodySmall)
        }
        // The play button really plays now (it used to only open the playlist).
        if (item.songs.isNotEmpty()) {
            IconButton(onClick = onPlay) { Icon(Icons.Default.PlayArrow, "Reproduzir playlist", tint = PrimaryBlue) }
        }
        Column {
            IconButton(onClick = { menuOpen = true }) {
                Icon(Icons.Default.MoreVert, "Mais opções da playlist", tint = TextDim)
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(text = { Text("Renomear") }, onClick = { menuOpen = false; onRename() })
                DropdownMenuItem(text = { Text("Excluir", color = DangerRed) }, onClick = { menuOpen = false; onDelete() })
            }
        }
    }
}

/** Shared by "Nova playlist" and "Renomear playlist". */
@Composable
private fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nome") },
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) {
                Text(confirmLabel, color = if (name.isNotBlank()) PrimaryBlue else TextDim)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
private fun AddSongsDialog(candidates: List<Song>, onAdd: (Song) -> Unit, onDone: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val visible = if (query.isBlank()) candidates else candidates.filter {
        it.title.contains(query, ignoreCase = true) || it.artist.contains(query, ignoreCase = true)
    }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Adicionar músicas") },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text("Buscar na biblioteca") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                if (visible.isEmpty()) {
                    Text(
                        if (candidates.isEmpty()) "Todas as músicas já estão na playlist." else "Nenhuma música encontrada.",
                        color = TextDim,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(Modifier.height(300.dp)) {
                        items(visible, key = { it.id }) { song ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onAdd(song) }.padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MusicArtwork(song.artworkUri, song.title, Modifier.size(42.dp))
                                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                    Text(song.title, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        song.artist,
                                        color = TextDim,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(Icons.Default.Add, "Adicionar", tint = PrimaryBlue)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Concluir", color = PrimaryBlue) } }
    )
}
