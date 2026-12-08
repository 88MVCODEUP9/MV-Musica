package br.com.mvmusica.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import br.com.mvmusica.data.repository.DownloadRepository
import br.com.mvmusica.data.repository.LibraryRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject

@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: DownloadRepository,
    private val libraryRepository: LibraryRepository
) : CoroutineWorker(context, params) {
    @Volatile private var activeProcessId: String? = null

    override suspend fun doWork(): Result {
        val url = inputData.getString("url") ?: return Result.failure()
        return try {
            val song = repository.download(
                url,
                onProgress = { progress, eta ->
                    setProgressAsync(Data.Builder().putInt("progress", progress).putLong("etaSeconds", eta).build())
                },
                onProcessId = { activeProcessId = it }
            )
            libraryRepository.addSong(song)
            Result.success(Data.Builder().putString("songId", song.id).build())
        } catch (error: Exception) {
            activeProcessId?.let(repository::cancel)
            Result.failure(Data.Builder().putString("error", error.message).build())
        }
    }
}
