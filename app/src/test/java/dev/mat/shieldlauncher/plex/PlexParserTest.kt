package dev.mat.shieldlauncher.plex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlexParserTest {
    private val items = PlexParser.parseHub(fixture("continue_watching.json"), BASE, TOKEN)

    @Test
    fun `parses episode with progress`() {
        val ep = items.first { it.ratingKey == "101" }
        assertEquals(Kind.EPISODE, ep.type)
        assertEquals("Harbour Lights", ep.title)
        assertEquals(0.5f, ep.progress)
        assertEquals(23, ep.minutesLeft)
        assertEquals("S2 E5 · 23 min left", ep.subtitle)
    }

    @Test
    fun `parses movie`() {
        val m = items.first { it.ratingKey == "202" }
        assertEquals(Kind.MOVIE, m.type)
        assertEquals("Paper Moons", m.title)
        assertEquals("2023 · 1 h 12 min left", m.subtitle)
    }

    @Test
    fun `next-up episode has zero progress`() {
        val ep = items.first { it.ratingKey == "103" }
        assertEquals(0f, ep.progress)
        assertEquals("S2 E6 · 45 min", ep.subtitle)
    }

    @Test
    fun `skips non-video types`() {
        assertEquals(listOf("101", "202", "103"), items.map { it.ratingKey })
    }

    @Test
    fun `missing thumb gives null artUrl`() {
        assertNull(items.first { it.ratingKey == "103" }.artUrl)
    }

    @Test
    fun `token is in artUrl only as X-Plex-Token query param and base is local`() {
        val url = items.first { it.ratingKey == "101" }.artUrl!!
        assertTrue(url, url.startsWith("http://127.0.0.1:32400/photo/:/transcode?"))
        assertTrue(url, url.endsWith("&X-Plex-Token=tok123"))
        assertEquals(1, Regex("tok123").findAll(url).count())
        assertTrue(url, url.contains("width=480&height=270"))
    }

    @Test
    fun `empty hub yields empty list`() {
        assertEquals(emptyList<ContinueItem>(), PlexParser.parseHub(fixture("continue_watching_empty.json"), BASE, TOKEN))
    }

    @Test
    fun `parses onDeck shape`() {
        assertEquals(listOf("202"), PlexParser.parseHub(fixture("on_deck.json"), BASE, TOKEN).map { it.ratingKey })
    }
}
