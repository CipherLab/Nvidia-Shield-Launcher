package dev.mat.shieldlauncher.ui

import android.graphics.Bitmap

/** A small CPU blur for the backdrop (Modifier.blur needs Android 12; the SHIELD is on 11). */
object Blur {
    /** Separable box blur on opaque ARGB pixels, edges clamped. */
    fun box(px: IntArray, w: Int, h: Int, radius: Int): IntArray {
        val tmp = pass(px, w, h, radius, horizontal = true)
        return pass(tmp, w, h, radius, horizontal = false)
    }

    private fun pass(src: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean): IntArray {
        val out = IntArray(src.size)
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val n = 2 * r + 1
        for (line in 0 until lines) {
            fun at(i: Int): Int {
                val c = i.coerceIn(0, len - 1)
                return if (horizontal) src[line * w + c] else src[c * w + line]
            }
            var rs = 0; var gs = 0; var bs = 0
            for (i in -r..r) { val p = at(i); rs += (p shr 16) and 0xFF; gs += (p shr 8) and 0xFF; bs += p and 0xFF }
            for (i in 0 until len) {
                val idx = if (horizontal) line * w + i else i * w + line
                out[idx] = (0xFF shl 24) or ((rs / n) shl 16) or ((gs / n) shl 8) or (bs / n)
                val add = at(i + r + 1); val drop = at(i - r)
                rs += ((add shr 16) and 0xFF) - ((drop shr 16) and 0xFF)
                gs += ((add shr 8) and 0xFF) - ((drop shr 8) and 0xFF)
                bs += (add and 0xFF) - (drop and 0xFF)
            }
        }
        return out
    }

    /** Shrinks to [w]x[h], blurs three times (close to a Gaussian), returns a small bitmap to stretch. */
    fun backdrop(src: Bitmap, w: Int = 64, h: Int = 36, radius: Int = 4): Bitmap {
        val small = Bitmap.createScaledBitmap(src.copy(Bitmap.Config.ARGB_8888, false), w, h, true)
        var px = IntArray(w * h).also { small.getPixels(it, 0, w, 0, 0, w, h) }
        repeat(3) { px = box(px, w, h, radius) }
        return Bitmap.createBitmap(px, w, h, Bitmap.Config.ARGB_8888)
    }
}
