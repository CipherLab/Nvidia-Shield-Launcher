package dev.mat.shieldlauncher.plex

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.mat.shieldlauncher.data.launcherPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit

private val serverTokenKey = stringPreferencesKey("plex_token")
private val userTokenKey = stringPreferencesKey("plex_user_token")
private val baseKey = stringPreferencesKey("plex_base")
private val machineKey = stringPreferencesKey("plex_machine")

/** The server access token used for every request to the server. */
class DataStoreTokenStore(private val context: Context) : TokenStore {
    override suspend fun get(): String? = context.launcherPrefs.data.first()[serverTokenKey]
    override suspend fun set(token: String?) {
        context.launcherPrefs.edit {
            if (token == null) { it.remove(serverTokenKey); it.remove(userTokenKey) } else it[serverTokenKey] = token
        }
    }
}

data class PlexSession(val userToken: String, val base: String, val machineId: String)

class PlexSessionStore(private val context: Context) {
    suspend fun get(): PlexSession? {
        val p = context.launcherPrefs.data.first()
        val user = p[userTokenKey] ?: return null
        val base = p[baseKey] ?: return null
        val machine = p[machineKey] ?: return null
        return PlexSession(user, base, machine)
    }
    suspend fun set(s: PlexSession, serverToken: String) {
        context.launcherPrefs.edit {
            it[userTokenKey] = s.userToken
            it[baseKey] = s.base
            it[machineKey] = s.machineId
            it[serverTokenKey] = serverToken
        }
    }
}

/** A stable random ID this launcher uses as its Plex client identifier. */
suspend fun plexClientId(context: Context): String {
    val key = stringPreferencesKey("plex_client_id")
    context.launcherPrefs.data.first()[key]?.let { return it }
    val id = UUID.randomUUID().toString()
    context.launcherPrefs.edit { it[key] = id }
    return id
}

/**
 * Finds the owner's server through plex.tv and the first of its addresses that answers.
 * Returns the session and the server's access token, or null when none answers.
 */
suspend fun discoverServer(userToken: String, auth: PlexAuth, http: OkHttpClient, clientId: String): Pair<PlexSession, String>? {
    val servers = try { auth.servers(userToken) } catch (e: Exception) {
        android.util.Log.w("ShieldPlex", "resources lookup failed: ${e.javaClass.simpleName} ${e.message}"); throw e
    }
    android.util.Log.i("ShieldPlex", "servers: ${servers.map { "${it.name} owned=${it.owned} conns=${it.connections.size}" }}")
    val lan = Gdm.discover()
    android.util.Log.i("ShieldPlex", "local discovery found ${lan.size} server(s)")
    return withContext(Dispatchers.IO) {
        val quick = http.newBuilder().connectTimeout(3, TimeUnit.SECONDS).readTimeout(4, TimeUnit.SECONDS).build()
        for (server in servers) {
            for (uri in server.candidateUris(lan)) {
                val ok = runCatching {
                    val req = Request.Builder().url("$uri/identity").apply {
                        plexHeaders(clientId).forEach { (k, v) -> header(k, v) }
                        header("X-Plex-Token", server.accessToken)
                    }.build()
                    quick.newCall(req).execute().use {
                        android.util.Log.i("ShieldPlex", "try $uri -> HTTP ${it.code}"); it.isSuccessful
                    }
                }.onFailure { android.util.Log.i("ShieldPlex", "try $uri -> ${it.javaClass.simpleName} ${it.message}") }
                    .getOrDefault(false)
                if (ok) return@withContext PlexSession(userToken, uri, server.machineId) to server.accessToken
            }
        }
        null
    }
}
