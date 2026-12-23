package dev.mat.shieldlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class OpenedAtTest {
    private val zone = ZoneId.of("America/Chicago")
    private fun at(d: Int, h: Int) = ZonedDateTime.of(2026, 12, d, h, 0, 0, 0, zone).toInstant().toEpochMilli()

    @Test fun roundTrips() {
        val m = mapOf("com.a" to 1L, "com.b.c" to 99L)
        assertEquals(m, OpenedAt.decode(OpenedAt.encode(m)))
    }

    @Test fun skipsBadLines() {
        assertEquals(mapOf("com.a" to 5L), OpenedAt.decode("com.a=5\ngarbage\n=3\ncom.b=x"))
        assertEquals(emptyMap<String, Long>(), OpenedAt.decode(null))
    }

    @Test fun countsCalendarDays() {
        assertEquals(0, OpenedAt.daysAgo(at(23, 1), at(23, 23), zone))
        assertEquals(1, OpenedAt.daysAgo(at(22, 23), at(23, 1), zone))
        assertEquals(5, OpenedAt.daysAgo(at(18, 12), at(23, 12), zone))
        assertEquals(0, OpenedAt.daysAgo(at(24, 12), at(23, 12), zone))
    }
}
