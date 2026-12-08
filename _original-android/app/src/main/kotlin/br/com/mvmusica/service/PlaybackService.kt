package br.com.mvmusica.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import br.com.mvmusica.MainActivity
import br.com.mvmusica.R
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Owns the media session of the shared [ExoPlayer] and the player notification.
 *
 * The notification used to flicker and vanish because two things fought over the
 * same notification id: our static placeholder and Media3's automatic one (which
 * removes itself whenever its own controller isn't connected yet). Now there is a
 * single owner: this service builds the notification from the player state and
 * refreshes it on every player event. Media3's automatic notification is disabled
 * ([onUpdateNotification] is a no-op); the session stays registered so Bluetooth /
 * headset buttons and the lock screen keep working.
 *
 * Android 13+ also needs the POST_NOTIFICATIONS runtime permission (MainActivity asks).
 */
@AndroidEntryPoint
class PlaybackService : MediaSessionService() {

    @Inject lateinit var player: ExoPlayer
    private var mediaSession: MediaSession? = null
    private var isForeground = false

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = refreshNotification()
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        createChannel()
        val session = MediaSession.Builder(this, player)
            .setSessionActivity(openAppIntent())
            .build()
        mediaSession = session
        addSession(session)
        player.addListener(playerListener)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> if (player.isPlaying) player.pause() else player.play()
            ACTION_NEXT -> if (player.hasNextMediaItem()) player.seekToNextMediaItem()
            ACTION_PREVIOUS ->
                if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem() else player.seekTo(0L)
        }
        // startForegroundService() obliges us to call startForeground() within ~5s.
        // Notification button taps (intent has an action) come from startService(), so
        // no promise is owed - and starting a foreground service from the background
        // is restricted on Android 12+, so leave that to the player events.
        if (intent?.action == null) enterForeground()
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    /** Media3's own notification is disabled: this service posts it (see class doc). */
    @OptIn(UnstableApi::class)
    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) = Unit

    override fun onTaskRemoved(rootIntent: Intent?) {
        // isPlaying is false while buffering, and can be true even when
        // startForeground failed. Both cases must not leave a background service.
        if (!isForeground || !isPlayingOrLoading()) {
            player.pause()
            leaveForeground(removeNotification = true)
            stopSelf()
        }
    }

    override fun onDestroy() {
        player.removeListener(playerListener)
        leaveForeground(removeNotification = true)
        mediaSession?.run {
            release()
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun refreshNotification() {
        val manager = getSystemService(NotificationManager::class.java)
        if (player.mediaItemCount == 0 || player.playbackState == Player.STATE_IDLE) {
            leaveForeground(removeNotification = true)
            return
        }
        if (isPlayingOrLoading()) {
            enterForeground()
        } else {
            // Paused: let the user swipe it away, but keep it visible.
            if (isForeground) leaveForeground(removeNotification = false)
            manager.notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun enterForeground() {
        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
            isForeground = true
        } catch (_: RuntimeException) {
            // Android 12+ may refuse a foreground start from the background; never
            // crash the player for that - just show the notification normally.
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun leaveForeground(removeNotification: Boolean) {
        if (isForeground) {
            ServiceCompat.stopForeground(
                this,
                if (removeNotification) ServiceCompat.STOP_FOREGROUND_REMOVE
                else ServiceCompat.STOP_FOREGROUND_DETACH
            )
            isForeground = false
        } else if (removeNotification) {
            getSystemService(NotificationManager::class.java).cancel(NOTIFICATION_ID)
        }
    }

    private fun isPlayingOrLoading(): Boolean =
        player.isPlaying || (player.playWhenReady && player.playbackState == Player.STATE_BUFFERING)

    @OptIn(UnstableApi::class)
    private fun buildNotification(): Notification {
        val metadata = player.currentMediaItem?.mediaMetadata
        val playing = isPlayingOrLoading()

        val style = MediaStyle().setShowActionsInCompactView(0, 1, 2)
        mediaSession?.let { style.setMediaSession(it.sessionCompatToken) }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_music_note)
            .setContentTitle(metadata?.title ?: "MV Música")
            .setContentText(metadata?.artist ?: "")
            .setContentIntent(openAppIntent())
            .setOngoing(playing)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            // Without Media3's default provider we must ask for this ourselves:
            // otherwise Android 12+ delays the FGS notification by up to ~10 s.
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE)
                }
            }
            .addAction(R.drawable.ic_skip_previous, "Anterior", actionIntent(ACTION_PREVIOUS, 1))
            .addAction(
                if (playing) R.drawable.ic_pause else R.drawable.ic_play,
                if (playing) "Pausar" else "Tocar",
                actionIntent(ACTION_TOGGLE, 2)
            )
            .addAction(R.drawable.ic_skip_next, "Próxima", actionIntent(ACTION_NEXT, 3))
            .setStyle(style)
            .build()
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, PlaybackService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun openAppIntent(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun createChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.deleteNotificationChannel(OLD_CHANNEL_ID)
        if (manager.getNotificationChannel(CHANNEL_ID) == null) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Reprodução de música", NotificationManager.IMPORTANCE_LOW)
                    .apply { setShowBadge(false) }
            )
        }
    }

    private companion object {
        const val CHANNEL_ID = "mvmusica_playback_v2"
        const val OLD_CHANNEL_ID = "mvmusica_playback"
        const val NOTIFICATION_ID = 1001
        const val ACTION_TOGGLE = "br.com.mvmusica.action.TOGGLE"
        const val ACTION_NEXT = "br.com.mvmusica.action.NEXT"
        const val ACTION_PREVIOUS = "br.com.mvmusica.action.PREVIOUS"
    }
}
