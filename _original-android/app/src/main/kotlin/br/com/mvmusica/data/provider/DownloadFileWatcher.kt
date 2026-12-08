package br.com.mvmusica.data.provider

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Signals "the download folder changed on disk" — usually the user deleted an MP3
 * in the system file manager, outside the app.
 *
 * Deliberately event driven: no polling, no timer, no full library rescan. A burst
 * of events (for example while a download is being written) is coalesced into a
 * single signal after a short quiet period, so the folder is re-checked once, never
 * in a loop.
 */
@Singleton
class DownloadFileWatcher @Inject constructor(
    @dagger.hilt.android.qualifiers.ApplicationContext private val context: android.content.Context
) {
    private val _changes = MutableSharedFlow<Unit>(
        replay = 0,
        extraBufferCapacity = 1,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    /** One signal per settled batch of filesystem events. */
    val changes: SharedFlow<Unit> = _changes.asSharedFlow()

    // Lives as long as the process (this is a @Singleton): the watcher must keep
    // running while the user browses other screens.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()
    private var observer: android.database.ContentObserver? = null
    private var pendingSignal: Job? = null

    /** Idempotent, so any screen may call it. */
    fun start() {
        synchronized(lock) {
            if (observer != null) return
            observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) { signalChange() }
            }.also {
                context.contentResolver.registerContentObserver(android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, true, it)
            }
        }
    }

    /** Emits one signal once the folder has been quiet for [QUIET_PERIOD_MS]. */
    private fun signalChange() {
        synchronized(lock) {
            pendingSignal?.cancel()
            pendingSignal = scope.launch {
                delay(QUIET_PERIOD_MS)
                _changes.tryEmit(Unit)
            }
        }
    }

    private companion object {
        /** Long enough to swallow a whole download, short enough to feel instant. */
        const val QUIET_PERIOD_MS = 700L

    }
}