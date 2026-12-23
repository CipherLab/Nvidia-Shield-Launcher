package dev.mat.shieldlauncher.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class AccentTest {
    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `vivid colour wins over black and white`() {
        // Mostly black and white with an orange logo: the accent is the orange.
        val px = IntArray(100) { i -> when { i < 60 -> argb(0, 0, 0); i < 85 -> argb(255, 255, 255); else -> argb(255, 100, 0) } }
        assertEquals(argb(255, 100, 0), Accent.of(px))
    }

    @Test
    fun `greyscale banner gives a neutral light grey`() {
        val px = IntArray(50) { if (it % 2 == 0) argb(0, 0, 0) else argb(255, 255, 255) }
        assertEquals(Accent.NEUTRAL, Accent.of(px))
    }

    @Test
    fun `averages similar vivid colours`() {
        val px = intArrayOf(argb(0, 120, 200), argb(0, 140, 220))
        assertEquals(argb(0, 130, 210), Accent.of(px))
    }
}
