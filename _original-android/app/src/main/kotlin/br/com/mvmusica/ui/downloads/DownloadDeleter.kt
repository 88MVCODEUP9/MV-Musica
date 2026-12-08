package br.com.mvmusica.ui.downloads

import android.app.Activity
import android.app.RecoverableSecurityException
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.repository.DownloadedSongsRepository
import kotlinx.coroutines.launch

/**
 * Deleting a downloaded MP3 from the shared Music folder. Files from a previous
 * install belong to another app id, so Android asks the user for permission first
 * (createDeleteRequest on Android 11+, RecoverableSecurityException before that).
 *
 * Returns the function the screens call; [onDeleted] runs after a delete that needed
 * the system confirmation, to refresh the library.
 */
@Composable
fun rememberDownloadDeleter(
    downloadedSongs: DownloadedSongsRepository,
    onDeleted: () -> Unit
): (Song) -> Unit {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnDeleted = rememberUpdatedState(onDeleted)
    var pendingDelete by rememberSaveable { mutableStateOf<String?>(null) }
    var retryDelete by rememberSaveable { mutableStateOf(false) }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val path = pendingDelete
        pendingDelete = null
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                if (retryDelete && path != null) runCatching { context.contentResolver.delete(Uri.parse(path), null, null) }
                runCatching { downloadedSongs.refresh() }
                currentOnDeleted.value()
            }
        }
    }

    return { song: Song ->
        scope.launch {
            try {
                if (!downloadedSongs.delete(song)) Toast.makeText(context, "Não foi possível excluir o arquivo.", Toast.LENGTH_LONG).show()
            } catch (error: SecurityException) {
                try {
                    val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        retryDelete = false
                        MediaStore.createDeleteRequest(context.contentResolver, listOf(Uri.parse(song.path))).intentSender
                    } else {
                        retryDelete = true
                        (error as? RecoverableSecurityException)?.userAction?.actionIntent?.intentSender ?: throw error
                    }
                    pendingDelete = song.path
                    deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } catch (_: Exception) {
                    Toast.makeText(context, "O Android não permitiu excluir este arquivo.", Toast.LENGTH_LONG).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, "Não foi possível excluir o arquivo.", Toast.LENGTH_LONG).show()
            }
        }
        Unit
    }
}
