package dev.mat.shieldlauncher.plex

enum class Kind { EPISODE, MOVIE }

data class ContinueItem(
    val ratingKey: String,
    val type: Kind,
    /** Show name for an episode, movie name for a movie. */
    val title: String,
    /** "S2 E5 · 23 min left" or "2023 · 1 h 12 min left". */
    val subtitle: String,
    val progress: Float,
    val minutesLeft: Int,
    val artUrl: String?,
    val backdropUrl: String?,
)

sealed interface PlexState {
    data object SignedOut : PlexState
    data object Unavailable : PlexState
    data class Ready(val items: List<ContinueItem>) : PlexState
}

class PlexHttpException(val code: Int) : Exception("Plex HTTP $code")

/** Raw GET against the local Plex server; throws [PlexHttpException] or IOException. */
interface PlexApi {
    /** The server's base URL, used for artwork links too. */
    val base: String
    suspend fun get(path: String, token: String): String
}

interface TokenStore {
    suspend fun get(): String?
    suspend fun set(token: String?)
}
