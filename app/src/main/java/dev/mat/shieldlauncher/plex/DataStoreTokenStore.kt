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
 * Finds the owner's server: which it is from plex.tv, where it is from the addresses plex.tv
 * knows, local discovery, and finally by looking for it on the home network. An address only
 * counts when the server there has the right ID, checked before any token is sent to it.
 */
suspend fun discoverServer(userToken: String, auth: PlexAuth, http: OkHttpClient, clientId: String): Pair<PlexSession, String>? {
    val servers = auth.servers(userToken)
    val quick = http.newBuilder().connectTimeout(3, TimeUnit.SECONDS).readTimeout(4, TimeUnit.SECONDS).build()

    fun idAt(uri: String): String? = runCatching {
        val req = Request.Builder().url("$uri/identity").apply { plexHeaders(clientId).forEach { (k, v) -> header(k, v) } }.build()
        quick.newCall(req).execute().use { if (it.isSuccessful) PlexServers.identity(it.body?.string().orEmpty()) else null }
    }.getOrNull()

    fun session(server: PlexServer, uri: String) = PlexSession(userToken, uri, server.machineId) to server.accessToken

    val lan = Gdm.discover()
    return withContext(Dispatchers.IO) {
        for (server in servers) for (uri in server.candidateUris(lan)) {
            if (idAt(uri) == server.machineId) return@withContext session(server, uri)
        }
        for (uri in LanScan.find()) {
            val id = idAt(uri) ?: continue
            servers.firstOrNull { it.machineId == id }?.let { return@withContext session(it, uri) }
        }
        null
    }
}
