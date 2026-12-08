package br.com.mvmusica.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.media3.exoplayer.ExoPlayer
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import br.com.mvmusica.data.local.SettingsStore
import br.com.mvmusica.data.local.Song
import br.com.mvmusica.service.SleepTimer
import br.com.mvmusica.ui.playback.PlaybackState
import br.com.mvmusica.ui.screens.DownloadScreen
import br.com.mvmusica.ui.screens.HomeScreen
import br.com.mvmusica.ui.screens.LibraryScreen
import br.com.mvmusica.ui.screens.MeusMp3Screen
import br.com.mvmusica.ui.screens.NowPlayingScreen
import br.com.mvmusica.ui.screens.PlaylistScreen
import br.com.mvmusica.ui.screens.SearchScreen
import br.com.mvmusica.ui.screens.SettingsScreen

/** What the screens can ask the host (activity) to do. One place instead of 8 parameters. */
@Immutable
class AppActions(
    val startSong: (Song, List<Song>) -> Unit,
    val toggleFavorite: (Song) -> Unit,
    val refreshLibrary: () -> Unit,
    val deleteDownload: (Song) -> Unit,
    val findDeviceAudio: () -> Unit,
    val openEqualizer: () -> Unit,
    val setAllowConcurrent: (Boolean) -> Unit,
    val changeBackgroundPhoto: () -> Unit
)

/** Every route of the app and the screen behind it. */
@Composable
fun AppNavHost(
    navController: NavHostController,
    songs: List<Song>,
    recentlyPlayed: List<Song>,
    playback: PlaybackState,
    nowPlaying: Song?,
    player: ExoPlayer,
    settings: SettingsStore,
    sleepTimer: SleepTimer,
    sharedYoutubeLink: String?,
    onSharedLinkConsumed: () -> Unit,
    actions: AppActions,
    modifier: Modifier = Modifier
) {
    val currentSongId = nowPlaying?.id
    // Home and Search hide short audio (< 80 s); their playback queues must use
    // the same filter, otherwise "next" plays a notification sound they never listed.
    val playableSongs = songs.filter { it.durationMs > Song.MIN_LISTED_DURATION_MS }
    NavHost(navController = navController, startDestination = Screen.Home.route, modifier = modifier) {
        composable(Screen.Home.route) {
            HomeScreen(
                songs = songs,
                recentlyPlayed = recentlyPlayed,
                onPlay = { actions.startSong(it, playableSongs) },
                onSearch = { navController.navigate(Screen.Search.route) },
                onPlaylists = { navController.navigate(Screen.Playlists.route) { launchSingleTop = true } },
                onDownloads = { navController.navigate(Screen.Download.route) { launchSingleTop = true } },
                onSettings = { navController.navigate(Screen.Configuracoes.route) { launchSingleTop = true } },
                onFavorite = actions.toggleFavorite,
                backgroundPhoto = settings.backgroundPhotoPath,
                currentSongId = currentSongId,
                isPlaying = playback.isPlaying
            )
        }
        composable(Screen.Search.route) {
            SearchScreen(
                songs = songs,
                onPlay = { actions.startSong(it, playableSongs) },
                onFavorite = actions.toggleFavorite,
                onBack = { navController.popBackStack() },
                currentSongId = currentSongId,
                isPlaying = playback.isPlaying
            )
        }
        composable(Screen.Biblioteca.route) {
            LibraryScreen(
                songs = songs,
                onPlay = { actions.startSong(it, songs) },
                onFavorite = actions.toggleFavorite,
                onRefresh = actions.refreshLibrary,
                onDeleteDownload = actions.deleteDownload,
                currentSongId = currentSongId,
                isPlaying = playback.isPlaying
            )
        }
        composable(Screen.Playlists.route) {
            PlaylistScreen(
                songs = songs,
                onPlay = { song, playlistSongs -> actions.startSong(song, playlistSongs) },
                onBack = { navController.popBackStack() },
                currentSongId = currentSongId,
                isPlaying = playback.isPlaying
            )
        }
        composable(Screen.Download.route) {
            DownloadScreen(
                onBack = { navController.popBackStack() },
                initialUrl = sharedYoutubeLink,
                onInitialUrlConsumed = onSharedLinkConsumed,
                onPlayDownloaded = { actions.startSong(it, songs) },
                onOpenMyMp3 = { navController.navigate(Screen.MeusMp3.route) { launchSingleTop = true } }
            )
        }
        composable(Screen.MeusMp3.route) {
            MeusMp3Screen(
                onBack = { navController.popBackStack() },
                onPlay = { actions.startSong(it, songs) },
                onDelete = actions.deleteDownload,
                onGoToDownload = { navController.navigate(Screen.Download.route) { launchSingleTop = true } }
            )
        }
        composable(Screen.Player.route) {
            NowPlayingScreen(
                song = nowPlaying,
                isPlaying = playback.isPlaying,
                player = player,
                onBack = { navController.popBackStack() },
                onToggle = { playback.toggle() },
                onNext = { playback.next() },
                onPrevious = { playback.previous() },
                onSeek = { playback.seekTo(it) },
                shuffleEnabled = playback.shuffleEnabled,
                repeatEnabled = playback.repeatEnabled,
                onToggleShuffle = { playback.toggleShuffle() },
                onToggleRepeat = { playback.toggleRepeat() },
                onFavorite = nowPlaying?.let { song -> { actions.toggleFavorite(song) } }
            )
        }
        composable(Screen.Configuracoes.route) {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                timerEndAtMillis = sleepTimer.endAtMillis,
                onTimerSelect = { minutes ->
                    if (minutes == null) sleepTimer.cancel() else sleepTimer.start(minutes)
                },
                onOpenEqualizer = actions.openEqualizer,
                onFindFiles = actions.findDeviceAudio,
                varAllowConcurrent = settings.allowConcurrent,
                onAllowConcurrentToggle = actions.setAllowConcurrent,
                varOnChangePhoto = actions.changeBackgroundPhoto,
                backgroundPhoto = settings.backgroundPhotoPath
            )
        }
    }
}
