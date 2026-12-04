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
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin loyalty card boundary detector using color gradients, oriented
 * Hough voting, geometric quad scoring, and sub-pixel edge refinement. Returns
 * a normalized quad [TL, TR, BR, BL] or null when no confident frame is found.
 */
object CardDetector {
    private const val MAX_DIM = 240
    private const val THETA_BINS = 90
    private const val RHO_STEP = 2f
    private const val MAX_PEAKS = 48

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

        val maxEdge = maxOf(src.width, src.height)
        val scaled =
            if (maxEdge > MAX_DIM) {
                val scale = MAX_DIM.toFloat() / maxEdge
                Bitmap.createScaledBitmap(
                    src,
                    (src.width * scale).roundToInt().coerceAtLeast(32),
                    (src.height * scale).roundToInt().coerceAtLeast(32),
                    true,
                )
            } else {
                src
            }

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
        smooth3x3(r, w, h)
        smooth3x3(g, w, h)
        smooth3x3(b, w, h)

        val mag = FloatArray(n)
        val theta = FloatArray(n)
        val dir = ByteArray(n)
        computeColorSobel(r, g, b, w, h, mag, theta, dir)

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
        val edgeThresh = maxOf(32f, p55 * 0.65f).coerceAtMost(64f)

        val edgeMap = FloatArray(n)
        for (i in 0 until n) {
            val v = nms[i]
            if (v > edgeThresh) edgeMap[i] = (v / edgeThresh).coerceAtMost(3.0f)
        }

        val lines = extractHoughLines(nms, theta, w, h, edgeThresh)
        if (lines.size < 4) return null

