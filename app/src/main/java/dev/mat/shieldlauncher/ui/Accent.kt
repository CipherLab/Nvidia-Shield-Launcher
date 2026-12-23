package dev.mat.shieldlauncher.ui

/** Picks a banner's accent colour: the most common vivid hue, averaged; neutral if there's none. */
object Accent {
    const val NEUTRAL: Int = (0xFF shl 24) or (0xD8 shl 16) or (0xDC shl 8) or 0xE4

    fun of(px: IntArray): Int {
        val buckets = Array(12) { LongArray(4) } // r, g, b, count
        for (p in px) {
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            val max = maxOf(r, g, b); val min = minOf(r, g, b)
            if (max < 64 || (max - min) * 100 < max * 35) continue // too dark or too grey
            val hue = when (max) {
                r -> ((g - b).toFloat() / (max - min)).let { if (it < 0) it + 6 else it }
                g -> (b - r).toFloat() / (max - min) + 2
                else -> (r - g).toFloat() / (max - min) + 4
            } * 60
            val bucket = buckets[(hue / 30).toInt().coerceIn(0, 11)]
            bucket[0] += r.toLong(); bucket[1] += g.toLong(); bucket[2] += b.toLong(); bucket[3]++
        }
        val best = buckets.maxByOrNull { it[3] } ?: return NEUTRAL
        if (best[3] == 0L) return NEUTRAL
        val n = best[3]
        return (0xFF shl 24) or ((best[0] / n).toInt() shl 16) or ((best[1] / n).toInt() shl 8) or (best[2] / n).toInt()
    }
}
