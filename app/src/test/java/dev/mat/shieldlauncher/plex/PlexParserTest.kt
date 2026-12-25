package dev.mat.shieldlauncher.plex

import dev.mat.shieldlauncher.history.WatchNextEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlexParserTest {
    private val items = PlexParser.parseHub(fixture("continue_watching.json"), BASE, "srv", TOKEN)

    private fun item(key: String) = items.first { it.link.contains("metadata%2F$key&") }

    @Test
    fun `parses episode part-way through`() {
        val ep = item("101")
        assertEquals(PLEX_APP, ep.packageName)
        assertEquals("Harbour Lights", ep.title)
        assertEquals("The Lighthouse", ep.episodeTitle)
        assertEquals(2 to 5, ep.season to ep.episode)
        assertEquals(1_380_000L, ep.positionMs)
        assertEquals(false, ep.upNext)
    }

    @Test
    fun `parses movie with its year`() {
        val m = item("202")
        assertEquals("Paper Moons", m.title)
        assertEquals("2023", m.episodeTitle)
        assertEquals(null, m.season)
    }

    @Test
    fun `episode not started is up next`() {
        assertEquals(true, item("103").upNext)
    }

    @Test
    fun `skips non-video types`() {
        assertEquals(3, items.size)
    }

    @Test
    fun `link is the one the Plex app builds`() {
        assertEquals(
            "plex://watch/video?uri=server%3A%2F%2Fsrv%2Fcom.plexapp.plugins.library%2Flibrary%2Fmetadata%2F101&offset=1380000",
            item("101").link,
        )
    }

    @Test
    fun `last viewed is in milliseconds, 0 when unknown`() {
        val body = """{"MediaContainer":{"Metadata":[{"ratingKey":"1","type":"movie","title":"A","lastViewedAt":1700000000},{"ratingKey":"2","type":"movie","title":"B"}]}}"""
        assertEquals(listOf(1_700_000_000_000L, 0L), PlexParser.parseHub(body, BASE, "srv", TOKEN).map { it.engagedAt })
    }

    @Test
    fun `token is in artUrl only as X-Plex-Token query param`() {
        val url = item("101").artUrl!!
        assertTrue(url, url.startsWith("$BASE/photo/:/transcode?"))
        assertTrue(url, url.endsWith("&X-Plex-Token=$TOKEN"))
        assertEquals(1, Regex(TOKEN).findAll(url).count())
    }

    @Test
    fun `empty hub yields empty list`() {
        assertEquals(emptyList<WatchNextEntry>(), PlexParser.parseHub(fixture("continue_watching_empty.json"), BASE, "srv", TOKEN))
    }

    @Test
    fun `parses onDeck shape`() {
        assertEquals(listOf("Paper Moons"), PlexParser.parseHub(fixture("on_deck.json"), BASE, "srv", TOKEN).map { it.title })
    }
}
