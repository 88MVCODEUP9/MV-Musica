package br.com.mvmusica.di

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import android.widget.Toast
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object PlayerModule {

    val MUSIC_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
        .setUsage(C.USAGE_MEDIA)
        .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
        .build()

    @Provides
    @Singleton
    fun provideExoPlayer(@ApplicationContext context: Context): ExoPlayer {
        return ExoPlayer.Builder(context).build().apply {
            // true = handle audio focus (pause for calls / other players).
            // "Permitir áudio simultâneo" in Settings flips this at runtime.
            setAudioAttributes(MUSIC_ATTRIBUTES, true)
            setHandleAudioBecomingNoisy(true)
            // Keeps the CPU awake so playback doesn't stall with the screen off.
            setWakeMode(C.WAKE_MODE_LOCAL)

            // Tells system/third-party equalizers which audio session to attach to.
            fun announceAudioSession(id: Int) {
                if (id == C.AUDIO_SESSION_ID_UNSET) return
                context.sendBroadcast(
                    Intent(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
                        .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, id)
                        .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                        .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
                )
            }
            announceAudioSession(audioSessionId)
            addListener(object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) =
                    announceAudioSession(audioSessionId)

                // A file that was deleted/moved or is corrupt used to leave the player
                // stuck in an error state: the play button did nothing. Skip it.
                override fun onPlayerError(error: PlaybackException) {
                    Toast.makeText(context, "Não foi possível tocar esta música", Toast.LENGTH_SHORT).show()
                    // Remove the bad item: skipping only works while there is a next one,
                    // and leaving it in the queue would make play() a no-op forever
                    // (the player stays IDLE with a playback error).
                    if (currentMediaItemIndex != C.INDEX_UNSET) {
                        removeMediaItem(currentMediaItemIndex)
                    }
                    if (mediaItemCount > 0) {
                        seekToDefaultPosition()
                        prepare()
                        play()
                    } else {
                        stop()
                    }
                }
            })
        }
    }
}
