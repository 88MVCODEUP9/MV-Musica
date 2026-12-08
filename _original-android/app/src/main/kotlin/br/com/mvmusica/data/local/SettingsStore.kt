package br.com.mvmusica.data.local

import android.content.Context
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * User settings, persisted in SharedPreferences and exposed as Compose state.
 *
 * Only settings that really do something live here: concurrent audio and the
 * custom background photo. (Language, local-search filter, desktop lyrics, home
 * widgets and the equalizer switch were stored but never read by anything, so
 * they were removed. The sleep timer lives in SleepTimer.)
 */
@Singleton
class SettingsStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("mvmusica_settings", Context.MODE_PRIVATE)
    private val appContext = context.applicationContext

    var allowConcurrent by mutableStateOf(prefs.getBoolean(KEY_CONCURRENT, false))
        private set

    /**
     * Absolute path of the chosen background photo, or null for the default look.
     * Only a path we own is kept: the picker's content:// grant dies with the
     * activity, so the picked image is copied into our own files dir instead.
     */
    var backgroundPhotoPath by mutableStateOf(
        prefs.getString(KEY_BACKGROUND, null)?.takeIf { File(it).isFile }
    )
        private set

    fun updateAllowConcurrent(value: Boolean) {
        allowConcurrent = value
        prefs.edit().putBoolean(KEY_CONCURRENT, value).apply()
    }

    /**
     * Copies the picked image into our own storage and points [backgroundPhotoPath]
     * at it. Blocking: call from Dispatchers.IO. Returns true when it worked.
     */
    fun importBackgroundPhoto(source: Uri): Boolean = runCatching {
        val target = File(appContext.filesDir, BACKGROUND_FILE)
        appContext.contentResolver.openInputStream(source)?.use { input ->
            target.outputStream().use { output -> input.copyTo(output) }
        } ?: return false
        prefs.edit().putString(KEY_BACKGROUND, target.absolutePath).apply()
        backgroundPhotoPath = target.absolutePath
        true
    }.getOrDefault(false)

    /** Drops the custom background and returns to the default look. */
    fun clearBackgroundPhoto() {
        backgroundPhotoPath?.let { File(it).delete() }
        prefs.edit().remove(KEY_BACKGROUND).apply()
        backgroundPhotoPath = null
    }

    private companion object {
        const val KEY_CONCURRENT = "allow_concurrent"
        const val KEY_BACKGROUND = "background_photo"
        const val BACKGROUND_FILE = "background_photo"
    }
}
