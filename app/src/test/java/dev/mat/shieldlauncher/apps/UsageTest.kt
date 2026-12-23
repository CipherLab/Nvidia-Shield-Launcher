package dev.mat.shieldlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UsageTest {
    @Test fun mergeKeepsTheLaterTimeForEachApp() {
        val own = mapOf("a" to 100L, "b" to 500L)
        val system = mapOf("a" to 300L, "c" to 50L)
        assertEquals(mapOf("a" to 300L, "b" to 500L, "c" to 50L), Usage.merge(own, system))
    }

    @Test fun playtimeRoundsDownToMinutesAndSplitsHours() {
        assertEquals(Usage.Playtime(0, 45), Usage.playtime(45 * 60_000L + 59_000))
        assertEquals(Usage.Playtime(3, 20), Usage.playtime((3 * 60 + 20) * 60_000L))
    }

    @Test fun underAMinuteIsNoPlaytime() {
        assertNull(Usage.playtime(59_000))
        assertNull(Usage.playtime(null))
    }
}
