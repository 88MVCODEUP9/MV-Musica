package br.com.mvmusica.data.provider

import android.content.ContentUris
import android.net.Uri
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import br.com.mvmusica.data.local.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Date
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MediaStoreManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    suspend fun getLocalSongs(): List<Song> = withContext(Dispatchers.IO) {
        val songs = mutableListOf<Song>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DATE_ADDED)
            // Reconstruct downloads from the public folder, even with an empty database.
            add(MediaStore.Audio.Media.RELATIVE_PATH)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
        }
        val selection = "(${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > ?) OR ${MediaStore.Audio.Media.RELATIVE_PATH} = ?"
        val args = arrayOf(Song.MIN_LISTED_DURATION_MS.toString(), "Music/${DownloadStorage.FOLDER_NAME}/")
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"

        context.contentResolver.query(collection, projection.toTypedArray(), selection, args, sortOrder)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.RELATIVE_PATH)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val isDownload = cursor.getString(pathCol) == "Music/${DownloadStorage.FOLDER_NAME}/"
                if (isDownload && !cursor.getString(nameCol).orEmpty().endsWith(".mp3", true)) continue
                val id = cursor.getLong(idCol)
                val albumId = cursor.getLong(albumCol)
                val songUri = ContentUris.withAppendedId(collection, id)
                val albumArt = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"), albumId
                )
                songs += Song(
                    id = if (isDownload) "${Song.DOWNLOAD_ID_PREFIX}${cursor.getString(nameCol)}" else "device:$id",
                    title = cursor.getString(titleCol)?.takeIf(String::isNotBlank) ?: "Sem título",
                    artist = cursor.getString(artistCol)?.takeIf(String::isNotBlank) ?: "Artista desconhecido",
                    path = songUri.toString(),
                    addedDate = Date(cursor.getLong(dateCol) * 1000L),
                    durationMs = cursor.getLong(durationCol),
                    artworkUri = albumArt.toString()
                )
            }
        }
        songs
    }
}
