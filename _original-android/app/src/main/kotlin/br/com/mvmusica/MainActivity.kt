package br.com.mvmusica

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import br.com.mvmusica.data.local.SettingsStore
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.data.provider.YoutubeShare
import br.com.mvmusica.data.repository.DownloadedSongsRepository
import br.com.mvmusica.di.PlayerModule
import br.com.mvmusica.service.PlaybackService
import br.com.mvmusica.service.SleepTimer
import br.com.mvmusica.ui.components.MainBottomNavigation
import br.com.mvmusica.ui.components.MiniPlayer
import br.com.mvmusica.ui.components.StorageAccessCard
import br.com.mvmusica.ui.downloads.rememberDownloadDeleter
import br.com.mvmusica.ui.navigation.AppActions
import br.com.mvmusica.ui.navigation.AppNavHost
import br.com.mvmusica.ui.navigation.Screen
import br.com.mvmusica.ui.permissions.rememberAudioLibraryAccess
import br.com.mvmusica.ui.permissions.rememberNotificationPermissionRequester
import br.com.mvmusica.ui.playback.liveVersionOf
import br.com.mvmusica.ui.playback.rememberPlaybackState
import br.com.mvmusica.ui.theme.MVMusicaTheme
import br.com.mvmusica.ui.viewmodel.BibliotecaViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var player: ExoPlayer
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var downloadedSongs: DownloadedSongsRepository
    @Inject lateinit var sleepTimer: SleepTimer
    private val sharedYoutubeLink = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyConcurrentAudio(settings.allowConcurrent)
        sharedYoutubeLink.value = savedInstanceState?.getString("pendingShare") ?: if (savedInstanceState == null) extractYoutubeLink(intent) else null
        setContent {
            MVMusicaTheme(darkTheme = true, dynamicColor = false) {
                MainAppContent(player, sharedYoutubeLink) {
                    sharedYoutubeLink.value = null
                    setIntent(Intent(this, MainActivity::class.java))
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Other intents (e.g. tapping the player notification) must not wipe a
        // shared YouTube link that is still waiting to be consumed.
        extractYoutubeLink(intent)?.let { sharedYoutubeLink.value = it }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("pendingShare", sharedYoutubeLink.value)
        super.onSaveInstanceState(outState)
    }

    private fun extractYoutubeLink(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND || intent.type != "text/plain") return null
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() ?: return null
        return YoutubeShare.extract(text)
    }

    /** true = the player pauses for other audio; false = plays alongside other apps. */
    private fun applyConcurrentAudio(allow: Boolean) {
        player.setAudioAttributes(PlayerModule.MUSIC_ATTRIBUTES, !allow)
    }

    private fun openSystemEqualizer() {
        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL)
            .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, player.audioSessionId)
            .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, packageName)
            .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "Este aparelho não tem um equalizador instalado", Toast.LENGTH_LONG).show()
        }
    }

    @Composable
    fun MainAppContent(
        player: ExoPlayer,
        sharedYoutubeLink: MutableState<String?>,
        onSharedLinkConsumed: () -> Unit
    ) {
        val navController = rememberNavController()
        val library: BibliotecaViewModel = hiltViewModel()
        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        // A link shared from YouTube opens the download tab with the link filled in.
        LaunchedEffect(sharedYoutubeLink.value) {
            if (sharedYoutubeLink.value != null) {
                navController.navigate(Screen.Download.route) { launchSingleTop = true }
            }
        }

        val deleteDownload = rememberDownloadDeleter(downloadedSongs) { library.syncSongs() }

        // Android 13+ system photo picker: no storage permission needed.
        val photoPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.PickVisualMedia()
        ) { uri -> uri ?: return@rememberLauncherForActivityResult
            scope.launch(Dispatchers.IO) { settings.importBackgroundPhoto(uri) } }

        val audioAccess = rememberAudioLibraryAccess { library.syncSongs() }
        val ensureNotificationPermission = rememberNotificationPermissionRequester()
        LaunchedEffect(Unit) { ensureNotificationPermission() }

        val songs by library.songs.collectAsState(initial = emptyList())
        val recentlyPlayed by library.recentlyPlayed.collectAsState(initial = emptyList())
        val playback = rememberPlaybackState(context, player, songs)
        // The player keeps the snapshot taken when the track started; the database row
        // keeps changing (favorite!). Show and toggle the live row, otherwise the heart
        // never changes and every tap re-applies the same stale value.
        val nowPlaying = liveVersionOf(playback.currentSong, songs)

        fun startSong(song: Song, queue: List<Song>) {
            playback.load(song, queue)
            ensureNotificationPermission()
            // PlaybackService owns the notification and keeps playing in background.
            ContextCompat.startForegroundService(context, Intent(context, PlaybackService::class.java))
            player.play()
            library.markPlayed(song)
            navController.navigate(Screen.Player.route) { launchSingleTop = true }
        }

        val actions = AppActions(
            startSong = ::startSong,
            toggleFavorite = library::toggleFavorite,
            refreshLibrary = { library.syncSongs() },
            deleteDownload = deleteDownload,
            findDeviceAudio = audioAccess::findDeviceAudio,
            openEqualizer = { openSystemEqualizer() },
            setAllowConcurrent = { allow ->
                settings.updateAllowConcurrent(allow)
                applyConcurrentAudio(allow)
            },
            changeBackgroundPhoto = {
                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
        )

        val route = navController.currentBackStackEntryAsState().value?.destination?.route

        val showBottomNavigation = route in setOf(
            Screen.Home.route,
            Screen.Search.route,
            Screen.Download.route,
            Screen.MeusMp3.route,
            Screen.Biblioteca.route,
            Screen.Playlists.route
        )

        Scaffold(
            bottomBar = {
                if (showBottomNavigation) MainBottomNavigation(navController)
            }
        ) { innerPadding ->
            Column(Modifier.fillMaxSize().padding(innerPadding)) {
                if (!audioAccess.granted) {
                    StorageAccessCard(onAllow = audioAccess::findDeviceAudio)
                }
                // weight(1f): the screens fill all the height they are given, so without
                // it nothing was left for the mini player below.
                AppNavHost(
                    navController = navController,
                    songs = songs,
                    recentlyPlayed = recentlyPlayed,
                    playback = playback,
                    nowPlaying = nowPlaying,
                    player = player,
                    settings = settings,
                    sleepTimer = sleepTimer,
                    sharedYoutubeLink = sharedYoutubeLink.value,
                    onSharedLinkConsumed = onSharedLinkConsumed,
                    actions = actions,
                    modifier = Modifier.weight(1f)
                )
                // The full player screen has its own controls; the mini player is for
                // every other screen, so playback stays one tap away while navigating.
                if (route != Screen.Player.route) {
                    MiniPlayer(
                        song = nowPlaying,
                        isPlaying = playback.isPlaying,
                        onOpen = { navController.navigate(Screen.Player.route) { launchSingleTop = true } },
                        onToggle = { playback.toggle() }
                    )
                }
            }
        }
    }
}
