package dev.mat.shieldlauncher.apps

import android.app.usage.UsageStatsManager
import android.content.Context

/** What Android's usage statistics say about each app: when it was last used, and for how long lately. */
data class UsageSnapshot(val lastUsed: Map<String, Long> = emptyMap(), val recentForegroundMs: Map<String, Long> = emptyMap())

object Usage {
    /** The window the Deck's "last two weeks" playtime covers. */
    const val WINDOW_MS = 14L * 24 * 60 * 60 * 1000

    data class Playtime(val hours: Long, val minutes: Long)

    /** The later of the two times for each app. */
    fun merge(a: Map<String, Long>, b: Map<String, Long>): Map<String, Long> =
        (a.keys + b.keys).associateWith { maxOf(a[it] ?: Long.MIN_VALUE, b[it] ?: Long.MIN_VALUE) }

    /** Whole minutes, split into hours; null under a minute. */
    fun playtime(ms: Long?): Playtime? {
        val min = (ms ?: return null) / 60_000
        return if (min < 1) null else Playtime(min / 60, min % 60)
    }
}

/**
 * Reads usage statistics, which see apps however they were opened (Button Mapper, links, the
 * stock UI). Needs usage access, granted once over adb; without it this returns nothing.
 */
class UsageRepository(context: Context) {
    private val usm = context.getSystemService(UsageStatsManager::class.java)
    private val self = context.packageName

    /** Call off the main thread. */
    fun read(now: Long = System.currentTimeMillis()): UsageSnapshot = runCatching {
        val stats = usm.queryAndAggregateUsageStats(now - Usage.WINDOW_MS, now)
            .filterKeys { it != self }
        UsageSnapshot(
            lastUsed = stats.mapValues { it.value.lastTimeUsed }.filterValues { it > 0 },
            recentForegroundMs = stats.mapValues { it.value.totalTimeInForeground }.filterValues { it > 0 },
        )
    }.getOrDefault(UsageSnapshot())
}
