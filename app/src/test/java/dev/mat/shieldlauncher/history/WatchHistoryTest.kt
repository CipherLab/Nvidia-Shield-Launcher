package dev.mat.shieldlauncher.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchHistoryTest {
    private val day = 86_400_000L
    private fun e(title: String, at: Long, pos: Long = 60_000, dur: Long = 1_440_000, pkg: String = "cr") =
        WatchEntry(pkg, title, subtitle = null, positionMs = pos, durationMs = dur, lastWatched = at, artFile = null)

    @Test
    fun `record adds newest first`() {
        val h = WatchHistory.record(WatchHistory.record(emptyList(), e("A", 1)), e("B", 2))
        assertEquals(listOf("B", "A"), h.map { it.title })
    }

    @Test
    fun `same app and title updates in place and moves to front`() {
        var h = listOf(e("B", 2), e("A", 1))
        h = WatchHistory.record(h, e("A", 3, pos = 600_000))
        assertEquals(listOf("A", "B"), h.map { it.title })
        assertEquals(600_000L, h.first().positionMs)
    }

    @Test
    fun `finished items are dropped`() {
        val h = WatchHistory.record(listOf(e("A", 1)), e("A", 2, pos = 1_300_000, dur = 1_440_000))
        assertTrue(h.isEmpty())
    }

    @Test
    fun `history keeps at most 20`() {
        var h = emptyList<WatchEntry>()
        repeat(25) { h = WatchHistory.record(h, e("T$it", it.toLong())) }
        assertEquals(20, h.size)
        assertEquals("T24", h.first().title)
    }

    @Test
    fun `visible shows 10 most recent within 30 days`() {
        val now = 40 * day
        val h = (0 until 15).map { e("T$it", now - it * 60_000L) } + e("old", now - 31 * day)
        val v = WatchHistory.visible(h, now)
        assertEquals(10, v.size)
        assertTrue(v.none { it.title == "old" })
    }

    @Test
    fun `remove drops one entry`() {
        val h = WatchHistory.remove(listOf(e("A", 2), e("B", 1)), "cr", "A")
        assertEquals(listOf("B"), h.map { it.title })
    }

    @Test
    fun `progress and subtitle text`() {
        val x = e("A", 1, pos = 720_000, dur = 1_440_000)
        assertEquals(0.5f, x.progress)
        assertEquals("12 min left", x.timeLeft())
        assertEquals(0f, e("A", 1, pos = 5, dur = 0).progress)
        assertEquals(null, e("A", 1, pos = 5, dur = 0).timeLeft())
    }

    @Test
    fun `json round trip`() {
        val h = listOf(e("A", 2).copy(subtitle = "Mashle", artFile = "a.png"), e("B", 1))
        assertEquals(h, WatchHistory.fromJson(WatchHistory.toJson(h)))
        assertEquals(emptyList<WatchEntry>(), WatchHistory.fromJson("not json"))
    }

    @Test
    fun `blank subtitle is stored as null`() {
        val h = WatchHistory.record(emptyList(), e("A", 1).copy(subtitle = " "))
        assertEquals(null, h.first().subtitle)
    }

    @Test
    fun `continue card is the newest show from the last day`() {
        val now = 10 * day
        val h = listOf(e("Spy", now - 3_600_000), e("Older", now - 2 * 3_600_000))
        assertEquals("Spy", WatchHistory.continueCard(h, now, playing = null)?.title)
    }

    @Test
    fun `no continue card after a day`() {
        val now = 10 * day
        assertEquals(null, WatchHistory.continueCard(listOf(e("Spy", now - day - 1)), now, playing = null))
    }

    @Test
    fun `no continue card for what is playing right now`() {
        val now = 10 * day
        val h = listOf(e("Spy", now - 60_000), e("Older", now - 3_600_000))
        // The live session already shows; the card would repeat it, so it steps aside entirely.
        assertEquals(null, WatchHistory.continueCard(h, now, playing = "cr" to "Spy"))
    }
}
