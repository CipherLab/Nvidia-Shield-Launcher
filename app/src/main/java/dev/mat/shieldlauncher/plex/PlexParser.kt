package dev.mat.shieldlauncher.plex

import dev.mat.shieldlauncher.history.WatchNextEntry
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

object PlexParser {
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses `/hubs/continueWatching` (Hub[].Metadata[]) or `/library/onDeck` (Metadata[]). */
    fun parseHub(body: String, base: String, machineId: String, token: String): List<WatchNextEntry> {
        val container = json.parseToJsonElement(body).jsonObject["MediaContainer"]?.jsonObject ?: return emptyList()
        val metadata = (container["Hub"] as? JsonArray)
            ?.flatMap { (it.jsonObject["Metadata"] as? JsonArray).orEmpty() }
            ?: (container["Metadata"] as? JsonArray).orEmpty()
        return metadata.mapNotNull { toEntry(it.jsonObject, base, machineId, token) }
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.long(k: String) = this[k]?.jsonPrimitive?.longOrNull
    private fun JsonObject.int(k: String) = this[k]?.jsonPrimitive?.intOrNull

    /**
     * In the same shape as other apps' Watch next entries, so one card serves them all. An entry
     * the server has no last-viewed time for (a next episode) has `engagedAt` 0.
     */
    private fun toEntry(m: JsonObject, base: String, machineId: String, token: String): WatchNextEntry? {
        val episode = when (m.str("type")) { "episode" -> true; "movie" -> false; else -> return null }
        val key = m.str("ratingKey") ?: return null
        val title = (if (episode) m.str("grandparentTitle") else null) ?: m.str("title") ?: return null
        val offset = m.long("viewOffset") ?: 0L
        // An episode's thumb is a still from it; a film's is its poster, so use the wide art.
        val art = if (episode) m.str("thumb") ?: m.str("art") ?: m.str("grandparentArt") else m.str("art") ?: m.str("thumb")
        return WatchNextEntry(
            packageName = PLEX_APP,
            title = title,
            episodeTitle = if (episode) m.str("title") else m.int("year")?.toString(),
            season = if (episode) m.int("parentIndex") else null,
            episode = if (episode) m.int("index") else null,
            positionMs = offset,
            durationMs = m.long("duration") ?: 0L,
            engagedAt = (m.long("lastViewedAt") ?: 0L) * 1000,
            upNext = episode && offset == 0L,
            link = link(machineId, key, offset),
            artUrl = art?.let { photo(base, it, 1280, 720, token) },
        )
    }

    /** The link the Plex app itself builds to play something from where it was left. Its offset is in seconds. */
    fun link(machineId: String, ratingKey: String, offsetMs: Long): String {
        val item = "server://$machineId/com.plexapp.plugins.library/library/metadata/$ratingKey"
        return "plex://watch/video?uri=${URLEncoder.encode(item, "UTF-8")}&offset=${offsetMs / 1000}"
    }

    fun formatMinutes(min: Int): String =
        if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} h" else "${min / 60} h ${min % 60} min"

    private fun photo(base: String, path: String, w: Int, h: Int, token: String): String =
        "$base/photo/:/transcode?url=${URLEncoder.encode(path, "UTF-8")}&width=$w&height=$h&minSize=1&upscale=1" +
            "&X-Plex-Token=${URLEncoder.encode(token, "UTF-8")}"
}
