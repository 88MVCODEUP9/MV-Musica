package br.com.mvmusica.ui.playback

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.service.PlaybackService

/**
 * What the screens need to know about the (single, shared) [ExoPlayer], as Compose
 * state, plus the handful of commands they send back. Playback itself is untouched:
 * this class only mirrors the player and forwards calls to it.
 */
@Stable
class PlaybackState(private val context: Context, private val player: ExoPlayer) {

    /** The song loaded in the player (a snapshot: see [liveVersionOf] for the fresh row). */
    var currentSong by mutableStateOf<Song?>(null)
        private set
    var isPlaying by mutableStateOf(player.isPlaying)
        private set
    var shuffleEnabled by mutableStateOf(player.shuffleModeEnabled)
        private set
    var repeatEnabled by mutableStateOf(player.repeatMode == Player.REPEAT_MODE_ONE)
        private set

    /** Freshest library list; the player listener must never see the empty first one. */
    internal var latestSongs: List<Song> = emptyList()

    private val listener = object : Player.Listener {
        override fun onEvents(p: Player, events: Player.Events) {
            isPlaying = p.isPlaying
            if (events.contains(Player.EVENT_MEDIA_ITEM_TRANSITION) ||
                events.contains(Player.EVENT_PLAYBACK_STATE_CHANGED)
            ) {
                val mediaId = p.currentMediaItem?.mediaId
                currentSong = when {
                    mediaId == null || p.mediaItemCount == 0 -> null
                    else -> latestSongs.firstOrNull { it.id == mediaId } ?: currentSong
                }
            }
        }
    }

    internal fun attach() = player.addListener(listener)

    internal fun detach() = player.removeListener(listener)

    /** Reopening the app while music plays in background: pick the song back up. */
    internal fun restoreCurrentIfNeeded(songs: List<Song>) {
        if (currentSong != null) return
        val id = player.currentMediaItem?.mediaId ?: return
        currentSong = songs.firstOrNull { it.id == id }
    }

    /** Loads [queue] into the player starting at [song]; the caller then starts playback. */
    fun load(song: Song, queue: List<Song>) {
        // A song can be tapped before the library Flow emits its row (cold start,
        // right after a download). Never load an empty queue or silently play a
        // different song: put the tapped song at the front of the queue instead.
        val resolved = queueFor(song, queue)
        player.setMediaItems(resolved.map { it.toMediaItem() }, startIndexOf(resolved, song), 0L)
        player.prepare()
        currentSong = song
    }

    /** Any control can resume playback; make sure the media session is alive first. */
    private fun ensureService() {
        ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
    }

    fun toggle() {
        ensureService()
        val active = player.isPlaying ||
            (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)
        if (active) player.pause() else player.play()
    }

    fun next() {
        ensureService()
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun previous() {
        ensureService()
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L)
    }

    fun seekTo(positionMs: Long) {
        ensureService()
        player.seekTo(positionMs)
    }

    fun toggleShuffle() {
        shuffleEnabled = !shuffleEnabled
        player.shuffleModeEnabled = shuffleEnabled
    }

    fun toggleRepeat() {
        repeatEnabled = !repeatEnabled
        player.repeatMode = if (repeatEnabled) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }
}

/** Creates the [PlaybackState] for [player] and keeps it in sync with the library list. */
@Composable
fun rememberPlaybackState(context: Context, player: ExoPlayer, songs: List<Song>): PlaybackState {
    val state = remember(player) { PlaybackState(context, player) }
    SideEffect { state.latestSongs = songs }
    LaunchedEffect(songs) { state.restoreCurrentIfNeeded(songs) }
    DisposableEffect(player) {
        state.attach()
        onDispose { state.detach() }
    }
    return state
}

/** How a [Song] is described to the player (id, uri and what the notification shows). */
fun Song.toMediaItem(): MediaItem = MediaItem.Builder()
    .setMediaId(id)
    .setUri(path)
    .setMediaMetadata(
        MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artist)
            .setArtworkUri(artworkUri?.let(Uri::parse))
            .build()
    )
    .build()
