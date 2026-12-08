package br.com.mvmusica.service

import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.exoplayer.ExoPlayer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sleep timer: pauses playback after the chosen number of minutes.
 * Lives in a singleton (not in the screen) so it keeps counting in background.
 */
@Singleton
class SleepTimer @Inject constructor(private val player: ExoPlayer) {

    private val handler = Handler(Looper.getMainLooper())
    private val pauseRunnable: Runnable = Runnable {
        val endAt = endAtMillis ?: return@Runnable
        // postDelayed uses uptime, which stops during deep sleep: after waking up
        // the callback may run before the wall-clock deadline. Re-check and re-post.
        val remaining = endAt - System.currentTimeMillis()
        if (remaining > 0) {
            handler.postDelayed(pauseRunnable, remaining)
        } else {
            player.pause()
            endAtMillis = null
        }
    }

    /** Wall-clock time when playback will be paused, or null when the timer is off. */
    var endAtMillis by mutableStateOf<Long?>(null)
        private set

    fun start(minutes: Int) {
        handler.removeCallbacks(pauseRunnable)
        val delay = minutes * 60_000L
        endAtMillis = System.currentTimeMillis() + delay
        handler.postDelayed(pauseRunnable, delay)
    }

    fun cancel() {
        handler.removeCallbacks(pauseRunnable)
        endAtMillis = null
    }
}
