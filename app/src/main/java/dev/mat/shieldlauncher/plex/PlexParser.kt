package dev.mat.shieldlauncher.plex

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
import kotlin.math.roundToInt

object PlexParser {
    private val json = Json { ignoreUnknownKeys = true }

    /** Parses `/hubs/continueWatching` (Hub[].Metadata[]) or `/library/onDeck` (Metadata[]). */
    fun parseHub(body: String, base: String, token: String): List<ContinueItem> {
        val container = json.parseToJsonElement(body).jsonObject["MediaContainer"]?.jsonObject ?: return emptyList()
        val metadata = (container["Hub"] as? JsonArray)
            ?.flatMap { (it.jsonObject["Metadata"] as? JsonArray).orEmpty() }
            ?: (container["Metadata"] as? JsonArray).orEmpty()
        return metadata.mapNotNull { toItem(it.jsonObject, base, token) }
    }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.long(k: String) = this[k]?.jsonPrimitive?.longOrNull
    private fun JsonObject.int(k: String) = this[k]?.jsonPrimitive?.intOrNull

    private fun toItem(m: JsonObject, base: String, token: String): ContinueItem? {
        val kind = when (m.str("type")) { "episode" -> Kind.EPISODE; "movie" -> Kind.MOVIE; else -> return null }
        val key = m.str("ratingKey") ?: return null
        val duration = m.long("duration") ?: 0L
        val offset = m.long("viewOffset") ?: 0L
        val progress = if (duration > 0) (offset.toFloat() / duration).coerceIn(0f, 1f) else 0f
        val minutesLeft = ((duration - offset).coerceAtLeast(0) / 60_000.0).roundToInt()
        val time = if (offset > 0) "${formatMinutes(minutesLeft)} left" else formatMinutes(minutesLeft)
        return when (kind) {
            Kind.EPISODE -> ContinueItem(
                key, kind,
                title = m.str("grandparentTitle") ?: m.str("title").orEmpty(),
                subtitle = "S${m.int("parentIndex") ?: 0} E${m.int("index") ?: 0} · $time",
                progress = progress, minutesLeft = minutesLeft,
                artUrl = m.str("grandparentThumb")?.let { photo(base, it, 480, 270, token) },
                backdropUrl = (m.str("art") ?: m.str("grandparentArt"))?.let { photo(base, it, 1280, 720, token) },
            )
            Kind.MOVIE -> ContinueItem(
                key, kind,
                title = m.str("title").orEmpty(),
                subtitle = listOfNotNull(m.int("year")?.toString(), time).joinToString(" · "),
                progress = progress, minutesLeft = minutesLeft,
                artUrl = m.str("thumb")?.let { photo(base, it, 480, 270, token) },
                backdropUrl = m.str("art")?.let { photo(base, it, 1280, 720, token) },
            )
        }
    }

    fun formatMinutes(min: Int): String =
        if (min < 60) "$min min" else if (min % 60 == 0) "${min / 60} h" else "${min / 60} h ${min % 60} min"

    private fun photo(base: String, path: String, w: Int, h: Int, token: String): String =
        "$base/photo/:/transcode?url=${URLEncoder.encode(path, "UTF-8")}&width=$w&height=$h&minSize=1&upscale=1" +
            "&X-Plex-Token=${URLEncoder.encode(token, "UTF-8")}"
}
