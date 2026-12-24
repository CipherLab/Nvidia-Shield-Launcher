package dev.mat.shieldlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RowScrollTest {
    // A 1000-wide row with 40 of margin each side: tiles show between 40 and 960.
    private fun d(offset: Float, size: Float) = RowScroll.distance(offset, size, 1000f, 40f)

    @Test fun visibleTileDoesNotScroll() {
        assertEquals(0f, d(300f, 100f))
        assertEquals(0f, d(40f, 500f))
        assertEquals(0f, d(860f, 100f))
    }

    @Test fun offTheRightScrollsJustEnough() {
        assertEquals(50f, d(910f, 100f))
    }

    @Test fun offTheLeftLinesUpWithTheMargin() {
        assertEquals(-140f, d(-100f, 100f))
    }

    @Test fun tileWiderThanTheRowAlignsToTheStart() {
        assertEquals(60f, d(100f, 2000f))
    }
}
