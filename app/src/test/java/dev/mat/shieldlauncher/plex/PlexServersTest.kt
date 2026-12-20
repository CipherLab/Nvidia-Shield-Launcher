package dev.mat.shieldlauncher.plex

import org.junit.Assert.assertEquals
import org.junit.Test

class PlexServersTest {
    private val body = """[
      {"name":"Phone","provides":"client,player","clientIdentifier":"c1","accessToken":"x","owned":true,"connections":[]},
      {"name":"Friend","provides":"server","clientIdentifier":"f1","accessToken":"f","owned":false,
       "connections":[{"uri":"https://friend.example:32400","local":false,"relay":false}]},
      {"name":"Home","provides":"server","clientIdentifier":"m1","accessToken":"srv","owned":true,
       "connections":[
         {"uri":"https://relay.plex.direct:8443","local":false,"relay":true},
         {"uri":"https://1-2-3-4.abc.plex.direct:32400","local":false,"relay":false},
         {"uri":"http://172.17.0.4:32400","local":true,"relay":false},
         {"uri":"https://192-168-2-50.abc.plex.direct:32400","local":true,"relay":false}
       ]}
    ]"""

    @Test
    fun `servers are owned first and clients are dropped`() {
        val servers = PlexServers.parse(body)
        assertEquals(listOf("m1", "f1"), servers.map { it.machineId })
        assertEquals("srv", servers.first().accessToken)
    }

    @Test
    fun `connections are tried local then remote then relay`() {
        val home = PlexServers.parse(body).first()
        assertEquals(
            listOf(
                "http://172.17.0.4:32400",
                "https://192-168-2-50.abc.plex.direct:32400",
                "https://1-2-3-4.abc.plex.direct:32400",
                "https://relay.plex.direct:8443",
            ),
            home.candidateUris(),
        )
    }
}
