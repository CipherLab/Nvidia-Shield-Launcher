package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class Pin(val id: Long, val code: String, val expiresAtMillis: Long)

/** Plex's link-code sign-in (plex.tv/link). Tokens are returned, never logged. */
class PlexAuth(
    private val http: OkHttpClient,
    private val clientId: String,
    private val base: String = "https://plex.tv",
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val json = Json { ignoreUnknownKeys = true }

    private suspend fun call(path: String, method: String = "GET", token: String? = null): String =
        withContext(Dispatchers.IO) {
            val req = Request.Builder().url(base + path).apply {
                plexHeaders(clientId).forEach { (k, v) -> header(k, v) }
                token?.let { header("X-Plex-Token", it) }
                if (method == "POST") post(ByteArray(0).toRequestBody())
            }.build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) throw PlexHttpException(res.code)
                res.body?.string().orEmpty()
            }
        }

    private fun JsonObject.str(k: String) = this[k]?.jsonPrimitive?.contentOrNull

    suspend fun createPin(): Pin {
        val o = json.parseToJsonElement(call("/api/v2/pins", "POST")).jsonObject
        val expiresIn = o["expiresIn"]?.jsonPrimitive?.longOrNull ?: 900
        return Pin(o["id"]!!.jsonPrimitive.longOrNull!!, o.str("code")!!, now() + expiresIn * 1000)
    }

    /** The user's token once they've entered the code, else null. */
    suspend fun poll(pin: Pin): String? =
        json.parseToJsonElement(call("/api/v2/pins/${pin.id}")).jsonObject.str("authToken")?.takeIf { it.isNotBlank() }

    /** Access token for the owner's server that has a local connection (for non-admin accounts). */
    suspend fun serverToken(userToken: String): String? {
        val list = json.parseToJsonElement(call("/api/v2/resources?includeHttps=1", token = userToken)).jsonArray
        return list.map { it.jsonObject }.firstOrNull { r ->
            r.str("provides")?.split(',')?.contains("server") == true &&
                (r["connections"] as? JsonArray).orEmpty().any { it.jsonObject["local"]?.jsonPrimitive?.booleanOrNull == true }
        }?.str("accessToken")
    }
}
