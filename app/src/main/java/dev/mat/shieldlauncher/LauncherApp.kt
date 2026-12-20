package dev.mat.shieldlauncher

import android.app.Application
import android.content.pm.ApplicationInfo
import dev.mat.shieldlauncher.history.HistoryStore
import dev.mat.shieldlauncher.history.WatchEntry
import dev.mat.shieldlauncher.media.NowPlayingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Music apps never go in Continue watching. */
private val MUSIC_APPS = setOf("com.spotify.tv.android", "com.google.android.youtube.tvmusic", "com.amazon.music.tv")

/**
 * Process-wide pieces that must outlive the home screen: the media-session reader and
 * the watch history it feeds. Started by the media listener service and by the home screen.
 */
class LauncherApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val history by lazy { HistoryStore(this, scope) }
    val nowPlaying by lazy {
        NowPlayingRepository(this) { snap ->
            if (!isMusicApp(snap.packageName)) history.record(
                WatchEntry(snap.packageName, snap.title, snap.subtitle, snap.positionMs, snap.durationMs, System.currentTimeMillis(), null),
                snap.art,
            )
        }
    }

    private fun isMusicApp(pkg: String): Boolean = pkg in MUSIC_APPS || runCatching {
        packageManager.getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_AUDIO
    }.getOrDefault(false)
}
