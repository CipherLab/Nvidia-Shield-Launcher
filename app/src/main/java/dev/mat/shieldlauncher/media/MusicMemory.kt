package dev.mat.shieldlauncher.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File

/** The last song heard, kept on the Shield so it's still offered after a restart or once the app is closed. */
class MusicMemory(context: Context, private val scope: CoroutineScope) {
    @Serializable
    private data class Song(val packageName: String, val title: String, val artist: String?)

    private val dir = File(context.filesDir, "last_music").apply { mkdirs() }
    private val song = File(dir, "song.json")
    private val cover = File(dir, "cover.jpg")
    private val _last = MutableStateFlow<NowPlaying?>(null)

    /** Paused and not [NowPlaying.live]: nothing is loaded in the app. */
    val last: StateFlow<NowPlaying?> = _last

    fun follow(live: Flow<NowPlaying?>) = scope.launch(Dispatchers.IO) {
        _last.value = runCatching {
            val s = Json.decodeFromString(Song.serializer(), song.readText())
            NowPlaying(s.packageName, s.title, s.artist, BitmapFactory.decodeFile(cover.path), isPlaying = false, live = false)
        }.getOrNull()
        live.filterNotNull().collect { np ->
            val old = _last.value
            val sameSong = old != null && old.packageName == np.packageName && old.title == np.title && old.artist == np.artist
            // The cover often arrives a moment after the title.
            if (sameSong && (old?.art != null || np.art == null)) return@collect
            _last.value = np.copy(isPlaying = false, live = false)
            runCatching {
                song.writeText(Json.encodeToString(Song.serializer(), Song(np.packageName, np.title, np.artist)))
                val art = np.art
                if (art == null) cover.delete()
                else cover.outputStream().use { art.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            }
        }
    }
}
