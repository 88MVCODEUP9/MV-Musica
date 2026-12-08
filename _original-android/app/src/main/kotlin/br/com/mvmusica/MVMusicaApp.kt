package br.com.mvmusica

import android.app.Application
import android.content.pm.ApplicationInfo
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MVMusicaApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    // WorkManager's androidx.startup initializer runs before Application.onCreate(),
    // i.e. before Hilt has injected the factory. Reading a not-yet-initialized
    // lateinit field there would crash the app on launch, so fall back to a plain
    // configuration: no worker is ever enqueued that early.
    override val workManagerConfiguration: Configuration
        get() = if (::workerFactory.isInitialized) {
            Configuration.Builder().setWorkerFactory(workerFactory).build()
        } else {
            Configuration.Builder().build()
        }

    override fun onCreate() {
        // StrictMode must be armed before super.onCreate() so it catches
        // work done during Hilt's own component initialization too.
        if (isDebuggable()) enableStrictModeDiagnostics()
        super.onCreate()
        // yt-dlp/FFmpeg initialization is deferred until the user opens the
        // download flow. Loading/extracting native tools at process startup
        // made unrelated playback and library use depend on downloader setup.
    }

    private fun isDebuggable(): Boolean =
        (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

    /**
     * Debug-only instrumentation: logs (does not crash) any disk, network or
     * otherwise slow call made from the main thread, with the exact stack
     * trace of where it happened. Use this if the splash/home screen ever
     * feels slow again — filter logcat for tag "StrictMode" and the offending
     * line will be right there, instead of guessing from a SurfaceFlinger log.
     */
    private fun enableStrictModeDiagnostics() {
        StrictMode.setThreadPolicy(
            StrictMode.ThreadPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build()
        )
        StrictMode.setVmPolicy(
            StrictMode.VmPolicy.Builder()
                .detectAll()
                .penaltyLog()
                .build()
        )
    }
}
