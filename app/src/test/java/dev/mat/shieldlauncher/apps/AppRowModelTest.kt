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

    @Test fun byRecentPutsLastOpenedFirstAndKeepsTheRestInOrder() {
        val row = listOf("a", "b", "c", "d").map { InstalledApp(it, it) }
        val out = AppRowModel.byRecent(row, mapOf("c" to 200L, "b" to 100L))
        org.junit.Assert.assertEquals(listOf("c", "b", "a", "d"), out.map { it.packageName })
    }

    @Test fun openingFromAllAppsAddsOrUnhidesButLeavesRowAppsAlone() {
        val prefs = AppRowPrefs(listOf("a", "b"), setOf("b"))
        assertEquals(prefs, AppRowModel.opened(prefs, "a"))
        assertEquals(AppRowPrefs(listOf("a", "b"), emptySet()), AppRowModel.opened(prefs, "b"))
        assertEquals(AppRowPrefs(listOf("a", "b", "c"), setOf("b")), AppRowModel.opened(prefs, "c"))
    }

    @Test fun rowShowsTheSevenMostRecentAndRefillsWhenOneIsHidden() {
        val names = ('a'..'i').map { it.toString() } // nine apps; "a" the oldest, "i" the newest
        val installed = names.map { InstalledApp(it, it) }
        val at = names.withIndex().associate { (i, n) -> n to i.toLong() }
        val prefs = AppRowPrefs(names, emptySet())
        assertEquals(listOf("i", "h", "g", "f", "e", "d", "c"), AppRowModel.shownRow(prefs, installed, at).map { it.packageName })
        assertEquals(
            listOf("i", "g", "f", "e", "d", "c", "b"),
            AppRowModel.shownRow(AppRowModel.hide(prefs, "h"), installed, at).map { it.packageName },
        )
    }

    @Test fun movedStopsAtTheEnds() {
        val row = listOf("a", "b", "c")
        assertEquals(listOf("b", "a", "c"), AppRowModel.moved(row, "a", 1))
        assertEquals(row, AppRowModel.moved(row, "a", -1))
        assertEquals(row, AppRowModel.moved(row, "c", 1))
        assertEquals(row, AppRowModel.moved(row, "x", 1))
    }

    @Test fun aMovedOrderHoldsUntilAnAppIsOpenedWhichGoesToTheFront() {
        val row = listOf("a", "b", "c", "d").map { InstalledApp(it, it) }
        val manual = ManualOrder(at = 100, order = listOf("c", "a", "b"))
        val before = mapOf("a" to 30L, "b" to 20L, "c" to 10L)
        assertEquals(listOf("c", "a", "b", "d"), AppRowModel.arrange(row, before, manual).map { it.packageName })
        assertEquals(listOf("b", "c", "a", "d"), AppRowModel.arrange(row, before + ("b" to 200L), manual).map { it.packageName })
    }

    @Test fun manualOrderSurvivesSaving() {
        val m = ManualOrder(5, listOf("com.a", "com.b"))
        assertEquals(m, ManualOrder.decode(m.encode()))
        assertEquals(null, ManualOrder.decode(null))
        assertEquals(null, ManualOrder.decode("junk"))
    }
}
