package loyalty.card.wallet.imaging

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.hypot

/** Homography from the unit square to an arbitrary quadrilateral, plus the inverse-mapped warp. */
object Perspective {
    /**
     * Solves for H with H * (u, v, 1) ~ (x, y) for the corners (0,0), (1,0), (1,1), (0,1) of [quad]
     * given as x0,y0,x1,y1,x2,y2,x3,y3. Returns null for degenerate quads.
     */
    fun homography(quad: FloatArray): DoubleArray? {
        if (quad.size != 8) return null
        val us = doubleArrayOf(0.0, 1.0, 1.0, 0.0)
        val vs = doubleArrayOf(0.0, 0.0, 1.0, 1.0)
        val a = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val u = us[i]
            val v = vs[i]
            val x = quad[i * 2].toDouble()
            val y = quad[i * 2 + 1].toDouble()
            val r1 = i * 2
            a[r1][0] = u
            a[r1][1] = v
            a[r1][2] = 1.0
            a[r1][6] = -u * x
            a[r1][7] = -v * x
            a[r1][8] = x
            val r2 = r1 + 1
            a[r2][3] = u
            a[r2][4] = v
            a[r2][5] = 1.0
            a[r2][6] = -u * y
            a[r2][7] = -v * y
            a[r2][8] = y
        }
        val h = solve(a) ?: return null
        if (h.any { it.isNaN() || it.isInfinite() }) return null
        return h
    }

    /** Gaussian elimination with partial pivoting on an n x (n+1) augmented matrix. */
    private fun solve(a: Array<DoubleArray>): DoubleArray? {
        val n = a.size
        for (col in 0 until n) {
            var pivot = col
            for (r in col + 1 until n) if (abs(a[r][col]) > abs(a[pivot][col])) pivot = r
            if (abs(a[pivot][col]) < 1e-12) return null
            val tmp = a[col]
            a[col] = a[pivot]
            a[pivot] = tmp
            for (r in 0 until n) {
                if (r == col) continue
                val f = a[r][col] / a[col][col]
                if (f == 0.0) continue
                for (c in col..n) a[r][c] -= f * a[col][c]
            }
        }
        return DoubleArray(n) { a[it][n] / a[it][it] }
    }

    /** Size of the rectified quad: mean opposite edge lengths. */
    fun quadSize(quad: FloatArray): Pair<Int, Int> {
        val w = (hypot(quad[2] - quad[0], quad[3] - quad[1]) + hypot(quad[4] - quad[6], quad[5] - quad[7])) / 2.0
        val h = (hypot(quad[6] - quad[0], quad[7] - quad[1]) + hypot(quad[4] - quad[2], quad[5] - quad[3])) / 2.0
        return w.toInt().coerceAtLeast(1) to h.toInt().coerceAtLeast(1)
    }

    /** Warps the quad (TL,TR,BR,BL in source pixels) into an ARGB bitmap of [outW] x [outH] with bilinear sampling. */
    fun warp(
        src: Bitmap,
        quad: FloatArray,
        outW: Int,
        outH: Int,
    ): Bitmap? {
        if (quad.size != 8 || outW <= 0 || outH <= 0) return null
        val dst = floatArrayOf(0f, 0f, outW.toFloat(), 0f, outW.toFloat(), outH.toFloat(), 0f, outH.toFloat())
        val matrix = Matrix()
        if (!matrix.setPolyToPoly(quad, 0, dst, 0, 4)) return null
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
        Canvas(out).drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), paint)
        paint.shader = null
        return out
    }

    private fun sample(
        p: IntArray,
        sw: Int,
        sh: Int,
        x: Double,
        y: Double,
    ): Int {
        val lastX = sw - 1
        val lastY = sh - 1
        if (x < 0.0 || y < 0.0 || x > lastX || y > lastY) return p[y.toInt().coerceIn(0, lastY) * sw + x.toInt().coerceIn(0, lastX)]
        val x0 = x.toInt()
        val y0 = y.toInt()
        val fx = x - x0
        val fy = y - y0
        val x1 = if (x0 < lastX) x0 + 1 else x0
        val y1 = if (y0 < lastY) y0 + 1 else y0
        val i00 = p[y0 * sw + x0]
        val i10 = p[y0 * sw + x1]
        val i01 = p[y1 * sw + x0]
        val i11 = p[y1 * sw + x1]
        val w00 = (1 - fx) * (1 - fy)
        val w10 = fx * (1 - fy)
        val w01 = (1 - fx) * fy
        val w11 = fx * fy
        val r = red(i00) * w00 + red(i10) * w10 + red(i01) * w01 + red(i11) * w11
        val g = green(i00) * w00 + green(i10) * w10 + green(i01) * w01 + green(i11) * w11
        val b = blue(i00) * w00 + blue(i10) * w10 + blue(i01) * w01 + blue(i11) * w11
        return (0xFF shl 24) or (r.toInt() shl 16) or (g.toInt() shl 8) or b.toInt()
    }

    private fun red(c: Int): Double = ((c shr 16) and 0xFF).toDouble()

    private fun green(c: Int): Double = ((c shr 8) and 0xFF).toDouble()

    private fun blue(c: Int): Double = (c and 0xFF).toDouble()
}
