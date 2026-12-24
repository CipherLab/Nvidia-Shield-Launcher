package dev.mat.shieldlauncher.history

import android.content.Context
import android.database.ContentObserver
import android.database.Cursor
import android.media.tv.TvContract.WatchNextPrograms
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/**
 * Android TV's shared "Watch next" list, where streaming apps post what's part-way through.
 * Needs READ_TV_LISTINGS, granted once over adb; without it this is always empty.
 */
class WatchNextRepository(private val context: Context) {
    /** The list now, and again each time an app changes it. */
    val entries: Flow<List<WatchNextEntry>> = callbackFlow {
        val observer = object : ContentObserver(null) {
            override fun onChange(selfChange: Boolean, uri: Uri?) { trySend(Unit) }
        }
        runCatching { context.contentResolver.registerContentObserver(WatchNextPrograms.CONTENT_URI, true, observer) }
        trySend(Unit)
        awaitClose { context.contentResolver.unregisterContentObserver(observer) }
    }.conflate().map { read() }.flowOn(Dispatchers.IO)

    private fun read(): List<WatchNextEntry> = runCatching {
        context.contentResolver.query(WatchNextPrograms.CONTENT_URI, null, null, null, null)?.use { c ->
            buildList { while (c.moveToNext()) entry(c)?.let(::add) }
        }
    }.getOrNull().orEmpty()

    private fun entry(c: Cursor): WatchNextEntry? {
        fun text(col: String) = c.getColumnIndex(col).takeIf { it >= 0 }?.let(c::getString)?.takeIf { it.isNotBlank() }
        fun num(col: String) = text(col)?.toLongOrNull()
        val type = num(WatchNextPrograms.COLUMN_WATCH_NEXT_TYPE)?.toInt()
        // Not "new for you" or the app's own watchlist.
        if (type != WatchNextPrograms.WATCH_NEXT_TYPE_CONTINUE && type != WatchNextPrograms.WATCH_NEXT_TYPE_NEXT) return null
        if (num(WatchNextPrograms.COLUMN_BROWSABLE) == 0L) return null
        return WatchNextEntry(
            packageName = text(WatchNextPrograms.COLUMN_PACKAGE_NAME) ?: return null,
            title = text(WatchNextPrograms.COLUMN_TITLE) ?: return null,
            episodeTitle = text(WatchNextPrograms.COLUMN_EPISODE_TITLE),
            season = num(WatchNextPrograms.COLUMN_SEASON_DISPLAY_NUMBER)?.toInt(),
            episode = num(WatchNextPrograms.COLUMN_EPISODE_DISPLAY_NUMBER)?.toInt(),
            positionMs = num(WatchNextPrograms.COLUMN_LAST_PLAYBACK_POSITION_MILLIS) ?: 0,
            durationMs = num(WatchNextPrograms.COLUMN_DURATION_MILLIS) ?: 0,
            engagedAt = num(WatchNextPrograms.COLUMN_LAST_ENGAGEMENT_TIME_UTC_MILLIS) ?: return null,
            upNext = type == WatchNextPrograms.WATCH_NEXT_TYPE_NEXT,
            link = text(WatchNextPrograms.COLUMN_INTENT_URI) ?: return null,
            artUrl = text(WatchNextPrograms.COLUMN_POSTER_ART_URI)?.takeIf { it.startsWith("https://") },
        )
    }
}
