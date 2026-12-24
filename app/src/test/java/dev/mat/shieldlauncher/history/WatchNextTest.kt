package dev.mat.shieldlauncher.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WatchNextTest {
    private val hour = 3_600_000L
    private val now = 1000 * hour

    private fun posted(title: String, at: Long, pkg: String = "cr", pos: Long = 10, upNext: Boolean = false) =
        WatchNextEntry(pkg, title, "Ep", 3, 46, pos, 100, at, upNext, "link:$title", null)

    private fun seen(title: String, at: Long, pkg: String = "cr") = WatchEntry(pkg, title, null, 1, 100, at, null)

    private fun card(p: List<WatchNextEntry>, s: List<WatchEntry> = emptyList(), r: Map<String, Long> = emptyMap()) = WatchNext.card(p, s, r, now)

    @Test fun picksTheNewestPostedEntryWithItsLink() {
        val c = card(listOf(posted("Old", now - 5 * hour), posted("Spy", now - hour)))!!
        assertEquals("link:Spy", c.link)
        assertEquals("S3 E46  ·  Ep", c.detail)
        assertEquals(90L, c.msLeft)
    }

    @Test fun skipsFinishedFutureAndOldEntries() {
        assertNull(card(listOf(posted("Done", now - hour, pos = 99), posted("Game", now + hour), posted("Old", now - 25 * hour))))
    }

    @Test fun offersTheNextEpisode() {
        val c = card(listOf(posted("Next", now - hour, pos = 0, upNext = true)))!!
        assertEquals(ContinueCard.Kind.UpNext, c.kind)
        assertNull(c.msLeft)
    }

    @Test fun ownRecordUsesTheAppsLinkForTheSameShow() {
        val c = card(listOf(posted("SPY x FAMILY", now - 2 * hour)), listOf(seen("Spy x Family", now - hour)))!!
        assertEquals("link:SPY x FAMILY", c.link)
    }

    @Test fun ownRecordUsesTheAppsLinkWhenPostedAroundTheSameTime() {
        val c = card(listOf(posted("Series", now - hour)), listOf(seen("Episode name", now - hour + 60_000)))!!
        assertEquals("link:Series", c.link)
    }

    @Test fun appThatPostsNothingOnlyOffersToOpenIt() {
        val c = card(listOf(posted("Spy", now - 5 * hour)), listOf(seen("Film", now - hour, pkg = "other")))!!
        assertEquals("Film", c.title)
        assertEquals(ContinueCard.Kind.OpenApp, c.kind)
        assertNull(c.link)
    }

    @Test fun removedShowStaysAwayUntilWatchedAgain() {
        val key = ContinueCard.key("cr", "Spy")
        assertNull(card(listOf(posted("Spy", now - hour)), r = mapOf(key to now - hour)))
        assertEquals("Spy", card(listOf(posted("Spy", now - 10)), r = mapOf(key to now - hour))!!.title)
    }

    @Test fun detailCopesWithMissingNumbers() {
        assertEquals("Special", WatchNext.detail(0, null, "Special"))
        assertEquals("S3 E4", WatchNext.detail(3, 4, null))
        assertNull(WatchNext.detail(null, null, null))
    }

    @Test fun previousEpisodesLinkIsNotUsedForTheNextOne() {
        val entry = posted("Murders", now - hour) // S3 E46
        val same = seen("Murders", now - 10).copy(subtitle = "S3:E46 Hankies")
        val next = seen("Murders", now - 10).copy(subtitle = "S3:E47 White Room")
        assertEquals("link:Murders", card(listOf(entry), listOf(same))!!.link)
        val c = card(listOf(entry), listOf(next))!!
        assertNull(c.link)
        assertEquals("S3:E47 White Room", c.detail)
    }

    @Test fun highlightedAppGetsItsOwnShowEvenIfOlder() {
        val p = listOf(posted("Spy", now - hour, pkg = "cr"), posted("Murders", now - 72 * hour, pkg = "dis"), posted("Ancient", now - 31 * 24 * hour, pkg = "old"))
        assertEquals("Murders", WatchNext.cardFor("dis", p, emptyList(), emptyMap(), now)!!.title)
        assertNull(WatchNext.cardFor("old", p, emptyList(), emptyMap(), now))
        assertNull(WatchNext.cardFor("yt", p, emptyList(), emptyMap(), now))
    }
}
