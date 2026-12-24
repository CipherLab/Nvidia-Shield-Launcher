package dev.mat.shieldlauncher.apps

data class InstalledApp(val packageName: String, val label: String)

/** The owner's row: an ordered list of picked packages, plus ones they hid. */
data class AppRowPrefs(val picks: List<String>, val hidden: Set<String>)

/** An order the owner set by moving tiles, and when. */
data class ManualOrder(val at: Long, val order: List<String>) {
    fun encode(): String = (listOf(at.toString()) + order).joinToString("\n")

    companion object {
        fun decode(s: String?): ManualOrder? {
            val lines = s.orEmpty().split('\n').filter(String::isNotBlank)
            return lines.firstOrNull()?.toLongOrNull()?.let { ManualOrder(it, lines.drop(1)) }
        }
    }
}

object AppRowModel {
    val DEFAULTS: List<String> = listOf(
        "com.plexapp.android",
        "com.google.android.youtube.tv",
        "com.disney.disneyplus",
        "com.nvidia.tegrazone3",
        "com.spotify.tv.android",
        "com.amazon.amazonvideo.livingroom",
        "com.crunchyroll.crunchyroid",
    )

    fun defaults(): AppRowPrefs = AppRowPrefs(DEFAULTS, emptySet())

    /** Picks in order, skipping hidden ones and ones not installed (they keep their slot). */
    fun visibleRow(prefs: AppRowPrefs?, installed: List<InstalledApp>): List<InstalledApp> {
        val p = prefs ?: defaults()
        val byPkg = installed.associateBy { it.packageName }
        return p.picks.filterNot { it in p.hidden }.mapNotNull { byPkg[it] }
    }

    /** How many apps the row shows. */
    const val ROW_MAX = 7

    /**
     * The row as shown: the [ROW_MAX] most recent of the visible picks. Older ones stay picked,
     * so they come back when a newer one is hidden or uninstalled.
     */
    fun shownRow(
        prefs: AppRowPrefs?, installed: List<InstalledApp>, recentAt: Map<String, Long>, manual: ManualOrder? = null,
    ): List<InstalledApp> = arrange(visibleRow(prefs, installed), recentAt, manual).take(ROW_MAX)

    /**
     * Most recent first, except that apps not opened since the owner last moved a tile keep the
     * order they were left in. Opening an app still brings it to the front.
     */
    fun arrange(row: List<InstalledApp>, recentAt: Map<String, Long>, manual: ManualOrder?): List<InstalledApp> {
        val recent = byRecent(row, recentAt)
        if (manual == null) return recent
        val (since, before) = recent.partition { (recentAt[it.packageName] ?: Long.MIN_VALUE) > manual.at }
        val placed = manual.order.mapNotNull { pkg -> before.firstOrNull { it.packageName == pkg } }
        return since + placed + (before - placed.toSet())
    }

    /** [order] with [pkg] moved [delta] places, stopping at the ends. */
    fun moved(order: List<String>, pkg: String, delta: Int): List<String> {
        val from = order.indexOf(pkg)
        if (from < 0) return order
        val to = (from + delta).coerceIn(0, order.lastIndex)
        return order.toMutableList().apply { add(to, removeAt(from)) }
    }

    /** Most recently opened first; apps never opened keep their row order after them. */
    fun byRecent(row: List<InstalledApp>, openedAt: Map<String, Long>): List<InstalledApp> =
        row.withIndex()
            .sortedWith(compareByDescending<IndexedValue<InstalledApp>> { openedAt[it.value.packageName] ?: Long.MIN_VALUE }.thenBy { it.index })
            .map { it.value }

    fun hide(prefs: AppRowPrefs, pkg: String): AppRowPrefs = prefs.copy(hidden = prefs.hidden + pkg)

    /** Adds to the end of the row (or brings a hidden pick back, at the end). */
    fun add(prefs: AppRowPrefs, pkg: String): AppRowPrefs =
        AppRowPrefs(prefs.picks.filterNot { it == pkg } + pkg, prefs.hidden - pkg)

    /** Opened from All apps: joins the row (or comes back to it if hidden); already there, no change. */
    fun opened(prefs: AppRowPrefs, pkg: String): AppRowPrefs =
        if (pkg in prefs.picks && pkg !in prefs.hidden) prefs else add(prefs, pkg)
}
