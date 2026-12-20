package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.IOException

class ContinueWatchingRepository(
    private val api: PlexApi,
    private val tokens: TokenStore,
    private val scope: CoroutineScope,
    private val base: String,
    initial: PlexState = PlexState.Ready(emptyList()),
) {
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<PlexState> = _state
    private var job: Job? = null

    /** Loads now, then again every 5 min (30 s while Plex is unreachable). */
    fun refresh() {
        job?.cancel()
        job = scope.launch {
            while (true) {
                val wait = loadOnce() ?: return@launch
                delay(wait)
            }
        }
    }

    /** Returns the delay before the next load, or null to stop (signed out). */
    private suspend fun loadOnce(): Long? {
        val token = tokens.get() ?: run { _state.value = PlexState.SignedOut; return null }
        return try {
            val body = try {
                api.get("/hubs/continueWatching", token)
            } catch (e: PlexHttpException) {
                if (e.code != 404) throw e
                api.get("/library/onDeck", token)
            }
            _state.value = PlexState.Ready(PlexParser.parseHub(body, base, token))
            REFRESH_MS
        } catch (e: PlexHttpException) {
            if (e.code == 401) {
                tokens.set(null)
                _state.value = PlexState.SignedOut
                null
            } else {
                _state.value = PlexState.Unavailable
                RETRY_MS
            }
        } catch (e: IOException) {
            _state.value = PlexState.Unavailable
            RETRY_MS
        } catch (e: kotlinx.serialization.SerializationException) {
            _state.value = PlexState.Unavailable
            RETRY_MS
        }
    }

    companion object {
        const val REFRESH_MS = 5 * 60_000L
        const val RETRY_MS = 30_000L
    }
}
