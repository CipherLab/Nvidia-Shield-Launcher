package dev.mat.shieldlauncher.apps

data class InstalledApp(val packageName: String, val label: String)

/** The owner's row: an ordered list of picked packages, plus ones they hid. */
data class AppRowPrefs(val picks: List<String>, val hidden: Set<String>)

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
    fun shownRow(prefs: AppRowPrefs?, installed: List<InstalledApp>, recentAt: Map<String, Long>): List<InstalledApp> =
        byRecent(visibleRow(prefs, installed), recentAt).take(ROW_MAX)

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
