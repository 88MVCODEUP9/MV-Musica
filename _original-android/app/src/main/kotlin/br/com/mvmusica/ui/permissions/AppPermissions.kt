package br.com.mvmusica.ui.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** READ_MEDIA_AUDIO on Android 13+, READ_EXTERNAL_STORAGE below that. */
fun audioReadPermission(): String =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }

private fun Context.isGranted(permission: String): Boolean =
    ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

/** Whether the app may read the device's music, and how to ask / re-scan. */
@Stable
class AudioLibraryAccess internal constructor(
    private val grantedState: State<Boolean>,
    private val onFind: () -> Unit
) {
    val granted: Boolean get() = grantedState.value

    /** Scans right away when allowed, otherwise asks for the permission first. */
    fun findDeviceAudio() = onFind()
}

/**
 * Reading the device's own music needs the audio permission; without it the MediaStore
 * query returns nothing. [onSync] runs whenever a scan is due: when the permission is
 * granted, on "Procurar arquivos de áudio", and every time the app comes to the front
 * (which includes the very first start).
 */
@Composable
fun rememberAudioLibraryAccess(onSync: () -> Unit): AudioLibraryAccess {
    val context = LocalContext.current
    val currentSync = rememberUpdatedState(onSync)
    val granted = remember { mutableStateOf(context.isGranted(audioReadPermission())) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted.value = allowed
        // Only a granted permission can produce results; asking is pointless otherwise.
        if (allowed) currentSync.value()
    }

    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                granted.value = context.isGranted(audioReadPermission())
                currentSync.value()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    return remember(launcher) {
        AudioLibraryAccess(granted) {
            if (granted.value) currentSync.value() else launcher.launch(audioReadPermission())
        }
    }
}

/**
 * Android 13+: without POST_NOTIFICATIONS the system hides the player notification even
 * though the foreground service is running. Returns a function that asks when needed.
 */
@Composable
fun rememberNotificationPermissionRequester(): () -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !context.isGranted(Manifest.permission.POST_NOTIFICATIONS)
        ) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