        return findBestQuad(lines, edgeMap, nms, theta, w, h)
    }

    /** Separable [1, 2, 1] / 4 blur to suppress fabric/surface grain. */
    private fun smooth3x3(
        ch: IntArray,
        w: Int,
        h: Int,
    ) {
        val tmp = IntArray(ch.size)
        for (y in 0 until h) {
            val row = y * w
            tmp[row] = ch[row]
            for (x in 1 until w - 1) {
                val i = row + x
                tmp[i] = (ch[i - 1] + 2 * ch[i] + ch[i + 1]) shr 2
            }
            tmp[row + w - 1] = ch[row + w - 1]
        }
        for (x in 0 until w) {
            ch[x] = tmp[x]
            for (y in 1 until h - 1) {
                val i = y * w + x
                ch[i] = (tmp[i - w] + 2 * tmp[i] + tmp[i + w]) shr 2
            }
            ch[(h - 1) * w + x] = tmp[(h - 1) * w + x]
        }
    }

    private fun computeColorSobel(
        r: IntArray,
        g: IntArray,
        b: IntArray,
        w: Int,
        h: Int,
        magOut: FloatArray,
        thetaOut: FloatArray,
        dirOut: ByteArray,
    ) {
        val pi = PI.toFloat()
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

                val sqR = gxR * gxR + gyR * gyR
                val sqG = gxG * gxG + gyG * gyG
                val sqB = gxB * gxB + gyB * gyB
                val totalSq = sqR + sqG + sqB
                if (totalSq == 0) continue

                magOut[i] = sqrt(totalSq.toFloat())
                val domGx: Int
                val domGy: Int
                if (sqR >= sqG && sqR >= sqB) {
                    domGx = gxR
                    domGy = gyR
                } else if (sqG >= sqB) {
                    domGx = gxG
                    domGy = gyG
                } else {
                    domGx = gxB
                    domGy = gyB
                }

                var t = atan2(domGy.toFloat(), domGx.toFloat())
                if (t < 0f) t += pi
                if (t >= pi) t -= pi
                thetaOut[i] = t

                // Quantize gradient normal into 4 directions (0, 45, 90, 135 deg) for NMS.
                val deg = t * (180f / pi)
                dirOut[i] =
                    when {
                        deg < 22.5f || deg >= 157.5f -> 0
                        deg < 67.5f -> 1
                        deg < 112.5f -> 2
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
        theta: FloatArray,
        w: Int,
        h: Int,
        edgeThresh: Float,
    ): List<HoughLine> {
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
                if (m <= edgeThresh) continue
                val wt = (m / edgeThresh).coerceAtMost(1.35f)
                val tCenter = ((theta[i] / PI.toFloat()) * THETA_BINS).roundToInt() % THETA_BINS
                for (dt in -1..1) {
                    val t = (tCenter + dt + THETA_BINS) % THETA_BINS
                    val rho = x * cosT[t] + y * sinT[t]
                    val rBin = ((rho + diag) / RHO_STEP).roundToInt().coerceIn(0, rhoBins - 1)
                    acc[t * rhoBins + rBin] += wt * (if (dt == 0) 1f else 0.5f)
                }
            }
        }

        val minVotes = minOf(w, h) * 0.13f
        val suppressed = acc.copyOf()
        val peaks = mutableListOf<HoughLine>()
        // Tight suppression keeps nearby outer borders distinct from parallel internal graphics.
        val tRadius = 2 // +/- 4 degrees
        val rRadius = 2 // +/- 4 px

        repeat(MAX_PEAKS) {
            var bestIdx = -1
            var bestScore = minVotes
            for (i in suppressed.indices) {
                if (suppressed[i] > bestScore) {
                    bestScore = suppressed[i]
                    bestIdx = i
                }
            }
            if (bestIdx < 0) return peaks
            val bestT = bestIdx / rhoBins
            val bestR = bestIdx % rhoBins
            val angle = (bestT * PI / THETA_BINS).toFloat()
            val rho = bestR * RHO_STEP - diag
            peaks.add(HoughLine(angle, cosT[bestT], sinT[bestT], rho, bestScore))

            // Suppress nearby bins, wrapping theta around PI with negated rho.
            for (dt in -tRadius..tRadius) {
                val rawT = bestT + dt
                val wrapped = rawT < 0 || rawT >= THETA_BINS
                val t = (rawT + THETA_BINS) % THETA_BINS
                val rCenter = if (wrapped) rhoBins - 1 - bestR else bestR
                val rStart = (rCenter - rRadius).coerceAtLeast(0)
                val rEnd = (rCenter + rRadius).coerceAtMost(rhoBins - 1)
                val base = t * rhoBins
                for (rBin in rStart..rEnd) suppressed[base + rBin] = 0f
            }
        }
        return peaks
    }

    private fun findBestQuad(
        lines: List<HoughLine>,
        edgeMap: FloatArray,
        nms: FloatArray,
        thetaMap: FloatArray,
        w: Int,
        h: Int,
    ): FloatArray? {
        val minDim = minOf(w, h).toFloat()
        val imgArea = (w * h).toFloat()
        val pi = PI.toFloat()

        val pairs = mutableListOf<Pair<HoughLine, HoughLine>>()
        for (i in lines.indices) {
            for (j in i + 1 until lines.size) {
                val a = lines[i]
                val b = lines[j]
                val diff = angleDiff(a.theta, b.theta)
                if (diff > 24f * pi / 180f) continue
                val signedSep =
                    if (abs(a.theta - b.theta) > pi / 2f) {
                        abs(a.rho + b.rho)
                    } else {
                        abs(a.rho - b.rho)
                    }
                if (signedSep >= minDim * 0.16f) pairs.add(a to b)
            }
        }

        var bestScore = 0f
        var bestClamped: List<Point>? = null

        for (i in pairs.indices) {
            val (a1, a2) = pairs[i]
            val meanA = meanAngle(a1.theta, a2.theta)
            for (j in i + 1 until pairs.size) {
                val (b1, b2) = pairs[j]
                val meanB = meanAngle(b1.theta, b2.theta)
                val crossAngle = angleDiff(meanA, meanB)
                if (crossAngle < 52f * pi / 180f) continue

                val corners =
                    listOfNotNull(
                        intersect(a1, b1),
                        intersect(a1, b2),
                        intersect(a2, b2),
                        intersect(a2, b1),
                    )
                if (corners.size != 4) continue

                val ordered = orderCorners(corners) ?: continue
                val margin = minDim * 0.03f
                if (ordered.any { it.x < -margin || it.x > w + margin || it.y < -margin || it.y > h + margin }) continue
                val clamped = ordered.map { Point(it.x.coerceIn(0f, w.toFloat()), it.y.coerceIn(0f, h.toFloat())) }

                if (!isConvexAndWellFormed(clamped)) continue
                val area = quadArea(clamped)
                val areaFrac = area / imgArea
                if (areaFrac < 0.08f || areaFrac > 0.92f) continue

                val ratio = quadRatio(clamped)
                if (ratio < 1.15f || ratio > 2.35f) continue

                val score = scoreQuad(clamped, areaFrac, ratio, edgeMap, nms, thetaMap, w, h)
                if (score > bestScore) {
                    bestScore = score
                    bestClamped = clamped
                }
            }
        }

        val winner = bestClamped ?: return null
        val finalQuad = refineQuad(winner, edgeMap, thetaMap, w, h) ?: winner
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

    /** Refines the 4 edges via weighted 2D PCA on aligned NMS ridge peaks to remove Hough quantization drift. */
    private fun refineQuad(
        q: List<Point>,
        edgeMap: FloatArray,
        thetaMap: FloatArray,
        w: Int,
        h: Int,
    ): List<Point>? {
        val refinedLines =
            List(4) { k ->
                refineEdgeLine(q[k], q[(k + 1) % 4], edgeMap, thetaMap, w, h)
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
        edgeMap: FloatArray,
        thetaMap: FloatArray,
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

        val pi = PI.toFloat()
        val alignTol = 20f * pi / 180f
        var lineNormalAngle = atan2(fallbackNy, fallbackNx)
        if (lineNormalAngle < 0f) lineNormalAngle += pi
        if (lineNormalAngle >= pi) lineNormalAngle -= pi

        val pts = mutableListOf<WeightedPoint>()
        val steps = 32
        for (s in 2 until steps - 1) {
            val t = s.toFloat() / steps
            val sx = a.x + dx * t
            val sy = a.y + dy * t
            var bestE = 0.25f
            var bestX = 0f
            var bestY = 0f
            var found = false
            for (d in -4..4) {
                val ix = (sx + fallbackNx * d).roundToInt()
                val iy = (sy + fallbackNy * d).roundToInt()
                if (ix !in 1 until w - 1 || iy !in 1 until h - 1) continue
                val idx = iy * w + ix
                val e = edgeMap[idx]
                if (e > bestE && angleDiff(thetaMap[idx], lineNormalAngle) <= alignTol) {
                    bestE = e
                    bestX = ix + 0.5f
                    bestY = iy + 0.5f
                    found = true
                }
            }
            if (found) pts.add(WeightedPoint(bestX, bestY, bestE))
        }
        if (pts.size < 6) return fallback

        val initial = fitLinePca(pts) ?: return fallback
        val inliers = pts.filter { p -> abs(initial.nx * p.x + initial.ny * p.y - initial.rho) <= 1.8f }
        return if (inliers.size >= 6) fitLinePca(inliers) ?: initial else initial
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

    private fun scoreQuad(
        q: List<Point>,
        areaFrac: Float,
        ratio: Float,
        edgeMap: FloatArray,
        nms: FloatArray,
        thetaMap: FloatArray,
        w: Int,
        h: Int,
    ): Float {
        val supports = FloatArray(4)
        val sideScores = FloatArray(4)
        val pi = PI.toFloat()
        val alignTol = 20f * pi / 180f

        for (k in 0 until 4) {
            val a = q[k]
            val b = q[(k + 1) % 4]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy)
            if (len < 16f) return 0f
            val nx = -dy / len
            val ny = dx / len
            var lineNormalAngle = atan2(ny, nx)
            if (lineNormalAngle < 0f) lineNormalAngle += pi
            if (lineNormalAngle >= pi) lineNormalAngle -= pi

            var hits = 0
            var startHits = 0
            var endHits = 0
            var strengthSum = 0f
            val steps = 24
            for (s in 2 until steps - 1) {
                val t = s.toFloat() / steps
                val sx = a.x + dx * t
                val sy = a.y + dy * t
                var maxAligned = 0f
                var maxRaw = 0f
                for (d in -2..2) {
                    val ix = (sx + nx * d).roundToInt()
                    val iy = (sy + ny * d).roundToInt()
                    if (ix !in 1 until w - 1 || iy !in 1 until h - 1) continue
                    val idx = iy * w + ix
                    val e = edgeMap[idx]
                    if (e > 0f && angleDiff(thetaMap[idx], lineNormalAngle) <= alignTol) {
                        if (e > maxAligned) maxAligned = e
                        val raw = (nms[idx] / 180f).coerceAtMost(1.5f)
                        if (raw > maxRaw) maxRaw = raw
                    }
                }
                if (maxAligned > 0.30f) {
                    hits++
                    if (s <= 5) startHits++
                    if (s >= steps - 5) endHits++
                }
                strengthSum += maxRaw
            }
            val sampleCount = steps - 3
            val support = hits.toFloat() / sampleCount
            val meanStrength = (strengthSum / sampleCount).coerceAtMost(1f)
            supports[k] = support

            // Hybrid sheet+card frames miss corner ends and have edges extending past corners.
            val endFactor = (if (startHits == 0) 0.82f else 1f) * (if (endHits == 0) 0.82f else 1f)
            val beforeExt =
                extensionFraction(
                    a,
                    dx,
                    dy,
                    nx,
                    ny,
                    lineNormalAngle,
                    alignTol,
                    edgeMap,
                    thetaMap,
                    w,
                    h,
                    floatArrayOf(-0.20f, -0.13f, -0.07f),
                )
            val afterExt =
                extensionFraction(a, dx, dy, nx, ny, lineNormalAngle, alignTol, edgeMap, thetaMap, w, h, floatArrayOf(1.07f, 1.13f, 1.20f))
            val sideExt = maxOf(beforeExt, afterExt)
            sideScores[k] = (0.50f * support + 0.50f * meanStrength) * endFactor * (1f - 0.45f * sideExt)
        }

        val minSupport = supports.min()
        val meanSupport = supports.average().toFloat()
        if (minSupport < 0.28f || meanSupport < 0.50f) return 0f

        val edgeScore = sideScores.average().toFloat() * 0.55f + sideScores.min() * 0.45f
        val ratioError = ln(ratio / CARD_RATIO) / 0.42f
        val ratioScore = exp(-ratioError * ratioError)
        val areaWeight = areaFrac.pow(0.22f)
        return edgeScore * (0.4f + 0.6f * ratioScore) * areaWeight
    }

    private fun extensionFraction(
        origin: Point,
        dx: Float,
        dy: Float,
        nx: Float,
        ny: Float,
        lineNormalAngle: Float,
        alignTol: Float,
        edgeMap: FloatArray,
        thetaMap: FloatArray,
        w: Int,
        h: Int,
        ts: FloatArray,
    ): Float {
        var hits = 0
        var samples = 0
        for (t in ts) {
            val sx = origin.x + dx * t
            val sy = origin.y + dy * t
            if (sx < 1f || sx >= w - 1 || sy < 1f || sy >= h - 1) continue
            samples++
            for (d in -3..3) {
                val ix = (sx + nx * d).roundToInt()
                val iy = (sy + ny * d).roundToInt()
                if (ix !in 1 until w - 1 || iy !in 1 until h - 1) continue
                val idx = iy * w + ix
                if (edgeMap[idx] > 0.35f && angleDiff(thetaMap[idx], lineNormalAngle) <= alignTol) {
                    hits++
                    break
                }
            }
        }
        return if (samples > 0) hits.toFloat() / samples else 0f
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

    private fun orderCorners(pts: List<Point>): List<Point>? {
        val cx = pts.sumOf { it.x.toDouble() }.toFloat() / 4f
        val cy = pts.sumOf { it.y.toDouble() }.toFloat() / 4f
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
            val lenA = hypot(ax, ay)
            val lenB = hypot(bx, by)
            if (lenA < 16f || lenB < 16f) return false
            val cross = ax * by - ay * bx
            if (abs(cross) < 1e-3f) return false
            if (sign == 0f) {
                sign = cross
            } else if (sign * cross <= 0f) {
                return false
            }
            // Cosine of interior angle between edge -A and edge B must stay within [45°, 135°].
            val cosAngle = (-ax * bx - ay * by) / (lenA * lenB)
            if (abs(cosAngle) > 0.72f) return false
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
}
