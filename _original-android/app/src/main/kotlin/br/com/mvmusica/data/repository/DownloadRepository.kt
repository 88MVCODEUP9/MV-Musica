package br.com.mvmusica.data.repository

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.provider.DownloadStorage
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Date
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DownloadRepository @Inject constructor(
    private val youtubeDL: YoutubeDL,
    private val storage: DownloadStorage,
    @ApplicationContext private val context: Context
) {
    /** Atualiza o yt-dlp pelo canal estável. O FFmpeg é distribuído no APK. */
    suspend fun updateTools(): String = withContext(Dispatchers.IO) {
        ensureToolsInitialized()
        youtubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        "yt-dlp atualizado pelo canal estável. O FFmpeg já está incluído no app (versão da biblioteca 0.18.1)."
    }

    suspend fun download(
        url: String,
        onProgress: (percent: Int, etaSeconds: Long) -> Unit = { _, _ -> },
        /** Lets the caller kill the native process when the coroutine is cancelled. */
        onProcessId: (String) -> Unit = {}
    ): Song = withContext(Dispatchers.IO) {
        ensureToolsInitialized()
        require(isSupportedVideoUrl(url)) { "Cole um link válido de YouTube." }
        val directory = File(storage.scratchDir, UUID.randomUUID().toString())
        directory.mkdirs()

        // yt-dlp names the file "<title>-<video id>.mp3" directly inside the folder:
        // flat so a FileObserver on the folder sees every file that comes or goes.
        val knownBefore = directory.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".mp3") }
            ?.map { it.name }
            ?.toSet()
            .orEmpty()
        val startedAt = System.currentTimeMillis()
        val request = YoutubeDLRequest(url.trim())
        request.addOption("--no-playlist")
        // Ask only for an audio stream. Without this, yt-dlp can resolve a
        // video+audio format first and discard the video during extraction.
        request.addOption("-f", "bestaudio/best")
        // YouTube commonly splits audio into many DASH fragments. Downloading
        // a few fragments in parallel reduces network wait without lowering
        // the resulting MP3 quality.
        request.addOption("--concurrent-fragments", "4")
        request.addOption("-x")
        request.addOption("--audio-format", "mp3")
        // Quality 0 forces the slowest/best VBR encode. Quality 2 is still high
        // quality for a phone player and noticeably reduces the FFmpeg phase.
        request.addOption("--audio-quality", "2")
        request.addOption("--embed-metadata")
        request.addOption("--embed-thumbnail")
        request.addOption("--no-mtime")
        // The output template MUST carry the folder: without a directory component
        // yt-dlp resolves it against its own working directory (inside the read-only
        // extracted Python package), so writing the .webp cover fails with
        // "Read-only file system". Keep it flat, the FileObserver relies on that.
        request.addOption("-o", File(directory, "%(title)s-%(id)s.%(ext)s").absolutePath)
        val processId = UUID.randomUUID().toString()
        onProcessId(processId)
        val downloadStartedAt = System.currentTimeMillis()

        try {
            // youtubedl-android 0.18.x expects the process id before its
            // three-argument progress callback (percentage, ETA, output line).
            youtubeDL.execute(request, processId) { percent, eta, _ ->
                onProgress(percent.toInt().coerceIn(0, 100), eta.toLong().coerceAtLeast(0L))
            }
            Log.d(TAG, "yt-dlp terminou em ${elapsedSeconds(downloadStartedAt)} s")
            // The native call is blocking: cancellation is only observed here.
            ensureActive()
            val candidates = directory.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".mp3") }
                .orEmpty()
            // Prefer a brand new file; fall back to a re-download of a known name.
            val file = candidates.filterNot { it.name in knownBefore }.maxByOrNull(File::lastModified)
                ?: candidates.filter { it.lastModified() >= startedAt - RELOAD_TOLERANCE_MS }.maxByOrNull(File::lastModified)
                ?: error("O download terminou, mas o arquivo MP3 não foi encontrado.")
            // Drop the cover/.part leftovers BEFORE anything can notice them: a stray
            // .webp next to the MP3 is what the system gallery picks up.
            storage.deleteSidecarFiles(file)
            // Read metadata once. This also extracts the embedded cover into
            // private storage; reading the same MP3 twice added avoidable delay
            // after yt-dlp had already finished.
            val song = file.toSong()
            ensureActive()
            Log.d(TAG, "metadados lidos em ${elapsedSeconds(downloadStartedAt)} s")

            // Persist into MediaStore so the file appears in the system library
            // and survives app uninstallation.
            val uri = storage.saveMp3ToPublicStore(file, song.title, song.artist)
            Log.d(TAG, "download publicado em ${elapsedSeconds(downloadStartedAt)} s")
            song.copy(id = storage.publishedDownloadId(uri), path = uri.toString())
        } catch (error: Exception) {
            if (error is CancellationException) throw error
            Log.e(TAG, "Falha ao baixar áudio", error)
            val details = error.message.orEmpty()
            if (details.contains("HTTP Error 403", ignoreCase = true) ||
                details.contains("HTTP Error 429", ignoreCase = true)
            ) {
                throw IllegalStateException(
                    "O YouTube recusou a solicitação (HTTP 403/429). Atualize as ferramentas nesta tela e tente novamente mais tarde; o YouTube também pode limitar temporariamente o acesso.",
                    error
                )
            }
            throw error
        } finally {
            // Cleanup must happen even after cancellation, but cancellation must
            // not interrupt the deletion itself.
            withContext(NonCancellable) { directory.deleteRecursively() }
        }
    }

    fun cancel(processId: String) {
        runCatching { youtubeDL.destroyProcessById(processId) }
    }

    private fun isSupportedVideoUrl(value: String): Boolean = runCatching {
        val uri = android.net.Uri.parse(value.trim())
        val host = uri.host?.lowercase().orEmpty()
        uri.scheme in setOf("http", "https") &&
            (host == "youtu.be" || host == "youtube.com" || host.endsWith(".youtube.com") || host == "m.youtube.com")
    }.getOrDefault(false)

    private fun ensureToolsInitialized() {
        synchronized(TOOLS_INIT_LOCK) {
            if (youtubeDLInitialized && ffmpegInitialized) return
            try {
                if (!youtubeDLInitialized) {
                    youtubeDL.init(context)
                    youtubeDLInitialized = true
                }
                if (!ffmpegInitialized) {
                    FFmpeg.getInstance().init(context)
                    ffmpegInitialized = true
                }
            } catch (error: Exception) {
                throw IllegalStateException(
                    "Não foi possível preparar yt-dlp/FFmpeg. Reinicie o app e tente atualizar as ferramentas novamente.",
                    error
                )
            }
        }
    }

    private fun File.toSong(): Song {
        val metadata = MediaMetadataRetriever()
        val title: String
        val artist: String
        val duration: Long
        val coverUri: String?
        try {
            metadata.setDataSource(absolutePath)
            title = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.takeIf { it.isNotBlank() } ?: nameWithoutExtension
            artist = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.takeIf { it.isNotBlank() }
                ?: metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST)
                    ?.takeIf { it.isNotBlank() }
                ?: "Artista desconhecido"
            duration = metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            coverUri = metadata.embeddedPicture?.let { bytes ->
                // Cover goes to the app-private artwork cache: it is never indexed by
                // the gallery and never shows up as a media item on its own.
                storage.saveArtwork(this, bytes)
            }
        } finally {
            metadata.release()
        }
        return Song(
            id = "${Song.DOWNLOAD_ID_PREFIX}$name",
            title = title,
            artist = artist,
            path = android.net.Uri.fromFile(this).toString(),
            addedDate = Date(lastModified()),
            durationMs = duration,
            artworkUri = coverUri
        )
    }

    private companion object {
        const val TAG = "MVDownload"
        const val MP3 = "mp3"

        /** Filesystem timestamp jitter when a file is replaced by a re-download. */
        const val RELOAD_TOLERANCE_MS = 2_000L
        val TOOLS_INIT_LOCK = Any()
        @Volatile var youtubeDLInitialized = false
        @Volatile var ffmpegInitialized = false
    }

    private fun elapsedSeconds(startedAt: Long): Long =
        (System.currentTimeMillis() - startedAt) / 1_000L
}
