package dev.mat.shieldlauncher.plex

import kotlinx.coroutines.test.runTest
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlexAuthTest {
    private val server = MockWebServer().apply { start() }
    private val auth = PlexAuth(OkHttpClient(), "client-1", server.url("/").toString().trimEnd('/'))

    @After fun stop() = server.shutdown()

    @Test
    fun `createPin parses id and code`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":42,"code":"AB12","expiresIn":900,"authToken":null}"""))
        val pin = auth.createPin()
        assertEquals(42L, pin.id)
        assertEquals("AB12", pin.code)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/v2/pins", req.path)
        assertEquals("client-1", req.getHeader("X-Plex-Client-Identifier"))
    }

    @Test
    fun `poll returns null until authToken appears`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":42,"code":"AB12","authToken":null}"""))
        server.enqueue(MockResponse().setBody("""{"id":42,"code":"AB12","authToken":"user-tok"}"""))
        val pin = Pin(42, "AB12", Long.MAX_VALUE)
        assertNull(auth.poll(pin))
        assertEquals("user-tok", auth.poll(pin))
        assertEquals("/api/v2/pins/42", server.takeRequest().path)
    }

    @Test
    fun `servers fetches resources with the user token`() = runTest {
        server.enqueue(MockResponse().setBody("""[
          {"name":"Phone","provides":"client,player","clientIdentifier":"c1","accessToken":"nope","connections":[]},
          {"name":"SHIELD","provides":"server","clientIdentifier":"m1","accessToken":"srv-tok","owned":true,
           "connections":[{"uri":"http://10.0.0.5:32400","local":true}]}
        ]"""))
        val servers = auth.servers("user-tok")
        assertEquals(listOf("srv-tok"), servers.map { it.accessToken })
        val req = server.takeRequest()
        assertEquals("/api/v2/resources?includeHttps=1&includeRelay=1", req.path)
        assertEquals("user-tok", req.getHeader("X-Plex-Token"))
    }
}
