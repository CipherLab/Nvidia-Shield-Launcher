package dev.mat.shieldlauncher.plex

import dev.mat.shieldlauncher.history.WatchNextEntry

const val PLEX_APP = "com.plexapp.android"

sealed interface PlexState {
    data object SignedOut : PlexState
    data object Unavailable : PlexState
    data class Ready(val items: List<WatchNextEntry>) : PlexState
}

class PlexHttpException(val code: Int) : Exception("Plex HTTP $code")

/** Raw GET against the local Plex server; throws [PlexHttpException] or IOException. */
interface PlexApi {
    /** The server's base URL, used for artwork links too. */
    val base: String
    /** The server's own ID, part of every link into it. */
    val machineId: String
    suspend fun get(path: String, token: String): String
}

interface TokenStore {
    suspend fun get(): String?
    suspend fun set(token: String?)
}
