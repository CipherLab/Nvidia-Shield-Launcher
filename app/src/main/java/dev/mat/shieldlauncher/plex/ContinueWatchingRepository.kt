package dev.mat.shieldlauncher.plex

import dev.mat.shieldlauncher.history.WatchNextEntry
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
    initial: PlexState = PlexState.Ready(emptyList()),
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<PlexState> = _state
    private var job: Job? = null

    /** When each entry without a last-viewed time first turned up. */
    private val firstSeen = mutableMapOf<String, Long>()

    /**
     * Loads now, again shortly after (the server hears about a stop a moment late), then every
     * 5 min; every 30 s while Plex is unreachable. Runs until [stop].
     */
    fun refresh() {
        job?.cancel()
        job = scope.launch {
            var wait = loadOnce() ?: return@launch
            if (wait == REFRESH_MS) wait = SOON_MS
            while (true) {
                delay(wait)
                wait = loadOnce() ?: return@launch
            }
        }
    }

    fun stop() { job?.cancel() }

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
            _state.value = PlexState.Ready(dated(PlexParser.parseHub(body, api.base, api.machineId, token)))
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

    /**
     * The server lists the latest first but gives a next episode no time of its own. It gets the
     * time it first showed up, kept in step with its place in the list.
     */
    private fun dated(items: List<WatchNextEntry>): List<WatchNextEntry> {
        var before = Long.MAX_VALUE
        return items.map { e ->
            val at = if (e.engagedAt > 0) e.engagedAt else minOf(firstSeen.getOrPut(e.link) { now() }, before - 1)
            before = at
            e.copy(engagedAt = at)
        }
    }

    companion object {
        const val SOON_MS = 8_000L
        const val REFRESH_MS = 5 * 60_000L
        const val RETRY_MS = 30_000L
    }
}
