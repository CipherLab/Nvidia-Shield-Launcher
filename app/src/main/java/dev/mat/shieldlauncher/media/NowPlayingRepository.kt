package dev.mat.shieldlauncher.media

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.KeyEvent
import android.graphics.Bitmap
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class NowPlaying(
    val packageName: String,
    val title: String,
    val artist: String?,
    val art: Bitmap?,
    val isPlaying: Boolean,
    /** False when it's only remembered: the app has nothing loaded any more. */
    val live: Boolean = true,
)

/**
 * What any app is playing, from Android's media sessions. Needs notification-listener
 * access (granted once over adb); without it, state stays null.
 */
/** A snapshot of a playing or paused session, for the watch history. */
data class SessionSnapshot(
    val packageName: String,
    val title: String,
    val subtitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val art: Bitmap?,
    /** The app's own "back to what's playing" link, if it provides one. In memory only. */
    val sessionActivity: android.app.PendingIntent?,
)

class NowPlayingRepository(
    private val context: Context,
    /** Only music shows in [state]; video sessions are just passed to [onSnapshot]. */
    private val isMusic: (String) -> Boolean,
    private val onSnapshot: (SessionSnapshot) -> Unit = {},
) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val component = ComponentName(context, MediaListenerService::class.java)
    private val handler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow<NowPlaying?>(null)
    val state: StateFlow<NowPlaying?> = _state
    private var controllers: List<MediaController> = emptyList()
    private var current: MediaController? = null

    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = update()
        override fun onMetadataChanged(metadata: MediaMetadata?) = update()
        override fun onSessionDestroyed() = update()
    }

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { setControllers(it.orEmpty()) }
    private var started = false

    /** Starts listening if access has been granted; safe to call again (e.g. on every resume). */
    fun start() {
        if (started) return
        started = runCatching {
            manager.addOnActiveSessionsChangedListener(sessionsListener, component, handler)
            setControllers(manager.getActiveSessions(component))
        }.isSuccess
        if (started) { handler.removeCallbacks(tick); handler.postDelayed(tick, 60_000) }
    }

    fun stop() {
        if (!started) return
        runCatching { manager.removeOnActiveSessionsChangedListener(sessionsListener) }
        handler.removeCallbacks(tick)
        setControllers(emptyList())
        started = false
    }

    private fun setControllers(list: List<MediaController>) {
        controllers.forEach { it.unregisterCallback(callback) }
        controllers = list
        list.forEach { it.registerCallback(callback, handler) }
        update()
    }

    private val tick = object : Runnable {
        override fun run() {
            update() // also lets a long-paused session time out

            handler.postDelayed(this, 60_000)
        }
    }

    /** Positions aren't pushed while playing, so snapshot once a minute too. */
    private fun snapshotAll() {
        controllers.forEach { c ->
            logKeys(c)
            val st = c.playbackState ?: return@forEach
            if (st.state != PlaybackState.STATE_PLAYING && st.state != PlaybackState.STATE_PAUSED) return@forEach
            val md = c.metadata ?: return@forEach
            val title = md.getString(MediaMetadata.METADATA_KEY_TITLE)
                ?: md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) ?: return@forEach
            var pos = st.position
            if (st.state == PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0) {
                pos += ((android.os.SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
            }
            onSnapshot(
                SessionSnapshot(
                    packageName = c.packageName,
                    title = title,
                    subtitle = md.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                        ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM)
                        ?: md.getString(MediaMetadata.METADATA_KEY_ARTIST),
                    positionMs = pos.coerceAtLeast(0),
                    durationMs = md.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0),
                    art = md.getBitmap(MediaMetadata.METADATA_KEY_ART)
                        ?: md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
                        ?: md.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON),
                    sessionActivity = c.sessionActivity,
                ),
            )
        }
    }

    private fun update() {
        snapshotAll()
        // Playing, or between tracks: Spotify buffers/skips on "next" and mustn't blink out.
        val music = controllers.filter { isMusic(it.packageName) }
        val playing = music.firstOrNull { PlaybackStates.isActive(it.playbackState?.state) }
        // However long ago: home only offers paused music while its app is highlighted.
        val paused = music.filter { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            .maxByOrNull { it.playbackState?.lastPositionUpdateTime ?: 0 }
        val c = playing ?: paused
        current = c
        val md = c?.metadata
        val title = md?.getString(MediaMetadata.METADATA_KEY_TITLE)
        val next = if (c == null || title.isNullOrBlank()) null else NowPlaying(
            packageName = c.packageName,
            title = title,
            // Spotify sometimes sends the title again as the artist; better none than that.
            artist = listOf(MediaMetadata.METADATA_KEY_ARTIST, MediaMetadata.METADATA_KEY_ALBUM_ARTIST, MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
                .firstNotNullOfOrNull { k -> md.getString(k)?.takeIf { it.isNotBlank() && it != title } },
            art = md.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: md.getBitmap(MediaMetadata.METADATA_KEY_ART),
            isPlaying = c === playing,
        )
        publish(next)
    }

    /** Clears "now playing" only after a short grace, so a brief gap (a track change) doesn't hide it. */
    private val clear = Runnable { _state.value = null }

    private fun publish(next: NowPlaying?) {
        handler.removeCallbacks(clear)
        if (next != null || _state.value == null) _state.value = next
        else handler.postDelayed(clear, CLEAR_GRACE_MS)
    }

    companion object {
        const val CLEAR_GRACE_MS = 3_000L
    }

    private val loggedKeys = mutableSetOf<String>()

    /** Debug: which metadata keys each app reports (key names only, no values). */
    private fun logKeys(c: MediaController) {
        if (!dev.mat.shieldlauncher.BuildConfig.DEBUG || !loggedKeys.add(c.packageName)) return
        android.util.Log.i("ShieldMedia", "${c.packageName} keys=${c.metadata?.keySet()?.sorted()} activity=${c.sessionActivity != null}")
    }

    /**
     * Resumes [title] in [pkg] if the app still has it loaded: opens the app's player
     * (its own link, else the app) and presses play. Returns false if it isn't loaded.
     */
    fun resumeLive(pkg: String, title: String, open: (android.app.PendingIntent?) -> Unit): Boolean {
        val c = controllers.firstOrNull {
            it.packageName == pkg && it.metadata?.let { md ->
                md.getString(MediaMetadata.METADATA_KEY_TITLE) == title || md.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE) == title
            } == true
        } ?: return false
        open(c.sessionActivity)
        if (c.playbackState?.state != PlaybackState.STATE_PLAYING) c.transportControls.play()
        return true
    }

    fun togglePlayPause() {
        val c = current ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    /** Really playing, not just loading. */
    fun isSounding(pkg: String): Boolean =
        controllers.any { it.packageName == pkg && it.playbackState?.state == PlaybackState.STATE_PLAYING }

    fun skipNext() { current?.transportControls?.skipToNext() }

    /**
     * Asks [pkg] to carry on with its last song when it has none loaded: the same "play" button
     * press Android sends after a restart. The app may ignore it.
     */
    fun resumeClosed(pkg: String) {
        controllers.firstOrNull { it.packageName == pkg }?.let { it.transportControls.play(); return }
        val press = Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
        val receiver = context.packageManager.queryBroadcastReceivers(press, 0).firstOrNull()?.activityInfo ?: return
        press.component = ComponentName(receiver.packageName, receiver.name)
        press.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES or Intent.FLAG_RECEIVER_FOREGROUND)
        for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
            context.sendBroadcast(Intent(press).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(action, KeyEvent.KEYCODE_MEDIA_PLAY)))
        }
    }
}
