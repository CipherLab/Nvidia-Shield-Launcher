package dev.mat.shieldlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlurTest {
    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private fun red(p: Int) = (p shr 16) and 0xFF

    @Test
    fun `uniform image is unchanged`() {
        val px = IntArray(8 * 6) { argb(40, 80, 120) }
        assertEquals(px.toList(), Blur.box(px, 8, 6, 2).toList())
    }

    @Test
    fun `a bright pixel spreads to its neighbours and its peak drops`() {
        val w = 9; val h = 9
        val px = IntArray(w * h) { argb(0, 0, 0) }
        px[4 * w + 4] = argb(250, 0, 0)
        val out = Blur.box(px, w, h, 1)
        assertTrue(red(out[4 * w + 4]) in 1..249)
        assertTrue(red(out[4 * w + 5]) > 0)
        assertTrue(red(out[3 * w + 4]) > 0)
        assertEquals(0, red(out[0]))
    }

    @Test
    fun `alpha stays opaque`() {
        val px = IntArray(16) { if (it % 2 == 0) argb(255, 255, 255) else argb(0, 0, 0) }
        Blur.box(px, 4, 4, 1).forEach { assertEquals(0xFF, (it ushr 24) and 0xFF) }
    }
}
