package dev.mat.shieldlauncher.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class EdgeExtendTest {
    // 2 wide, 5 tall: rows are 1..5 (both pixels the row number).
    private val img = IntArray(10) { it / 2 + 1 }

    @Test fun repeatsInsetEdgeRowsAboveAndBelow() {
        val out = EdgeExtend.rows(img, 2, 5, 9, inset = 1)
        // 2 rows of row 2 above, the image, 2 rows of row 4 below.
        assertArrayEquals(intArrayOf(2, 2, 2, 2, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 4, 4, 4, 4), out)
    }

    @Test fun sameHeightIsUnchanged() {
        assertArrayEquals(img, EdgeExtend.rows(img, 2, 5, 5))
    }
}
