package dev.mat.shieldlauncher.history

import dev.mat.shieldlauncher.plex.PlexParser
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt

/** One thing the owner watched, as the app reported it through its media session. */
@Serializable
data class WatchEntry(
    val packageName: String,
    val title: String,
    val subtitle: String?,
    val positionMs: Long,
    val durationMs: Long,
    val lastWatched: Long,
    /** Artwork saved on the device (file name in the art folder), if the app sent any. */
    val artFile: String?,
) {
    val progress: Float get() = if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f

    fun timeLeft(): String? =
        if (durationMs <= 0) null
        else "${PlexParser.formatMinutes(((durationMs - positionMs).coerceAtLeast(0) / 60_000.0).roundToInt())} left"
}

object WatchHistory {
    const val KEEP = 20
    const val SHOW = 10
    const val MAX_AGE_MS = 30L * 86_400_000
    /** Treated as finished: credits often start before 95%, so 90% (ruling, 2026-12-20). */
    const val FINISHED = 0.9f

    private val json = Json { ignoreUnknownKeys = true }

    fun record(history: List<WatchEntry>, entry: WatchEntry): List<WatchEntry> {
        val rest = history.filterNot { it.packageName == entry.packageName && it.title == entry.title }
        val clean = entry.copy(subtitle = entry.subtitle?.takeIf { it.isNotBlank() })
        val kept = if (clean.progress >= FINISHED) rest else listOf(clean) + rest
        return kept.sortedByDescending { it.lastWatched }.take(KEEP)
    }

    fun visible(history: List<WatchEntry>, now: Long): List<WatchEntry> =
        history.filter { now - it.lastWatched <= MAX_AGE_MS }.sortedByDescending { it.lastWatched }.take(SHOW)

    /** How long the top-right "Continue" card offers the last show. */
    const val CARD_MAX_AGE_MS = 86_400_000L

    /**
     * The show for the top-right "Continue" card: the newest unfinished one from the last day,
     * unless it's the one [playing] right now (app to title), which already shows live.
     */
    fun continueCard(history: List<WatchEntry>, now: Long, playing: Pair<String, String>?): WatchEntry? {
        val top = history.maxByOrNull { it.lastWatched } ?: return null
        if (now - top.lastWatched > CARD_MAX_AGE_MS) return null
        if (playing != null && playing.first == top.packageName && playing.second == top.title) return null
        return top
    }

    fun remove(history: List<WatchEntry>, packageName: String, title: String): List<WatchEntry> =
        history.filterNot { it.packageName == packageName && it.title == title }

    fun toJson(history: List<WatchEntry>): String = json.encodeToString(kotlinx.serialization.builtins.ListSerializer(WatchEntry.serializer()), history)

    fun fromJson(text: String): List<WatchEntry> = runCatching { json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(WatchEntry.serializer()), text) }.getOrDefault(emptyList())
}
