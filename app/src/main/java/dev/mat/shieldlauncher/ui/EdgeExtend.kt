package dev.mat.shieldlauncher.ui

/**
 * Makes a wide banner tall by repeating its top and bottom rows of pixels above and below it,
 * so a capsule's padding continues the banner's own background (black, white, a gradient's ends).
 */
object EdgeExtend {
    /**
     * [px] is a [w]x[h] image; returns a [w]x[outH] image with it centred vertically. Rows are
     * sampled [inset] pixels in from the edge, to skip any anti-aliased border.
     */
    fun rows(px: IntArray, w: Int, h: Int, outH: Int, inset: Int = 2): IntArray {
        require(outH >= h)
        val out = IntArray(w * outH)
        val top = (outH - h) / 2
        val topRow = inset.coerceIn(0, h - 1)
        val bottomRow = (h - 1 - inset).coerceIn(0, h - 1)
        for (y in 0 until outH) {
            val src = when {
                y < top -> topRow
                y >= top + h -> bottomRow
                else -> y - top
            }
            System.arraycopy(px, src * w, out, y * w, w)
        }
        return out
    }
}
