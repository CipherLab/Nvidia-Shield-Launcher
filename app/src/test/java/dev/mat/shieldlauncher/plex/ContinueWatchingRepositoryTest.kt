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
        assertEquals(listOf("202"), (r.state.value as PlexState.Ready).items.map { it.ratingKey })
    }
}
