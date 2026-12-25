package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

private class MemTokens(var token: String?) : TokenStore {
    override suspend fun get() = token
    override suspend fun set(token: String?) { this.token = token }
}

private class FakeApi(vararg responses: () -> String) : PlexApi {
    override val base = BASE
    override val machineId = "srv"
    val queue = ArrayDeque(responses.toList())
    val paths = mutableListOf<String>()
    override suspend fun get(path: String, token: String): String {
        paths += path
        return queue.removeFirst()()
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ContinueWatchingRepositoryTest {
    private fun TestScope.repo(api: PlexApi, tokens: TokenStore) =
        ContinueWatchingRepository(api, tokens, backgroundScope)

    @Test
    fun `no token reports SignedOut`() = runTest {
        val r = repo(FakeApi(), MemTokens(null))
        r.refresh(); runCurrent()
        assertEquals(PlexState.SignedOut, r.state.value)
    }

    @Test
    fun `401 clears token and reports SignedOut`() = runTest {
        val tokens = MemTokens(TOKEN)
        val r = repo(FakeApi({ throw PlexHttpException(401) }), tokens)
        r.refresh(); runCurrent()
        assertEquals(PlexState.SignedOut, r.state.value)
        assertNull(tokens.token)
    }

    @Test
    fun `refresh retries after connection refused`() = runTest {
        val r = repo(FakeApi({ throw IOException("refused") }, { fixture("continue_watching.json") }), MemTokens(TOKEN))
        r.refresh(); runCurrent()
        assertEquals(PlexState.Unavailable, r.state.value)
        advanceTimeBy(30_001); runCurrent()
        val s = r.state.value
        assertTrue(s.toString(), s is PlexState.Ready && s.items.size == 3)
    }

    @Test
    fun `404 falls back to onDeck`() = runTest {
        val api = FakeApi({ throw PlexHttpException(404) }, { fixture("on_deck.json") })
        val r = repo(api, MemTokens(TOKEN))
        r.refresh(); runCurrent()
        assertEquals(listOf("/hubs/continueWatching", "/library/onDeck"), api.paths)
        assertEquals(listOf("Paper Moons"), (r.state.value as PlexState.Ready).items.map { it.title })
    }

    @Test
    fun `next episode without a time keeps its place and its first-seen time`() = runTest {
        fun body(second: Long) =
            """{"MediaContainer":{"Metadata":[{"ratingKey":"1","type":"episode","title":"Next"},{"ratingKey":"2","type":"movie","title":"Old","lastViewedAt":$second}]}}"""
        var clock = 9_000_000L
        val api = FakeApi({ body(100) }, { body(100) })
        val r = ContinueWatchingRepository(api, MemTokens(TOKEN), backgroundScope, now = { clock })
        r.refresh(); runCurrent()
        clock += 60_000
        advanceTimeBy(ContinueWatchingRepository.SOON_MS + 1); runCurrent()
        assertEquals(listOf(9_000_000L, 100_000L), (r.state.value as PlexState.Ready).items.map { it.engagedAt })
    }
}
