package loyalty.card.wallet.imaging

import android.graphics.Bitmap

/** Separable box blur (two passes approximate a Gaussian); intended for small bitmaps such as backgrounds. */
object Blur {
    fun blur(
        src: Bitmap,
        radius: Int,
    ): Bitmap {
        val r = radius.coerceIn(1, 64)
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        var current = pixels
        repeat(2) {
            current = boxPass(current, w, h, r, horizontal = true)
            current = boxPass(current, w, h, r, horizontal = false)
        }
        return Bitmap.createBitmap(current, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun boxPass(
        src: IntArray,
        w: Int,
        h: Int,
        r: Int,
        horizontal: Boolean,
    ): IntArray {
        val out = IntArray(src.size)
        val div = 2 * r + 1
        val lineCount = if (horizontal) h else w
        val lineLen = if (horizontal) w else h
        for (line in 0 until lineCount) {
            var sumR = 0
            var sumG = 0
            var sumB = 0
            for (k in -r..r) {
                val p = at(src, line, k.coerceIn(0, lineLen - 1), horizontal, w)
                sumR += red(p)
                sumG += green(p)
                sumB += blue(p)
            }
            for (i in 0 until lineLen) {
                out[indexOf(line, i, horizontal, w)] = (0xFF shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
                val po = at(src, line, (i - r).coerceIn(0, lineLen - 1), horizontal, w)
                val pi = at(src, line, (i + r + 1).coerceIn(0, lineLen - 1), horizontal, w)
                sumR += red(pi) - red(po)
                sumG += green(pi) - green(po)
                sumB += blue(pi) - blue(po)
            }
        }
        return out
    }

    private fun at(
        p: IntArray,
        line: Int,
        i: Int,
        horizontal: Boolean,
        w: Int,
    ): Int = if (horizontal) p[line * w + i] else p[i * w + line]

    private fun indexOf(
        line: Int,
        i: Int,
        horizontal: Boolean,
        w: Int,
    ): Int = if (horizontal) line * w + i else i * w + line

    private fun red(c: Int): Int = (c shr 16) and 0xFF

    private fun green(c: Int): Int = (c shr 8) and 0xFF

    private fun blue(c: Int): Int = c and 0xFF
}
