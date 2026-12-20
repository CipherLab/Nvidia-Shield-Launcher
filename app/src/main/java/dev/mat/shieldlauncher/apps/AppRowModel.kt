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

    fun move(prefs: AppRowPrefs, pkg: String, delta: Int): AppRowPrefs {
        val from = prefs.picks.indexOf(pkg)
        if (from < 0) return prefs
        val to = (from + delta).coerceIn(0, prefs.picks.lastIndex)
        if (to == from) return prefs
        val list = prefs.picks.toMutableList()
        list.removeAt(from)
        list.add(to, pkg)
        return prefs.copy(picks = list)
    }

    fun hide(prefs: AppRowPrefs, pkg: String): AppRowPrefs = prefs.copy(hidden = prefs.hidden + pkg)

    /** Adds to the end of the row (or brings a hidden pick back, at the end). */
    fun add(prefs: AppRowPrefs, pkg: String): AppRowPrefs =
        AppRowPrefs(prefs.picks.filterNot { it == pkg } + pkg, prefs.hidden - pkg)
}
