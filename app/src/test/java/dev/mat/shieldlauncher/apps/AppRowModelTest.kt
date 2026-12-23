package dev.mat.shieldlauncher.apps

import org.junit.Assert.assertEquals
import org.junit.Test

class AppRowModelTest {
    private fun app(p: String) = InstalledApp(p, p)

    @Test
    fun `first run uses defaults in order`() {
        val installed = (AppRowModel.DEFAULTS.reversed() + "com.other").map(::app)
        val row = AppRowModel.visibleRow(null, installed).map { it.packageName }
        assertEquals(
            listOf(
                "com.plexapp.android",
                "com.google.android.youtube.tv",
                "com.disney.disneyplus",
                "com.nvidia.tegrazone3",
                "com.spotify.tv.android",
                "com.amazon.amazonvideo.livingroom",
                "com.crunchyroll.crunchyroid",
            ),
            row,
        )
    }

    @Test
    fun `uninstalled pick is skipped but kept`() {
        val prefs = AppRowPrefs(listOf("a", "b", "c"), emptySet())
        assertEquals(listOf("a", "c"), AppRowModel.visibleRow(prefs, listOf(app("a"), app("c"))).map { it.packageName })
        assertEquals(listOf("c", "a", "b"), AppRowModel.move(prefs, "c", -1, setOf("a", "c")).picks)
    }

    @Test
    fun `hidden apps are left out`() {
        val installed = listOf("a", "b", "c").map(::app)
        val hidden = AppRowModel.hide(AppRowPrefs(listOf("a", "b", "c"), emptySet()), "b")
        assertEquals(listOf("a", "c"), AppRowModel.visibleRow(hidden, installed).map { it.packageName })
        val back = AppRowModel.add(hidden, "b")
        assertEquals(listOf("a", "c", "b"), back.picks)
        assertEquals(emptySet<String>(), back.hidden)
    }

    @Test
    fun `move clamps at ends`() {
        val prefs = AppRowPrefs(listOf("a", "b"), emptySet())
        assertEquals(listOf("a", "b"), AppRowModel.move(prefs, "a", -1, setOf("a", "b")).picks)
        assertEquals(listOf("a", "b"), AppRowModel.move(prefs, "b", 1, setOf("a", "b")).picks)
    }

    @Test
    fun `move steps past hidden and uninstalled picks to the next visible tile`() {
        val prefs = AppRowPrefs(listOf("a", "x", "b", "h", "c"), setOf("h"))
        val installed = setOf("a", "b", "c", "h")
        assertEquals(listOf("a", "x", "h", "c", "b"), AppRowModel.move(prefs, "b", 1, installed).picks)
        assertEquals(listOf("b", "a", "x", "h", "c"), AppRowModel.move(prefs, "b", -1, installed).picks)
    }

    @Test fun byRecentPutsLastOpenedFirstAndKeepsTheRestInOrder() {
        val row = listOf("a", "b", "c", "d").map { InstalledApp(it, it) }
        val out = AppRowModel.byRecent(row, mapOf("c" to 200L, "b" to 100L))
        org.junit.Assert.assertEquals(listOf("c", "b", "a", "d"), out.map { it.packageName })
    }
}
