package dev.mat.shieldlauncher.history

/** One entry an app posted to Android TV's shared "Watch next" list, with its own link to the episode. */
data class WatchNextEntry(
    val packageName: String,
    val title: String,
    val episodeTitle: String?,
    val season: Int?,
    val episode: Int?,
    val positionMs: Long,
    val durationMs: Long,
    val engagedAt: Long,
    /** True for the episode after one just finished, false for one part-way through. */
    val upNext: Boolean,
    val link: String,
    val artUrl: String?,
)

/** What the top-right card shows and opens. */
data class ContinueCard(
    val packageName: String,
    val title: String,
    /** "S3 E46 · Anya's Era Has Come", if known. */
    val detail: String?,
    val kind: Kind,
    val msLeft: Long?,
    val at: Long,
    /** The app's link to this exact episode; null when all we can do is open the app. */
    val link: String?,
    val artUrl: String?,
    val artFile: String?,
) {
    enum class Kind { Resume, UpNext, OpenApp }

    val key: String get() = key(packageName, title)

    companion object {
        /** Identifies a show for "Remove". Kept free of the characters its storage uses. */
        fun key(pkg: String, title: String) = "$pkg/$title".replace('\n', ' ')
    }
}

object WatchNext {
    /** Our own record and an app's entry this close together are the same viewing. */
    const val SAME_VIEWING_MS = 15 * 60_000L

    fun detail(season: Int?, episode: Int?, episodeTitle: String?): String? {
        val number = listOfNotNull(season?.takeIf { it > 0 }?.let { "S$it" }, episode?.takeIf { it > 0 }?.let { "E$it" }).joinToString(" ")
        return listOfNotNull(number.ifEmpty { null }, episodeTitle?.takeIf { it.isNotBlank() }).joinToString("  ·  ").ifEmpty { null }
    }

    /**
     * The last thing watched in the past day. Apps' own entries win, as they link to the exact
     * episode; [seen] (what we recorded from the player) covers apps that don't post any.
     * [removed] is when the owner removed each show; watching it again brings it back.
     */
    fun card(
        posted: List<WatchNextEntry>, seen: List<WatchEntry>, removed: Map<String, Long>, now: Long,
        maxAgeMs: Long = WatchHistory.CARD_MAX_AGE_MS,
    ): ContinueCard? {
        fun fresh(at: Long, pkg: String, title: String) =
            // Some apps (GeForce NOW) post suggestions dated in the future.
            at in (now - maxAgeMs)..now && at > (removed[ContinueCard.key(pkg, title)] ?: Long.MIN_VALUE)

        val best = posted
            .filter { fresh(it.engagedAt, it.packageName, it.title) }
            .filterNot { !it.upNext && it.durationMs > 0 && it.positionMs >= it.durationMs * WatchHistory.FINISHED }
            .maxByOrNull { it.engagedAt }
        val own = seen.filter { fresh(it.lastWatched, it.packageName, it.title) }.maxByOrNull { it.lastWatched }

        if (own != null && (best == null || own.lastWatched > best.engagedAt)) {
            // The app's entry for the same viewing, which it may have posted a little earlier.
            val match = posted.filter { fresh(it.engagedAt, it.packageName, it.title) && it.packageName == own.packageName }
                .filter { it.title.equals(own.title, ignoreCase = true) || it.engagedAt >= own.lastWatched - SAME_VIEWING_MS }
                .filterNot { differentEpisode(it, own.subtitle) }
                .maxByOrNull { it.engagedAt }
            return match?.toCard() ?: ContinueCard(
                own.packageName, own.title, own.subtitle, ContinueCard.Kind.OpenApp, null, own.lastWatched, null, null, own.artFile,
            )
        }
        return best?.toCard()
    }

    /** The last thing watched in one app, for when it's highlighted. Looks back further: you're asking about that app. */
    fun cardFor(pkg: String, posted: List<WatchNextEntry>, seen: List<WatchEntry>, removed: Map<String, Long>, now: Long): ContinueCard? =
        card(posted.filter { it.packageName == pkg }, seen.filter { it.packageName == pkg }, removed, now, WatchHistory.MAX_AGE_MS)

    private val EPISODE = Regex("""\bS(\d+)\s*:?\s*E(\d+)\b""", RegexOption.IGNORE_CASE)

    /**
     * Disney+ posts an episode only some seconds after it's left, so its entry can still be the
     * previous one. When the player named the episode ("S3:E3 …") and it isn't the entry's, the
     * link would open the wrong one.
     */
    private fun differentEpisode(entry: WatchNextEntry, playing: String?): Boolean {
        val (s, e) = EPISODE.find(playing.orEmpty())?.destructured ?: return false
        return entry.season != null && entry.episode != null && (entry.season != s.toInt() || entry.episode != e.toInt())
    }

    private fun WatchNextEntry.toCard() = ContinueCard(
        packageName, title, detail(season, episode, episodeTitle),
        if (upNext) ContinueCard.Kind.UpNext else ContinueCard.Kind.Resume,
        (durationMs - positionMs).takeIf { !upNext && durationMs > 0 && it > 0 }, engagedAt, link, artUrl, null,
    )
}
