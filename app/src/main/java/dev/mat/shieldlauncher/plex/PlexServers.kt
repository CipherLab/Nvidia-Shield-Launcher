package dev.mat.shieldlauncher.plex

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class PlexConnection(val uri: String, val local: Boolean, val relay: Boolean)

data class PlexServer(
    val name: String,
    val machineId: String,
    val accessToken: String,
    val owned: Boolean,
    val connections: List<PlexConnection>,
) {
    /** Home network first, then direct remote, then Plex's relay. */
    fun candidateUris(lanFound: Map<String, String> = emptyMap()): List<String> =
        listOfNotNull(lanFound[machineId]) +
            connections.sortedBy { if (it.relay) 2 else if (it.local) 0 else 1 }.map { it.uri }
}

object PlexServers {
    private val json = Json { ignoreUnknownKeys = true }
    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull
    private fun JsonObject.bool(k: String) = this[k]?.jsonPrimitive?.booleanOrNull == true

    /** The server's ID from its `/identity` answer. */
    fun identity(body: String): String? = runCatching {
        json.parseToJsonElement(body).jsonObject["MediaContainer"]?.jsonObject?.str("machineIdentifier")
    }.getOrNull()

    /** Servers from plex.tv `/api/v2/resources`, the owner's own first. */
    fun parse(body: String): List<PlexServer> =
        json.parseToJsonElement(body).jsonArray.map { it.jsonObject }
            .filter { it.str("provides")?.split(',')?.contains("server") == true }
            .mapNotNull { r ->
                PlexServer(
                    name = r.str("name").orEmpty(),
                    machineId = r.str("clientIdentifier") ?: return@mapNotNull null,
                    accessToken = r.str("accessToken") ?: return@mapNotNull null,
                    owned = r.bool("owned"),
                    connections = (r["connections"] as? JsonArray).orEmpty().mapNotNull { c ->
                        val o = c.jsonObject
                        PlexConnection(o.str("uri") ?: return@mapNotNull null, o.bool("local"), o.bool("relay"))
                    },
                )
            }
            .sortedByDescending { it.owned }
}
