package loyalty.card.wallet.imaging

import android.graphics.Bitmap
import loyalty.card.wallet.data.CARD_RATIO
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin loyalty card boundary detector.
 *
 * Pipeline: color structure-tensor gradients with non-maximum suppression,
 * oriented Hough voting on NMS ridges (with per-orientation quotas so texture
 * cannot crowd out card sides), two candidate generators (pairs of Hough lines
 * and sparse rotated projections), isolation/extension scoring with a
 * parallelism prior, and sub-pixel edge refinement. Returns a normalized quad
 * [TL, TR, BR, BL] or null when no confident frame is found.
 */
object CardDetector {
    private const val MAX_DIM = 240
    private const val THETA_BINS = 120
    private const val RHO_STEP = 2f
    private const val MAX_PEAKS = 48

    /** Support credited to a side that was placed by the card ratio rather than seen. */
    private const val VIRTUAL_SUPPORT = 0.55f

    /** Line pairs combined into quads; the strongest pairs come first. */
    private const val MAX_PAIRS = 210

    /** Quads that pass the coarse ranking and get the full side measurement. */
    private const val MAX_FULL_EVALUATIONS = 220

    /** A pair-based result this good needs no second opinion from the projection search. */
    private const val CONFIDENT_SCORE = 0.72f

    /** Perpendicular offsets (px) of the bands used to tell a card edge from a line inside the print. */
    private val OFF_BAND = intArrayOf(-5, -4, 4, 5)

    /** Fractions of a side's length probed beyond each corner for a continuing edge. */
    private val EXT_PROBES = floatArrayOf(0.08f, 0.14f, 0.22f)

    /** Optional diagnostics sink for tuning; never set by the app. */
    @Volatile
    var debugLog: ((String) -> Unit)? = null

    private data class HoughLine(
        val theta: Float,
        val cosT: Float,
        val sinT: Float,
        val rho: Float,
        val score: Float,
    )

    private data class Line2D(
        val nx: Float,
        val ny: Float,
        val rho: Float,
    )

    private data class Point(
        val x: Float,
        val y: Float,
    )

    private data class WeightedPoint(
        val x: Float,
        val y: Float,
        val w: Float,
    )

    fun detect(src: Bitmap): FloatArray? {
        if (src.width < 32 || src.height < 32) return null

        val scaled = downscale(src, MAX_DIM)

        val w = scaled.width
        val h = scaled.height
        val n = w * h
        val pixels = IntArray(n)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== src) scaled.recycle()

        val r = IntArray(n)
        val g = IntArray(n)
        val b = IntArray(n)
        for (i in 0 until n) {
            val c = pixels[i]
            r[i] = (c shr 16) and 0xFF
            g[i] = (c shr 8) and 0xFF
            b[i] = c and 0xFF
        }
        // A binomial blur suppresses fabric weave and wood grain, which would
        // otherwise outvote the card boundary, while a step edge survives.
        smooth5(r, w, h)
        smooth5(g, w, h)
        smooth5(b, w, h)

        val mag = FloatArray(n)
        val ux = FloatArray(n)
        val uy = FloatArray(n)
        val evidence = FloatArray(2 * n)
        val dir = ByteArray(n)
        computeColorSobel(r, g, b, w, h, mag, ux, uy, evidence, dir)

