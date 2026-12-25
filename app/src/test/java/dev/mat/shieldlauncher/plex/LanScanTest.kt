package dev.mat.shieldlauncher.plex

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class LanScanTest {
    @Test fun neighboursAreTheRestOfTheHomeNetwork() {
        val n = LanScan.neighbours("192.168.2.128")
        assertEquals(253, n.size)
        assertEquals("192.168.2.1", n.first())
        assertEquals("192.168.2.254", n.last())
        assertFalse("192.168.2.128" in n)
    }

    @Test fun readsTheServersId() {
        assertEquals("abc", PlexServers.identity("""{"MediaContainer":{"size":0,"machineIdentifier":"abc","version":"1"}}"""))
        assertEquals(null, PlexServers.identity("<html>"))
    }
}
