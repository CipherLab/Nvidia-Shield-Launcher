package dev.mat.shieldlauncher.plex

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.mat.shieldlauncher.data.launcherPrefs
import kotlinx.coroutines.flow.first
import java.util.UUID

class DataStoreTokenStore(private val context: Context) : TokenStore {
    private val key = stringPreferencesKey("plex_token")
    override suspend fun get(): String? = context.launcherPrefs.data.first()[key]
    override suspend fun set(token: String?) {
        context.launcherPrefs.edit { if (token == null) it.remove(key) else it[key] = token }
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
 * Stores a token that works against the local server: the user's own token if the
 * server accepts it, otherwise the server's access token from plex.tv.
 */
suspend fun completeSignIn(userToken: String, auth: PlexAuth, api: PlexApi, tokens: TokenStore): Boolean {
    val works: suspend (String) -> Boolean = { t ->
        try { api.get("/hubs/continueWatching", t); true } catch (e: PlexHttpException) { e.code == 404 }
    }
    val token = when {
        works(userToken) -> userToken
        else -> auth.serverToken(userToken)?.takeIf { works(it) }
    } ?: return false
    tokens.set(token)
    return true
}
