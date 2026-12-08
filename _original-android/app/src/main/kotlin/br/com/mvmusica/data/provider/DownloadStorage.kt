package br.com.mvmusica.data.provider

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import br.com.mvmusica.data.local.Song
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Publishes finished MP3s to shared Music; yt-dlp only writes private staging files. */
@Singleton
class DownloadStorage @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val publicMusicDir: File get() = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC), FOLDER_NAME)
    val downloadsRoot: File get() = publicMusicDir
    val scratchDir: File get() = File(context.filesDir, "scratch").apply { mkdirs() }
    private val artworkDir: File get() = File(context.filesDir, "artwork").apply { mkdirs() }
    val artworkDirectory: File get() = artworkDir

    suspend fun migrateLegacyDownloads(onMoved: (List<Pair<String, Uri>>) -> Unit) {
        val legacy = context.getExternalFilesDir(Environment.DIRECTORY_MUSIC) ?: return
        legacy.listFiles()?.filter { it.isFile && it.extension.equals("mp3", true) }?.forEach { file ->
            // Delete the original only after publication succeeds; never overwrite public files.
            val uri = saveMp3ToPublicStore(file, file.nameWithoutExtension, null)
            onMoved(listOf("${Song.DOWNLOAD_ID_PREFIX}${file.name}" to uri))
            file.delete()
        }
    }

    /** The MP3 on disk for [song], or null when the row points at a content uri. */
    fun audioFileOf(song: Song): File? {
        val raw = song.path.takeIf { it.isNotBlank() } ?: return null
        if (raw.startsWith("content://")) return null
        val file = File(if (raw.startsWith("file://")) Uri.parse(raw).path ?: return null else raw)
        return file.takeIf { it.isFile }
    }

    fun hasAudioFile(song: Song): Boolean {
        if (!song.path.startsWith("content://")) return audioFileOf(song) != null
        return try {
            context.contentResolver.openAssetFileDescriptor(Uri.parse(song.path), "r")?.use { true } ?: false
        } catch (_: java.io.FileNotFoundException) { false }
        // A revoked permission is not a deleted file. Let the caller keep the database intact.
    }

    /** True when [path] points inside the folder this app downloads into. */
    fun ownsPath(path: String?): Boolean {
        val candidate = path?.takeIf(String::isNotBlank) ?: return false
        val root = publicMusicDir.absolutePath
        return candidate == root || candidate.startsWith(root + File.separator)
    }

    /** A pending row hides partial copies. Roll back on every publication failure. */
    suspend fun saveMp3ToPublicStore(file: File, title: String, artist: String?): Uri {
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val values = android.content.ContentValues().apply {
            put(MediaStore.Audio.Media.DISPLAY_NAME, file.name)
            put(MediaStore.Audio.Media.MIME_TYPE, "audio/mpeg")
            put(MediaStore.Audio.Media.TITLE, title)
            put(MediaStore.Audio.Media.ARTIST, artist ?: "Artista desconhecido")
            put(MediaStore.Audio.Media.IS_MUSIC, 1)
            put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/$FOLDER_NAME/")
            put(MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: error("Não foi possível criar o MP3 público.")
        try {
            val output = resolver.openOutputStream(uri) ?: error("Não foi possível gravar o MP3.")
            output.use { target -> file.inputStream().use { it.copyTo(target) } }
            check(resolver.update(uri, android.content.ContentValues().apply {
                put(MediaStore.Audio.Media.IS_PENDING, 0)
            }, null, null) == 1) { "Não foi possível publicar o MP3." }
            return uri
        } catch (error: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw error
        }
    }

    fun publishedDownloadId(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(MediaStore.Audio.Media.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) return Song.DOWNLOAD_ID_PREFIX + cursor.getString(0)
        }
        error("Não foi possível consultar o MP3 publicado.")
    }

    /** Drops the .part / cover / temp leftovers yt-dlp leaves beside the MP3. */
    fun deleteSidecarFiles(mp3: File) {
        mp3.parentFile?.listFiles()?.forEach { sibling ->
            // Only ever removes images: a .mp3 in here is either the download we are
        // finishing or another song, and deleting it would lose the user's music.
        if (sibling.name != mp3.name && sibling.extension != "mp3" && sibling.isImage) sibling.delete()
        }
    }

    /** Stores the embedded cover in the private cache; returns its uri. */
    fun saveArtwork(audioFile: File, bytes: ByteArray): String? = runCatching {
        artworkDir.mkdirs()
        artworkFileFor(audioFile).writeBytes(bytes)
        Uri.fromFile(artworkFileFor(audioFile)).toString()
    }.getOrNull()

    /**
     * Includes the private staging directory in the name. Two downloads can have
     * the same MP3 name, but they must never share or overwrite each other's cover.
     */
    fun artworkFileFor(audioFile: File): File {
        val owner = audioFile.parentFile?.name.orEmpty().ifBlank { "legacy" }
        return File(artworkDir, "$owner-${audioFile.name}")
    }

    fun deleteArtwork(audioFile: File) {
        artworkFileFor(audioFile).delete()
    }

    fun deleteArtworkUri(artworkUri: String?) {
        val raw = artworkUri?.takeIf { it.isNotBlank() && !it.startsWith("content://") } ?: return
        val file = File(if (raw.startsWith("file://")) Uri.parse(raw).path ?: return else raw)
        if (file.parentFile == artworkDir) file.delete()
    }

    /**
     * Moves a cover that an older version left next to the MP3 into the private
     * cache. Returns the new uri, or null when there is nothing to move.
     */
    fun migrateLegacyArtwork(audioFile: File, legacyUri: String): String? {
        val raw = legacyUri.takeIf { it.isNotBlank() && !it.startsWith("content://") } ?: return null
        val legacyFile = File(if (raw.startsWith("file://")) Uri.parse(raw).path ?: return null else raw)
        if (!legacyFile.isFile || legacyFile.parentFile != audioFile.parentFile) return null
        val moved = runCatching {
            artworkDir.mkdirs()
            legacyFile.copyTo(artworkFileFor(audioFile), overwrite = true).also { legacyFile.delete() }
            Uri.fromFile(artworkFileFor(audioFile)).toString()
        }.getOrNull()
        return moved
    }

    /** Deletes cached covers whose MP3 is gone. [keep] holds the surviving names. */
    fun purgeOrphanArtwork(keep: Set<String>) {
        artworkDir.listFiles()?.forEach { cover ->
            if (cover.name !in keep) cover.delete()
        }
    }

    /** Deletes the MP3 for [song] together with its cached cover. */
    fun deleteAudioFile(song: Song): Boolean {
        if (song.path.startsWith("content://")) {
            val deleted = context.contentResolver.delete(Uri.parse(song.path), null, null) > 0
            if (deleted) deleteArtworkUri(song.artworkUri)
            return deleted
        }
        return audioFileOf(song)?.let { file ->
            val deleted = file.delete()
            if (deleted) { deleteArtwork(file); scanFile(file) }
            deleted
        } ?: false
    }

    fun scanFile(file: File) {
        android.media.MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("audio/mpeg"), null)
    }

    companion object {
        const val TAG = "DownloadStorageML"
        const val FOLDER_NAME = "MV Musica"
    }

/** Image extensions, lowercased. Anything else in the folder is left alone. */
private val File.isImage: Boolean
    get() = extension.lowercase() in setOf("webp", "jpg", "jpeg", "png", "gif", "bmp")
}
