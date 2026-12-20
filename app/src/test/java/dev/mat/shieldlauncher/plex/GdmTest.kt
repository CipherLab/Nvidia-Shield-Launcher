package dev.mat.shieldlauncher.plex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GdmTest {
    @Test
    fun `parses a server reply`() {
        val reply = "HTTP/1.0 200 OK\r\nContent-Type: plex/media-server\r\nResource-Identifier: abc123\r\n" +
            "Name: linuxserver-plex1\r\nPort: 32400\r\nVersion: 1.41\r\n\r\n"
        assertEquals(GdmReply("abc123", 32400), Gdm.parse(reply))
    }

    @Test
    fun `ignores replies that are not media servers`() {
        assertNull(Gdm.parse("HTTP/1.0 200 OK\r\nContent-Type: plex/media-player\r\nResource-Identifier: x\r\nPort: 32500\r\n\r\n"))
    }

    @Test
    fun `local address comes first for the matching server`() {
        val found = mapOf("abc123" to "http://192.168.2.50:32400")
        val server = PlexServer("s", "abc123", "t", true, listOf(PlexConnection("https://x.plex.direct:32400", true, false)))
        assertEquals(listOf("http://192.168.2.50:32400", "https://x.plex.direct:32400"), server.candidateUris(found))
    }
}
