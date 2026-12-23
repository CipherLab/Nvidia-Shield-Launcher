package dev.mat.shieldlauncher.apps

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** When each app was last opened: stored as "pkg=ms" lines, shown as "today", "yesterday", "3 days ago". */
object OpenedAt {
    fun encode(m: Map<String, Long>): String = m.entries.joinToString("\n") { "${it.key}=${it.value}" }

    fun decode(s: String?): Map<String, Long> = s.orEmpty().lineSequence().mapNotNull { line ->
        val i = line.lastIndexOf('=')
        if (i <= 0) null else line.substring(i + 1).toLongOrNull()?.let { line.substring(0, i) to it }
    }.toMap()

    /** Calendar days between [at] and [now] in [zone]: 0 today, 1 yesterday. Never negative. */
    fun daysAgo(at: Long, now: Long, zone: ZoneId = ZoneId.systemDefault()): Long {
        fun day(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(day(at), day(now)).coerceAtLeast(0)
    }
}
