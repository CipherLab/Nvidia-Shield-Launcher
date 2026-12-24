package dev.mat.shieldlauncher

import android.app.Application
import android.app.PendingIntent
import android.content.pm.ApplicationInfo
import dev.mat.shieldlauncher.history.HistoryStore
import dev.mat.shieldlauncher.history.WatchEntry
import dev.mat.shieldlauncher.media.MusicMemory
import dev.mat.shieldlauncher.media.NowPlayingRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** The Continue watching row is parked (owner, 2026-12-20); it feeds the top-right card instead. */
const val CONTINUE_WATCHING_ENABLED = false

/** Record what's watched (not music), for the top-right "Continue" card (owner, 2026-12-24). */
const val RECORD_WATCHING = true

/** Music apps get the now-playing controls; everything else gets the Continue card. */
private val MUSIC_APPS = setOf("com.spotify.tv.android", "com.google.android.youtube.tvmusic", "com.amazon.music.tv", "com.pandora.android.atv")

/**
 * Process-wide pieces that must outlive the home screen: the media-session reader and
 * the watch history it feeds. Started by the media listener service and by the home screen.
 */
class LauncherApp : Application() {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    override fun onCreate() {
        super.onCreate()
        scope.launch(Dispatchers.IO) { runCatching { dev.mat.shieldlauncher.sound.UiSounds.init(this@LauncherApp) } }
    }
    val history by lazy { HistoryStore(this, scope) }
    /** Each app's "back to what's playing" link, by app and title. Lost on restart. */
    private val resumeLinks = mutableMapOf<String, PendingIntent>()

    val nowPlaying by lazy {
        NowPlayingRepository(this, ::isMusicApp) { snap ->
            if (!RECORD_WATCHING || isMusicApp(snap.packageName)) return@NowPlayingRepository
            snap.sessionActivity?.let { resumeLinks["${snap.packageName}/${snap.title}"] = it }
            history.record(
                WatchEntry(snap.packageName, snap.title, snap.subtitle, snap.positionMs, snap.durationMs, System.currentTimeMillis(), null),
                snap.art,
            )
        }
    }

    /** The last song, for when the music app has been closed. */
    val musicMemory by lazy { MusicMemory(this, scope).also { it.follow(nowPlaying.state) } }

    /** Best effort: resume the exact show, else open where the app last was, else open the app. */
    fun resume(e: WatchEntry, openApp: (String) -> Unit) {
        val send: (PendingIntent?) -> Unit = { pi ->
            if (pi == null || runCatching { pi.send() }.isFailure) openApp(e.packageName)
        }
        if (nowPlaying.resumeLive(e.packageName, e.title, send)) return
        val link = resumeLinks["${e.packageName}/${e.title}"]
        if (link != null) send(link) else openApp(e.packageName)
    }

    fun isMusicApp(pkg: String): Boolean = pkg in MUSIC_APPS || runCatching {
        packageManager.getApplicationInfo(pkg, 0).category == ApplicationInfo.CATEGORY_AUDIO
    }.getOrDefault(false)
}