        val nms = FloatArray(n)
        val nonZero = FloatArray(n)
        var nzCount = 0
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val m = mag[i]
                if (m <= 0f) continue
                val (m1, m2) =
                    when (dir[i].toInt()) {
                        0 -> mag[i - 1] to mag[i + 1]
                        1 -> mag[i - w + 1] to mag[i + w - 1]
                        2 -> mag[i - w] to mag[i + w]
                        else -> mag[i - w - 1] to mag[i + w + 1]
                    }
                if (m >= m1 && m >= m2) {
                    nms[i] = m
                    nonZero[nzCount++] = m
                }
            }
        }
        if (nzCount < 40) return null

        // Keep the floor balanced: high enough to ignore faint background shadows,
        // capped so dense internal textures cannot hide moderate outer borders.
        val p55 = percentile(nonZero, nzCount, 0.55f)
        val voteThresh = maxOf(18f, p55 * 0.48f).coerceAtMost(44f)
        debugLog?.invoke("nms=$nzCount p55=%.1f thresh=%.1f".format(p55, voteThresh))

        val lines = extractHoughLines(nms, ux, uy, w, h, voteThresh)
        debugLog?.invoke(
            "lines=${lines.size} " +
                lines.joinToString {
                    "(%.0f,%.0f,%.0f)".format(it.theta * 180f / PI.toFloat(), it.rho, it.score)
                },
        )
        if (lines.size < 4) return null

        return findBestQuad(lines, evidence, mag, nms, ux, uy, voteThresh, w, h)
    }

    /** Separable [1, 4, 6, 4, 1] / 16 blur (sigma ~1 px); borders are clamped. */
    private fun smooth5(
        ch: IntArray,
        w: Int,
        h: Int,
    ) {
        val tmp = IntArray(ch.size)
        for (y in 0 until h) {
            val row = y * w
            tmp[row] = ch[row]
            tmp[row + 1] = (ch[row] * 5 + ch[row + 1] * 6 + ch[row + 2] * 4 + ch[row + 3]) shr 4
            for (x in 2 until w - 2) {
                val i = row + x
                tmp[i] = (ch[i - 2] + 4 * ch[i - 1] + 6 * ch[i] + 4 * ch[i + 1] + ch[i + 2]) shr 4
            }
            val e = row + w - 1
            tmp[e - 1] = (ch[e] * 5 + ch[e - 1] * 6 + ch[e - 2] * 4 + ch[e - 3]) shr 4
            tmp[e] = ch[e]
        }
        for (x in 0 until w) {
            val last = (h - 1) * w + x
            ch[x] = tmp[x]
            ch[w + x] = (tmp[x] * 5 + tmp[w + x] * 6 + tmp[2 * w + x] * 4 + tmp[3 * w + x]) shr 4
            for (y in 2 until h - 2) {
                val i = y * w + x
                ch[i] = (tmp[i - 2 * w] + 4 * tmp[i - w] + 6 * tmp[i] + 4 * tmp[i + w] + tmp[i + 2 * w]) shr 4
            }
            ch[last - w] = (tmp[last] * 5 + tmp[last - w] * 6 + tmp[last - 2 * w] * 4 + tmp[last - 3 * w]) shr 4
            ch[last] = tmp[last]
        }
    }

    /**
     * Shrinks [src] so its long edge is at most [maxEdge]. Halving repeatedly
     * keeps every step at a 2x bilinear scale, which does not alias, unlike a
     * single large bilinear jump.
     */
    private fun downscale(
        src: Bitmap,
        maxEdge: Int,
    ): Bitmap {
        var cur = src
        while (maxOf(cur.width, cur.height) / 2 >= maxEdge) {
            val next = Bitmap.createScaledBitmap(cur, cur.width / 2, cur.height / 2, true)
            if (next !== cur && cur !== src) cur.recycle()
            cur = next
        }
        val edge = maxOf(cur.width, cur.height)
        if (edge <= maxEdge) return cur
        val scale = maxEdge.toFloat() / edge
        val next =
            Bitmap.createScaledBitmap(
                cur,
                (cur.width * scale).roundToInt().coerceAtLeast(32),
                (cur.height * scale).roundToInt().coerceAtLeast(32),
                true,
            )
        if (next !== cur && cur !== src) cur.recycle()
        return next
    }

    /**
     * Computes multi-channel Sobel magnitude and principal color-gradient unit
     * normal via the Di Zenzo structure tensor so isoluminant hue transitions
     * do not cancel out, plus orientation-split edge evidence.
     */
    private fun computeColorSobel(
        r: IntArray,
        g: IntArray,
        b: IntArray,
        w: Int,
        h: Int,
        magOut: FloatArray,
        uxOut: FloatArray,
        uyOut: FloatArray,
        evidenceOut: FloatArray,
        dirOut: ByteArray,
    ) {
        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val gxR = sobelX(r, i, w)
                val gyR = sobelY(r, i, w)
                val gxG = sobelX(g, i, w)
                val gyG = sobelY(g, i, w)
                val gxB = sobelX(b, i, w)
                val gyB = sobelY(b, i, w)

                val gxx = (gxR * gxR + gxG * gxG + gxB * gxB).toFloat()
                val gyy = (gyR * gyR + gyG * gyG + gyB * gyB).toFloat()
                val totalSq = gxx + gyy
                if (totalSq <= 0f) continue

                val gxy = (gxR * gyR + gxG * gyG + gxB * gyB).toFloat()
                val diff = gxx - gyy
                val disc = hypot(diff, 2f * gxy)
                val vx: Float
                val vy: Float
                if (gxx >= gyy) {
                    vx = diff + disc
                    vy = 2f * gxy
                } else {
                    vx = 2f * gxy
                    vy = -diff + disc
                }
                val vNorm = hypot(vx, vy)
                val ux: Float
                val uy: Float
                if (vNorm > 1e-5f) {
                    ux = vx / vNorm
                    uy = vy / vNorm
                } else {
                    ux = 1f
                    uy = 0f
                }

                val m = sqrt(totalSq)
                magOut[i] = m
                uxOut[i] = ux
                uyOut[i] = uy
                evidenceOut[2 * i] = m * ux * ux
                evidenceOut[2 * i + 1] = m * uy * uy

                // Quantize the gradient normal into 4 directions (0, 45, 90, 135 deg) for NMS.
                val ax = abs(ux)
                val ay = abs(uy)
                dirOut[i] =
                    when {
                        ay < 0.41421356f * ax -> 0
                        ax < 0.41421356f * ay -> 2
                        ux * uy > 0f -> 1
                        else -> 3
                    }.toByte()
            }
        }
    }

    private fun sobelX(
        c: IntArray,
        i: Int,
        w: Int,
    ): Int =
        (c[i - w + 1] + 2 * c[i + 1] + c[i + w + 1]) -
            (c[i - w - 1] + 2 * c[i - 1] + c[i + w - 1])

    private fun sobelY(
        c: IntArray,
        i: Int,
        w: Int,
    ): Int =
        (c[i + w - 1] + 2 * c[i + w] + c[i + w + 1]) -
            (c[i - w - 1] + 2 * c[i - w] + c[i - w + 1])

    private fun percentile(
        values: FloatArray,
        count: Int,
        q: Float,
    ): Float {
        val copy = values.copyOf(count)
        copy.sort()
        val idx = ((count - 1) * q).roundToInt().coerceIn(0, count - 1)
        return copy[idx]
    }

    private fun extractHoughLines(
        nms: FloatArray,
        ux: FloatArray,
        uy: FloatArray,
        w: Int,
        h: Int,
        voteThresh: Float,
    ): List<HoughLine> {
        val pi = PI.toFloat()
        val diag = ceil(hypot(w.toFloat(), h.toFloat()))
        val rhoBins = ((2f * diag) / RHO_STEP).toInt() + 1
        val acc = FloatArray(THETA_BINS * rhoBins)
        val cosT = FloatArray(THETA_BINS) { t -> cos(t * PI / THETA_BINS).toFloat() }
        val sinT = FloatArray(THETA_BINS) { t -> sin(t * PI / THETA_BINS).toFloat() }

        for (y in 1 until h - 1) {
            val row = y * w
            for (x in 1 until w - 1) {
                val i = row + x
                val m = nms[i]
                if (m <= voteThresh) continue
                // Square-root compression lets sharp borders outvote long faint wood/fabric grain
                // without letting a single bright glare blind everything else.
                val wt = sqrt(m / voteThresh).coerceAtMost(3.0f)
                var t = atan2(uy[i], ux[i])
                if (t < 0f) t += pi
                if (t >= pi) t -= pi
                val tCenter = ((t / pi) * THETA_BINS).roundToInt() % THETA_BINS
                for (dt in -1..1) {
                    val tb = (tCenter + dt + THETA_BINS) % THETA_BINS
                    val rho = x * cosT[tb] + y * sinT[tb]
                    val rBin = ((rho + diag) / RHO_STEP).roundToInt().coerceIn(0, rhoBins - 1)
                    acc[tb * rhoBins + rBin] += wt * (if (dt == 0) 1f else 0.5f)
                }
            }
        }

        // Low floor: a card side is often the only line in its orientation and
        // must reach the quad search even with few votes.
        val minVotes = minOf(w, h) * 0.08f
        val above = LongArray(acc.size)
        var aboveCount = 0
        for (i in acc.indices) {
            val s = acc[i]
            if (s > minVotes) {
                above[aboveCount++] = (s.toRawBits().toLong() shl 24) or i.toLong()
            }
        }
        if (aboveCount == 0) return emptyList()
        above.sort(0, aboveCount)

        val suppressed = BooleanArray(acc.size)
        val peaks = mutableListOf<HoughLine>()
        val overflow = mutableListOf<HoughLine>()
        val perClass = IntArray(3)
        val classQuota = MAX_PEAKS / 3 - 2 // 14 reserved per orientation; remaining slots go to strongest overflow

        // Tight suppression keeps nearby outer borders distinct from parallel internal graphics.
        val tRadius = 3 // +/- 4.5 degrees
        val rRadius = 2 // +/- 4 px

        for (k in aboveCount - 1 downTo 0) {
            val bestIdx = (above[k] and 0xFFFFFFL).toInt()
            if (suppressed[bestIdx]) continue
            val bestScore = acc[bestIdx]
            val bestT = bestIdx / rhoBins
            val bestR = bestIdx % rhoBins
            val angle = (bestT * PI / THETA_BINS).toFloat()
            val deg = angle * 180f / pi
            val c =
                when {
                    deg < 35f || deg > 145f -> 0
                    deg in 55f..125f -> 1
                    else -> 2
                }
            val rho = bestR * RHO_STEP - diag
            val line = HoughLine(angle, cosT[bestT], sinT[bestT], rho, bestScore)

            if (perClass[c] < classQuota) {
                perClass[c]++
                peaks.add(line)
            } else if (overflow.size < MAX_PEAKS) {
                overflow.add(line)
            }

            // Suppress nearby bins, wrapping theta around PI with negated rho.
            for (dt in -tRadius..tRadius) {
                val rawT = bestT + dt
                val wrapped = rawT < 0 || rawT >= THETA_BINS
                val tb = (rawT + THETA_BINS) % THETA_BINS
                val rCenter = if (wrapped) rhoBins - 1 - bestR else bestR
                val rStart = (rCenter - rRadius).coerceAtLeast(0)
                val rEnd = (rCenter + rRadius).coerceAtMost(rhoBins - 1)
                val base = tb * rhoBins
                for (rBin in rStart..rEnd) suppressed[base + rBin] = true
            }

            if (perClass[0] >= classQuota && perClass[1] >= classQuota && perClass[2] >= classQuota &&
                peaks.size + overflow.size >= MAX_PEAKS
            ) {
                break
            }
        }

        for (line in overflow) {
            if (peaks.size >= MAX_PEAKS) break
            peaks.add(line)
        }
        return peaks
    }

    private class SideScore(
        val support: Float,
        val mean: Float,
        /** Fraction of probes beyond the corners that still see this side's edge (0 = clean corners). */
        val extension: Float,
    ) {
        val score: Float = 0.6f * support + 0.4f * mean
    }

    private class QuadEval(
        val quad: List<Point>,
        val sides: List<SideScore>,
        /** Index of a side placed by the card ratio instead of evidence, or -1. */
        val virtualSide: Int,
        val score: Float,
    )

    /**
     * Measures edge evidence for candidate sides. Every side is sampled along
     * its length; a sample counts when an edge aligned with the side normal sits
     * on the side and the bands a few pixels to either side are quieter, so a
     * line drawn through a textured region scores lower than an isolated edge.
     */
    private class Evaluator(
        private val evidence: FloatArray,
        private val mag: FloatArray,
        private val ux: FloatArray,
        private val uy: FloatArray,
        voteThresh: Float,
        private val w: Int,
        private val h: Int,
    ) {
        /** Balanced saturation midpoint so moderate-contrast borders aren't starved by bright glares. */
        val midT: Float

        init {
            val sorted = FloatArray(w * h)
            var k = 0
            for (i in 0 until w * h) {
                val m = mag[i]
                if (m > voteThresh) sorted[k++] = m
            }
            val p90 =
                if (k > 0) {
                    sorted.sort(0, k)
                    sorted[((k - 1) * 0.90f).toInt().coerceIn(0, k - 1)]
                } else {
                    voteThresh * 2f
                }
            midT = maxOf(42f, 0.32f * p90).coerceAtMost(105f)
        }

        /** Strongest coarse evidence of orientation [c] within 2 px of (x, y). */
        private fun peakCoarse(
            x: Float,
            y: Float,
            nx: Float,
            ny: Float,
            c: Int,
        ): Float {
            val e = evidence
            val w = w
            val h = h
            var best = 0f
            for (o in -2..2) {
                val xi = (x + nx * o + 0.5f).toInt()
                val yi = (y + ny * o + 0.5f).toInt()
                if (xi < 0 || yi < 0 || xi >= w || yi >= h) continue
                val v = e[2 * (yi * w + xi) + c]
                if (v > best) best = v
            }
            return best
        }

        /** Strongest gradient magnitude aligned within ~28 degrees of (nx, ny) within 2 px. */
        private fun peakAligned(
            x: Float,
            y: Float,
            nx: Float,
            ny: Float,
        ): Float {
            val m = mag
            val uxa = ux
            val uya = uy
            val w = w
            val h = h
            var best = 0f
            for (o in -2..2) {
                val xi = (x + nx * o + 0.5f).toInt()
                val yi = (y + ny * o + 0.5f).toInt()
                if (xi < 0 || yi < 0 || xi >= w || yi >= h) continue
                val idx = yi * w + xi
                val v = m[idx]
                if (v > best && abs(uxa[idx] * nx + uya[idx] * ny) >= 0.88f) {
                    best = v
                }
            }
            return best
        }

        private fun isolationFactor(
            x: Float,
            y: Float,
            nx: Float,
            ny: Float,
            c: Int,
            on: Float,
        ): Float {
            // The quieter of the two neighbouring bands stands for the background:
            // a card edge has a calm side even when the card itself is busy, while
            // a line drawn through the print has texture on both sides.
            val e = evidence
            val w = w
            val h = h
            var near = 0f
            var far = 0f
            for (o in OFF_BAND) {
                val xi = (x + nx * o + 0.5f).toInt()
                val yi = (y + ny * o + 0.5f).toInt()
                val v = if (xi < 0 || yi < 0 || xi >= w || yi >= h) 0f else e[2 * (yi * w + xi) + c]
                if (o < 0) near += v else far += v
            }
            val off = minOf(near, far) * 2f / OFF_BAND.size
            return on / (on + off + 1e-3f)
        }

        /** Coarse mean edge quality over the four sides, for ranking before the full evaluation. */
        fun quick(quad: List<Point>): Float {
            var total = 0f
            for (k in 0 until 4) {
                val a = quad[k]
                val b = quad[(k + 1) % 4]
                val dx = b.x - a.x
                val dy = b.y - a.y
                val len = hypot(dx, dy)
                if (len < 8f) return 0f
                val nx = -dy / len
                val ny = dx / len
                val c = if (abs(nx) >= abs(ny)) 0 else 1
                var sum = 0f
                for (s in 1..5) {
                    val t = s / 6f
                    val px = a.x + dx * t
                    val py = a.y + dy * t
                    val on = peakCoarse(px, py, nx, ny, c)
                    sum += (on / (on + midT)) * isolationFactor(px, py, nx, ny, c, on)
                }
                total += sum / 5f
            }
            return total / 4f
        }

        private val rawBuf = FloatArray(128)

        fun side(
            a: Point,
            b: Point,
        ): SideScore {
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy)
            if (len < 8f) return SideScore(0f, 0f, 1f)
            val nx = -dy / len
            val ny = dx / len
            val c = if (abs(nx) >= abs(ny)) 0 else 1

            var samples = 0
            var supported = 0
            var sum = 0f
            val buf = rawBuf
            var t = 0.07f
            while (t < 0.93f) {
                val px = a.x + dx * t
                val py = a.y + dy * t
                val rawOn = peakAligned(px, py, nx, ny)
                val q = (rawOn / (rawOn + midT)) * isolationFactor(px, py, nx, ny, c, rawOn)
                sum += q
                if (q >= 0.30f) supported++
                if (samples < buf.size) buf[samples] = rawOn
                samples++
                t += 3f / len
            }
            if (samples == 0) return SideScore(0f, 0f, 1f)

            val bufCount = minOf(samples, buf.size)
            buf.sort(0, bufCount)
            val typicalRaw = buf[((bufCount - 1) * 0.5f).toInt()]

            // A card edge ends at its corners. If the same edge continues past
            // an end, the corner sits in the middle of a longer background edge.
            var continuing = 0
            var probes = 0
            val extThresh = maxOf(0.40f * typicalRaw, midT * 0.60f)
            for (k in EXT_PROBES) {
                for (beyondEnd in 0..1) {
                    val ex = if (beyondEnd == 1) b.x + dx * k else a.x - dx * k
                    val ey = if (beyondEnd == 1) b.y + dy * k else a.y - dy * k
                    if (ex < 1f || ex >= w - 1f || ey < 1f || ey >= h - 1f) continue
                    val e = peakAligned(ex, ey, nx, ny)
                    probes++
                    if (e >= extThresh) continuing++
                }
            }
            val extension = if (probes > 0) continuing.toFloat() / probes else 0f
            val discount = 1f - 0.72f * extension
            return SideScore(supported.toFloat() / samples * discount, sum / samples * discount, extension)
        }

        fun evaluate(
            quad: List<Point>,
            virtualSide: Int = -1,
        ): QuadEval {
            val sides =
                (0 until 4).map { k ->
                    if (k == virtualSide) SideScore(VIRTUAL_SUPPORT, VIRTUAL_SUPPORT, 0f) else side(quad[k], quad[(k + 1) % 4])
                }
            val minS = sides.minOf { it.score }
            val meanS = sides.sumOf { it.score.toDouble() }.toFloat() / sides.size
            var score = 0f
            if (meanS >= 0.28f && minS >= 0.10f) {
                // Small boxes printed on a card (logos, labels) look like cards
                // themselves; only quads below a modest area are discounted, larger
                // backgrounds such as a plank or a sheet of paper get no bonus.
                val areaFrac = quadArea(quad) / (w * h).toFloat()
                val sizeF = minOf(1f, sqrt(areaFrac / 0.08f))
                val ratioErr = ln(quadRatio(quad) / CARD_RATIO) / 0.35f
                val ratioPrior = exp(-(ratioErr * ratioErr))

                // Penalize strong trapezoidal skew (> ~4 deg) to suppress diverging background lines.
                val skew02 = parallelMismatch(quad[0], quad[1], quad[3], quad[2])
                val skew13 = parallelMismatch(quad[1], quad[2], quad[0], quad[3])
                val excessSkew = maxOf(0f, maxOf(skew02, skew13) - 0.07f)
                val parallelPrior = 1f / (1f + (excessSkew / 0.14f) * (excessSkew / 0.14f))

                score = meanS * (0.35f + 0.6f * minS) * sizeF * (0.7f + 0.3f * ratioPrior) * parallelPrior
            }
            return QuadEval(quad, sides, virtualSide, score)
        }
    }

    /** Sine of the angle between two same-sense segments (a->b and c->d). */
    private fun parallelMismatch(
        a: Point,
        b: Point,
        c: Point,
        d: Point,
    ): Float {
        val ax = b.x - a.x
        val ay = b.y - a.y
        val cx = d.x - c.x
        val cy = d.y - c.y
        val denom = hypot(ax, ay) * hypot(cx, cy)
        if (denom < 1e-3f) return 1f
        return abs(ax * cy - ay * cx) / denom
    }

    private fun findBestQuad(
        lines: List<HoughLine>,
        evidence: FloatArray,
        mag: FloatArray,
        nms: FloatArray,
        ux: FloatArray,
        uy: FloatArray,
        voteThresh: Float,
        w: Int,
        h: Int,
    ): FloatArray? {
        val minDim = minOf(w, h).toFloat()
        val imgArea = (w * h).toFloat()
        val pi = PI.toFloat()
        val evaluator = Evaluator(evidence, mag, ux, uy, voteThresh, w, h)

        // Deduplicated on a 2 px grid; the key packs the four grid corners.
        val seen = LongHashSet(4096)

        fun isNewPlausible(quad: List<Point>): Boolean {
            if (!isConvexAndWellFormed(quad)) return false
            val areaFrac = quadArea(quad) / imgArea
            if (areaFrac < 0.06f || areaFrac > 0.95f) return false
            val ratioSq = quadRatioSq(quad)
            if (ratioSq < 1.25f * 1.25f || ratioSq > 2.15f * 2.15f) return false
            var key = 0L
            for (p in quad) key = key * 0x10001L + ((p.x / 2f).toInt() shl 8) + (p.y / 2f).toInt()
            return seen.add(key)
        }

        // 1. Two pairs of roughly parallel lines crossing at a card-like angle.
        val pairs = mutableListOf<Pair<HoughLine, HoughLine>>()
        for (i in lines.indices) {
            for (j in i + 1 until lines.size) {
                val a = lines[i]
                val b = lines[j]
                if (angleDiff(a.theta, b.theta) > 16f * pi / 180f) continue
                val signedSep = if (abs(a.theta - b.theta) > pi / 2f) abs(a.rho + b.rho) else abs(a.rho - b.rho)
                if (signedSep >= minDim * 0.16f) pairs.add(a to b)
            }
        }
        // The strongest pairs are combined, with seats per orientation: texture
        // such as wood grain produces far more strong pairs in one direction
        // than a card side ever can.
        val combined =
            if (pairs.size > MAX_PAIRS) {
                val perClass = IntArray(3)
                val picked = ArrayList<Pair<HoughLine, HoughLine>>(MAX_PAIRS)
                for (pair in pairs.sortedByDescending { it.first.score + it.second.score }) {
                    val mean = meanAngle(pair.first.theta, pair.second.theta)
                    val deg = mean * 180f / pi
                    val c =
                        when {
                            deg < 35f || deg > 145f -> 0
                            deg in 55f..125f -> 1
                            else -> 2
                        }
                    if (perClass[c] < MAX_PAIRS / 3) {
                        perClass[c]++
                        picked.add(pair)
                    }
                }
                picked
            } else {
                pairs
            }

        val pairCandidates = ArrayList<List<Point>>(1024)
        for (i in combined.indices) {
            val (a1, a2) = combined[i]
            val meanA = meanAngle(a1.theta, a2.theta)
            for (j in i + 1 until combined.size) {
                val (b1, b2) = combined[j]
                if (angleDiff(meanA, meanAngle(b1.theta, b2.theta)) < 56f * pi / 180f) continue
                val p0 = intersect(a1, b1) ?: continue
                val p1 = intersect(a1, b2) ?: continue
                val p2 = intersect(a2, b2) ?: continue
                val p3 = intersect(a2, b1) ?: continue
                val corners = listOf(p0, p1, p2, p3)
                if (!insideFrame(corners, w, h, minDim)) continue
                val quad = orderCorners(corners) ?: continue
                if (isNewPlausible(quad)) pairCandidates.add(quad)
            }
        }

        fun evaluateBatch(batch: List<List<Point>>): QuadEval? {
            if (batch.isEmpty()) return null
            val ranked =
                batch
                    .map { it to evaluator.quick(it) }
                    .filter { it.second > 0.05f }
                    .sortedByDescending { it.second }
            debugLog?.invoke("plausible=${batch.size} ranked=${minOf(ranked.size, MAX_FULL_EVALUATIONS)}")

            var best: QuadEval? = null
            for ((quad, _) in ranked.take(MAX_FULL_EVALUATIONS)) {
                val eval = evaluator.evaluate(quad)
                if (debugLog != null && eval.score > 0.35f) {
                    debugLog?.invoke(
                        "cand %.3f ratio=%.2f sides=%s ext=%s ".format(
                            eval.score,
                            quadRatio(quad),
                            eval.sides.joinToString { "%.2f".format(it.score) },
                            eval.sides.joinToString { "%.2f".format(it.extension) },
                        ) + quad.joinToString { "(%.0f,%.0f)".format(it.x, it.y) },
                    )
                }
                if (eval.score > 0f && (best == null || eval.score > best.score)) best = eval

                // A card side can vanish against an equally colored background.
                // When the other three sides are solid, place it by the card aspect ratio.
                val weak = eval.sides.indices.filter { eval.sides[it].score < 0.32f }
                if (weak.size == 1 && eval.sides.withIndex().all { it.index == weak[0] || it.value.support >= 0.55f }) {
                    val completed = completeSide(quad, weak[0]) ?: continue
                    if (!isConvexAndWellFormed(completed) || quadArea(completed) / imgArea > 0.95f) continue
                    val ratio2 = quadRatio(completed)
                    if (ratio2 < 1.38f || ratio2 > 1.82f) continue
                    val eval2 = evaluator.evaluate(completed, weak[0])
                    if (eval2.score > 0f && (best == null || eval2.score > best.score)) best = eval2
                }
            }
            return best
        }

        var best = evaluateBatch(pairCandidates)

        // 2. Sparse projection search: runs only when line pairs did not already find a
        //    confident card, and evaluates only the newly generated candidates.
        if (best == null || best.score < CONFIDENT_SCORE) {
            val active = collectActivePixels(evidence, voteThresh * 0.6f, w, h)
            val projCandidates = ArrayList<List<Point>>(1024)
            for (deg in -18..18 step 3) {
                projectionCandidates(deg, w, h, minDim, active) { quad ->
                    if (isNewPlausible(quad)) projCandidates.add(quad)
                }
            }
            val extended = evaluateBatch(projCandidates)
            if (extended != null && (best == null || extended.score > best.score)) best = extended
        }

        debugLog?.invoke(
            "midT=%.0f candidates=%d best=%s".format(
                evaluator.midT,
                pairCandidates.size,
                best?.let {
                    "%.3f sides=%s virtual=%d".format(it.score, it.sides.joinToString { "%.2f".format(it.score) }, it.virtualSide)
                },
            ),
        )

        val winner = best?.quad ?: return null
        val refined = refineQuad(winner, best.virtualSide, mag, nms, ux, uy, voteThresh, w, h)
        val finalQuad =
            if (refined != null) {
                val evalR = evaluator.evaluate(refined, best.virtualSide)
                if (evalR.score >= best.score * 0.90f) refined else winner
            } else {
                winner
            }
        return floatArrayOf(
            finalQuad[0].x / w,
            finalQuad[0].y / h,
            finalQuad[1].x / w,
            finalQuad[1].y / h,
            finalQuad[2].x / w,
            finalQuad[2].y / h,
            finalQuad[3].x / w,
            finalQuad[3].y / h,
        )
    }

    /** Rejects quads reaching outside the frame; a small overshoot is tolerated. */
    private fun insideFrame(
        quad: List<Point>,
        w: Int,
        h: Int,
        minDim: Float,
    ): Boolean {
        val margin = minDim * 0.03f
        for (p in quad) {
            if (p.x < -margin || p.x > w + margin || p.y < -margin || p.y > h + margin) return false
        }
        return true
    }

    /** Packed sparse edge pixels (cx-relative x, y, ev, eh) to speed up rotated projections. */
    private fun collectActivePixels(
        evidence: FloatArray,
        minEvidence: Float,
        w: Int,
        h: Int,
    ): FloatArray {
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        val buf = FloatArray((w * h) * 4)
        var count = 0
        for (y in 0 until h) {
            val row = y * w
            val ry = y - cy
            for (x in 0 until w) {
                val e = 2 * (row + x)
                val ev = evidence[e]
                val eh = evidence[e + 1]
                if (ev + eh > minEvidence) {
                    buf[count++] = x - cx
                    buf[count++] = ry
                    buf[count++] = ev
                    buf[count++] = eh
                }
            }
        }
        return buf.copyOf(count)
    }

    /** Sums vertical-edge and horizontal-edge evidence in a frame rotated by [deg]. */
    private fun projectionCandidates(
        deg: Int,
        w: Int,
        h: Int,
        minDim: Float,
        active: FloatArray,
        out: (List<Point>) -> Unit,
    ) {
        val t = deg * PI / 180.0
        val c = cos(t).toFloat()
        val s = sin(t).toFloat()
        val cx = (w - 1) / 2f
        val cy = (h - 1) / 2f
        val pu = FloatArray(2 * w + 1)
        val qv = FloatArray(2 * h + 1)
        val uLimit = pu.size - 1
        val vLimit = qv.size - 1

        var k = 0
        while (k < active.size) {
            val rx = active[k]
            val ry = active[k + 1]
            val ui = (rx * c + ry * s + w + 0.5f).toInt()
            val vi = (-rx * s + ry * c + h + 0.5f).toInt()
            if (ui in 0..uLimit) pu[ui] += active[k + 2]
            if (vi in 0..vLimit) qv[vi] += active[k + 3]
            k += 4
        }

        val us = projectionPeaks(pu, w, 8)
        val vs = projectionPeaks(qv, h, 8)
        for (i1 in us.indices) {
            for (i2 in i1 + 1 until us.size) {
                val width = abs(us[i2] - us[i1])
                if (width < 0.2f * w) continue
                val uMin = minOf(us[i1], us[i2]).toFloat()
                val uMax = maxOf(us[i1], us[i2]).toFloat()
                for (j1 in vs.indices) {
                    for (j2 in j1 + 1 until vs.size) {
                        val height = abs(vs[j2] - vs[j1])
                        if (height < 0.2f * h) continue
                        val ratio = width.toFloat() / height
                        if (ratio < 1.3f || ratio > 1.95f) continue
                        val vMin = minOf(vs[j1], vs[j2]).toFloat()
                        val vMax = maxOf(vs[j1], vs[j2]).toFloat()
                        val quad =
                            listOf(
                                Point(uMin, vMin),
                                Point(uMax, vMin),
                                Point(uMax, vMax),
                                Point(uMin, vMax),
                            ).map { (u, v) ->
                                val uu = u - w
                                val vv = v - h
                                Point(cx + uu * c - vv * s, cy + uu * s + vv * c)
                            }
                        if (insideFrame(quad, w, h, minDim)) out(quad)
                    }
                }
            }
        }
    }

    /** Local maxima of a projection profile, separated by at least 6 px, strongest first. */
    private fun projectionPeaks(
        profile: FloatArray,
        size: Int,
        maxCount: Int,
    ): IntArray {
        val minSep = 6
        val start = (size - size / 2).coerceAtLeast(1)
        val end = (size + size / 2).coerceAtMost(profile.size - 2)
        val picked = IntArray(maxCount)
        var pickedCount = 0

        while (pickedCount < maxCount) {
            var bestIdx = -1
            var bestVal = 0f
            for (idx in start..end) {
                val v = profile[idx]
                if (v <= bestVal) continue
                if (v < profile[idx - 1] || v < profile[idx + 1]) continue
                var tooClose = false
                for (p in 0 until pickedCount) {
                    if (abs(picked[p] - idx) < minSep) {
                        tooClose = true
                        break
                    }
                }
                if (!tooClose) {
                    bestVal = v
                    bestIdx = idx
                }
            }
            if (bestIdx < 0) break
            picked[pickedCount++] = bestIdx
        }
        return picked.copyOf(pickedCount)
    }

    /**
     * Moves side [k] of [quad] so that it sits at the card aspect ratio from the
     * opposite side, keeping the perpendicular distance of the adjacent sides.
     */
    private fun completeSide(
        quad: List<Point>,
        k: Int,
    ): List<Point>? {
        val o1 = quad[(k + 2) % 4]
        val o2 = quad[(k + 3) % 4]
        val midO = Point((o1.x + o2.x) / 2f, (o1.y + o2.y) / 2f)
        val kNext = (k + 1) % 4
        val midW = Point((quad[k].x + quad[kNext].x) / 2f, (quad[k].y + quad[kNext].y) / 2f)
        var dx = midW.x - midO.x
        var dy = midW.y - midO.y
        val dist = hypot(dx, dy)
        if (dist < 8f) return null
        dx /= dist
        dy /= dist
        val adjacent = (dist2(quad[k], quad[(k + 3) % 4]) + dist2(quad[kNext], o1)) / 2f
        val targetLen = if (k % 2 == 0) adjacent * CARD_RATIO else adjacent / CARD_RATIO
        val oppositeLen = dist2(o1, o2)
        if (oppositeLen < 8f) return null
        val scale = targetLen / oppositeLen
        val midNew = Point(midO.x + dx * adjacent, midO.y + dy * adjacent)
        val r1 = Point(midNew.x + (o1.x - midO.x) * scale, midNew.y + (o1.y - midO.y) * scale)
        val r2 = Point(midNew.x + (o2.x - midO.x) * scale, midNew.y + (o2.y - midO.y) * scale)
        // Corner k+1 neighbors the opposite corner o1, corner k neighbors o2.
        val result = quad.toMutableList()
        result[kNext] = r1
        result[k] = r2
        return result
    }

    private fun dist2(
        a: Point,
        b: Point,
    ): Float = hypot(a.x - b.x, a.y - b.y)

    /** Refines visible edges via IRLS 2D PCA on sub-pixel interpolated NMS ridge peaks. */
    private fun refineQuad(
        q: List<Point>,
        virtualSide: Int,
        mag: FloatArray,
        nms: FloatArray,
        ux: FloatArray,
        uy: FloatArray,
        voteThresh: Float,
        w: Int,
        h: Int,
    ): List<Point>? {
        val refineFloor = maxOf(10f, voteThresh * 0.30f)
        val refinedLines =
            List(4) { k ->
                val a = q[k]
                val b = q[(k + 1) % 4]
                if (k == virtualSide) {
                    val dx = b.x - a.x
                    val dy = b.y - a.y
                    val len = hypot(dx, dy).coerceAtLeast(1e-4f)
                    val nx = -dy / len
                    val ny = dx / len
                    Line2D(nx, ny, nx * a.x + ny * a.y)
                } else {
                    refineEdgeLine(a, b, mag, nms, ux, uy, refineFloor, w, h)
                }
            }
        val corners =
            List(4) { k ->
                intersect(refinedLines[(k + 3) % 4], refinedLines[k]) ?: return null
            }
        val minDim = minOf(w, h).toFloat()
        val margin = minDim * 0.03f
        if (corners.any { it.x < -margin || it.x > w + margin || it.y < -margin || it.y > h + margin }) return null
        val clamped = corners.map { Point(it.x.coerceIn(0f, w.toFloat()), it.y.coerceIn(0f, h.toFloat())) }
        if (!isConvexAndWellFormed(clamped)) return null
        val ratio = quadRatio(clamped)
        if (ratio < 1.15f || ratio > 2.35f) return null
        return clamped
    }

    private fun refineEdgeLine(
        a: Point,
        b: Point,
        mag: FloatArray,
        nms: FloatArray,
        ux: FloatArray,
        uy: FloatArray,
        refineFloor: Float,
        w: Int,
        h: Int,
    ): Line2D {
        val dx = b.x - a.x
        val dy = b.y - a.y
        val len = hypot(dx, dy)
        val fallbackNx = -dy / len
        val fallbackNy = dx / len
        val fallback = Line2D(fallbackNx, fallbackNy, fallbackNx * a.x + fallbackNy * a.y)
        if (len < 16f) return fallback

        // Gradient normal must align with the side normal within ~24 degrees.
        val minDot = 0.91f
        val pts = mutableListOf<WeightedPoint>()
        val steps = 40
        // Skip rounded corners near t = 0 and t = 1.
        for (s in 3 until steps - 2) {
            val t = s.toFloat() / steps
            val sx = a.x + dx * t
            val sy = a.y + dy * t
            var bestScore = 0f
            var bestMag = 0f
            var bestIx = 0
            var bestIy = 0
            var found = false
            for (d in -5..5) {
                val ix = (sx + fallbackNx * d).roundToInt()
                val iy = (sy + fallbackNy * d).roundToInt()
                if (ix !in 1 until w - 1 || iy !in 1 until h - 1) continue
                val idx = iy * w + ix
                val e = nms[idx]
                if (e <= refineFloor) continue
                if (abs(ux[idx] * fallbackNx + uy[idx] * fallbackNy) < minDot) continue
                // Slight proximity bias keeps internal graphics from pulling the border inward.
                val sDist = e * (1f - 0.06f * abs(d))
                if (sDist > bestScore) {
                    bestScore = sDist
                    bestMag = e
                    bestIx = ix
                    bestIy = iy
                    found = true
                }
            }
            if (found) {
                // Sub-pixel parabolic peak interpolation along the side normal.
                val mx = (bestIx - fallbackNx).roundToInt().coerceIn(0, w - 1)
                val my = (bestIy - fallbackNy).roundToInt().coerceIn(0, h - 1)
                val px = (bestIx + fallbackNx).roundToInt().coerceIn(0, w - 1)
                val py = (bestIy + fallbackNy).roundToInt().coerceIn(0, h - 1)
                val mMinus = mag[my * w + mx]
                val mPlus = mag[py * w + px]
                val denom = 2f * (mMinus - 2f * bestMag + mPlus)
                val shift = if (denom < -1e-3f) ((mMinus - mPlus) / denom).coerceIn(-0.5f, 0.5f) else 0f
                val subX = bestIx + 0.5f + shift * fallbackNx
                val subY = bestIy + 0.5f + shift * fallbackNy
                pts.add(WeightedPoint(subX, subY, sqrt(bestMag)))
            }
        }
        if (pts.size < 6) return fallback

        val initial = fitLinePca(pts) ?: return fallback
        val pass1 = pts.filter { p -> abs(initial.nx * p.x + initial.ny * p.y - initial.rho) <= 1.8f }
        val refined1 = if (pass1.size >= 6) fitLinePca(pass1) ?: initial else initial
        val pass2 = pts.filter { p -> abs(refined1.nx * p.x + refined1.ny * p.y - refined1.rho) <= 1.1f }
        return if (pass2.size >= 6) fitLinePca(pass2) ?: refined1 else refined1
    }

    private fun fitLinePca(pts: List<WeightedPoint>): Line2D? {
        var sumW = 0f
        var mx = 0f
        var my = 0f
        for (p in pts) {
            sumW += p.w
            mx += p.w * p.x
            my += p.w * p.y
        }
        if (sumW <= 1e-4f) return null
        mx /= sumW
        my /= sumW

        var sxx = 0f
        var syy = 0f
        var sxy = 0f
        for (p in pts) {
            val dx = p.x - mx
            val dy = p.y - my
            sxx += p.w * dx * dx
            syy += p.w * dy * dy
            sxy += p.w * dx * dy
        }
        val diff = sxx - syy
        val disc = hypot(diff, 2f * sxy)
        val tx: Float
        val ty: Float
        if (sxx >= syy) {
            tx = diff + disc
            ty = 2f * sxy
        } else {
            tx = 2f * sxy
            ty = -diff + disc
        }
        val norm = hypot(tx, ty)
        if (norm <= 1e-5f) return null
        val nx = -ty / norm
        val ny = tx / norm
        return Line2D(nx, ny, nx * mx + ny * my)
    }

    /** Squared long-to-short side ratio; cheap enough for the candidate filters. */
    private fun quadRatioSq(q: List<Point>): Float {
        var longest = 0f
        var shortest = Float.MAX_VALUE
        for (i in 0 until 4) {
            val dx = q[(i + 1) % 4].x - q[i].x
            val dy = q[(i + 1) % 4].y - q[i].y
            val len2 = dx * dx + dy * dy
            if (len2 > longest) longest = len2
            if (len2 < shortest) shortest = len2
        }
        return longest / maxOf(shortest, 1e-6f)
    }

    private fun quadRatio(q: List<Point>): Float {
        val pxQuad =
            floatArrayOf(
                q[0].x,
                q[0].y,
                q[1].x,
                q[1].y,
                q[2].x,
                q[2].y,
                q[3].x,
                q[3].y,
            )
        val (qw, qh) = Perspective.quadSize(pxQuad)
        return maxOf(qw, qh).toFloat() / minOf(qw, qh).coerceAtLeast(1)
    }

    private fun angleDiff(
        a: Float,
        b: Float,
    ): Float {
        val d = abs(a - b) % PI.toFloat()
        return minOf(d, PI.toFloat() - d)
    }

    private fun meanAngle(
        a: Float,
        b: Float,
    ): Float {
        val c = cos(2.0 * a) + cos(2.0 * b)
        val s = sin(2.0 * a) + sin(2.0 * b)
        var m = (0.5 * atan2(s, c)).toFloat()
        if (m < 0f) m += PI.toFloat()
        return m
    }

    private fun intersect(
        l1: HoughLine,
        l2: HoughLine,
    ): Point? {
        val det = l1.cosT * l2.sinT - l1.sinT * l2.cosT
        if (abs(det) < 1e-4f) return null
        val x = (l1.rho * l2.sinT - l1.sinT * l2.rho) / det
        val y = (l1.cosT * l2.rho - l1.rho * l2.cosT) / det
        return Point(x, y)
    }

    private fun intersect(
        l1: Line2D,
        l2: Line2D,
    ): Point? {
        val det = l1.nx * l2.ny - l1.ny * l2.nx
        if (abs(det) < 1e-4f) return null
        val x = (l1.rho * l2.ny - l1.ny * l2.rho) / det
        val y = (l1.nx * l2.rho - l1.rho * l2.nx) / det
        return Point(x, y)
    }

    /** Orders convex quad corners clockwise starting from the one nearest the image's top-left. */
    private fun orderCorners(pts: List<Point>): List<Point>? {
        var cx = 0f
        var cy = 0f
        for (p in pts) {
            cx += p.x
            cy += p.y
        }
        cx *= 0.25f
        cy *= 0.25f
        val sorted = pts.sortedBy { atan2(it.y - cy, it.x - cx) }
        val tlIdx = sorted.indices.minByOrNull { sorted[it].x + sorted[it].y } ?: return null
        return List(4) { i -> sorted[(tlIdx + i) % 4] }
    }

    private fun isConvexAndWellFormed(pts: List<Point>): Boolean {
        var sign = 0f
        for (i in 0 until 4) {
            val p0 = pts[i]
            val p1 = pts[(i + 1) % 4]
            val p2 = pts[(i + 2) % 4]
            val ax = p1.x - p0.x
            val ay = p1.y - p0.y
            val bx = p2.x - p1.x
            val by = p2.y - p1.y
            val lenA2 = ax * ax + ay * ay
            val lenB2 = bx * bx + by * by
            if (lenA2 < 256f || lenB2 < 256f) return false
            val cross = ax * by - ay * bx
            if (abs(cross) < 1e-3f) return false
            if (sign == 0f) {
                sign = cross
            } else if (sign * cross <= 0f) {
                return false
            }
            // Cosine of interior angle between edge -A and edge B must stay within [45°, 135°].
            val dot = ax * bx + ay * by
            if (dot * dot > 0.72f * 0.72f * lenA2 * lenB2) return false
        }
        return true
    }

    private fun quadArea(pts: List<Point>): Float {
        var sum = 0f
        for (i in 0 until 4) {
            val a = pts[i]
            val b = pts[(i + 1) % 4]
            sum += a.x * b.y - b.x * a.y
        }
        return abs(sum) * 0.5f
    }

    /** Open-addressing set of primitive longs; avoids boxing thousands of keys. */
    private class LongHashSet(
        initialCapacity: Int,
    ) {
        private var mask: Int
        private var keys: LongArray
        private var used = 0

        init {
            var cap = 8
            while (cap < initialCapacity * 2) cap = cap shl 1
            mask = cap - 1
            keys = LongArray(cap)
        }

        fun add(key: Long): Boolean {
            if (used * 2 >= keys.size) rehash()
            var i = mix(key) and mask
            while (true) {
                val k = keys[i]
                if (k == key) return false
                if (k == 0L) {
                    keys[i] = key
                    used++
                    return true
                }
                i = (i + 1) and mask
            }
        }

        private fun rehash() {
            val old = keys
            mask = (mask + 1) * 2 - 1
            keys = LongArray(mask + 1)
            used = 0
            for (k in old) if (k != 0L) add(k)
        }

        private fun mix(key: Long): Int {
            var h = key xor (key ushr 33)
            h *= -0xae502812aa7333L
            h = h xor (h ushr 33)
            return h.toInt()
        }
    }
}
