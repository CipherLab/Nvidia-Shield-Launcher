package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

const val LOCAL_PLEX = "http://127.0.0.1:32400"

fun plexHeaders(clientId: String): Map<String, String> = mapOf(
    "Accept" to "application/json",
    "X-Plex-Client-Identifier" to clientId,
    "X-Plex-Product" to "Shield Launcher",
    "X-Plex-Version" to "0.1",
    "X-Plex-Device-Name" to "SHIELD Home",
    "X-Plex-Platform" to "Android",
)

fun defaultHttp(): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS)
    .readTimeout(5, TimeUnit.SECONDS)
    .build()

/** The local Plex Media Server. Never logs the token or response bodies. */
class PlexClient(
    private val http: OkHttpClient,
    private val clientId: String,
    @Volatile override var base: String = LOCAL_PLEX,
    @Volatile override var machineId: String = "",
) : PlexApi {
    override suspend fun get(path: String, token: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(base + path).apply {
            plexHeaders(clientId).forEach { (k, v) -> header(k, v) }
            header("X-Plex-Token", token)
        }.build()
        http.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw PlexHttpException(res.code)
            res.body?.string().orEmpty()
        }
    }
}
