package loyalty.card.wallet.imaging

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import loyalty.card.wallet.data.Background
import loyalty.card.wallet.data.BackgroundType
import loyalty.card.wallet.data.BlurMethod
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.PhotoEdit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Turns an edited source photo into the final card-shaped image. */
object CardComposer {
    const val OUTPUT_WIDTH = 1920
    val OUTPUT_HEIGHT = (OUTPUT_WIDTH / CARD_RATIO).roundToInt()
    const val ORIGINAL_MAX_EDGE = 2048
    const val ORIGINAL_QUALITY = 85
    const val SCAN_MAX_EDGE = 1200
    const val PREVIEW_MAX_EDGE = 960
    const val AUTO_FILL_MAX_RATIO_DELTA = 1.10f

    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)

    /** True when the baked card already holds the full uncropped image without added background. */
    fun isRedundantOriginal(
        srcWidth: Int,
        srcHeight: Int,
        edit: PhotoEdit,
    ): Boolean {
        if (edit.crop.isNotEmpty()) return false
        if (edit.quad.isNotEmpty() && !isDefaultQuad(edit.quad)) return false
        if (edit.background.type != BackgroundType.AUTO) return false
        val cardRatio = srcWidth.coerceAtLeast(1).toFloat() / srcHeight.coerceAtLeast(1).toFloat()
        val targetRatio = OUTPUT_WIDTH.toFloat() / OUTPUT_HEIGHT.toFloat()
        val ratioDelta = maxOf(cardRatio / targetRatio, targetRatio / cardRatio)
        return ratioDelta <= AUTO_FILL_MAX_RATIO_DELTA
    }

    /** Perspective-corrects and crops [src] according to [edit]; result long edge is at most [maxEdge]. */
    fun correct(
        src: Bitmap,
        edit: PhotoEdit,
        maxEdge: Int,
    ): Bitmap {
        if (edit.quad.isEmpty() || isDefaultQuad(edit.quad)) {
            // Untouched perspective: a plain high-quality scale avoids a resampling pass.
            val edge = max(src.width, src.height)
            val base =
                if (edge > maxEdge) {
                    val scale = maxEdge.toFloat() / edge
                    Bitmap.createScaledBitmap(
                        src,
                        (src.width * scale).roundToInt().coerceAtLeast(8),
                        (src.height * scale).roundToInt().coerceAtLeast(8),
                        true,
                    )
                } else {
                    src
                }
            return cropOf(base, edit.crop, src)
        }
        val quad = pixelQuad(src, edit)
        val (qw, qh) = Perspective.quadSize(quad)
        val edge = max(qw, qh)
        val scale = if (edge > maxEdge) maxEdge.toFloat() / edge else 1f
        val outW = (qw * scale).roundToInt().coerceAtLeast(8)
        val outH = (qh * scale).roundToInt().coerceAtLeast(8)
        val warped = Perspective.warp(src, quad, outW, outH)
        val base = warped ?: Bitmap.createScaledBitmap(src, outW, outH, true)
        return cropOf(base, edit.crop, src)
    }

    /** [src] is the caller's bitmap; it is never recycled here even when it doubles as [base]. */
    private fun cropOf(
        base: Bitmap,
        crop: List<Float>,
        src: Bitmap,
    ): Bitmap {
        if (crop.size != 4) return base
        val l = (crop[0] * base.width).roundToInt().coerceIn(0, base.width - 1)
        val t = (crop[1] * base.height).roundToInt().coerceIn(0, base.height - 1)
        val r = (crop[2] * base.width).roundToInt().coerceIn(l + 1, base.width)
        val b = (crop[3] * base.height).roundToInt().coerceIn(t + 1, base.height)
        if (l == 0 && t == 0 && r == base.width && b == base.height) return base
        val cropped = Bitmap.createBitmap(base, l, t, r - l, b - t)
        if (cropped !== base && base !== src) base.recycle()
        return cropped
    }

    private fun pixelQuad(
        src: Bitmap,
        edit: PhotoEdit,
    ): FloatArray {
        val q = edit.quad
        if (q.size != 8) {
            return floatArrayOf(0f, 0f, src.width.toFloat(), 0f, src.width.toFloat(), src.height.toFloat(), 0f, src.height.toFloat())
        }
        return FloatArray(8) { i ->
            val limit = if (i % 2 == 0) src.width.toFloat() else src.height.toFloat()
            (q[i] * limit).coerceIn(0f, limit)
        }
    }

    private fun isDefaultQuad(q: List<Float>): Boolean {
        if (q.size != 8) return false
        val def = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
        for (i in 0 until 8) {
            if (abs(q[i] - def[i]) > 1e-4f) return false
        }
        return true
    }

    /** Draws [card] into an [outW] x [outH] canvas over [background]. */
    fun compose(
        card: Bitmap,
        background: Background,
        outW: Int = OUTPUT_WIDTH,
        outH: Int = OUTPUT_HEIGHT,
    ): Bitmap {
        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cardRatio = card.width.toFloat() / card.height.toFloat()
        val targetRatio = outW.toFloat() / outH.toFloat()
        val ratioDelta = maxOf(cardRatio / targetRatio, targetRatio / cardRatio)
        val dest =
            if (background.type == BackgroundType.AUTO && ratioDelta <= AUTO_FILL_MAX_RATIO_DELTA) {
                coverRect(card.width, card.height, outW, outH)
            } else {
                fitRect(card.width, card.height, outW, outH)
            }
        when (background.type) {
            BackgroundType.AUTO -> {
                if (ratioDelta > AUTO_FILL_MAX_RATIO_DELTA) {
                    drawEdgeStretch(canvas, card, dest, outW, outH, background.radius)
                }
            }
            BackgroundType.COLOR -> {
                canvas.drawColor(background.color.toInt())
            }
            BackgroundType.BLUR -> {
                when (background.method) {
                    BlurMethod.SCALED -> drawScaledBlur(canvas, card, outW, outH, background.radius)
                    BlurMethod.EDGE_STRETCH -> drawEdgeStretch(canvas, card, dest, outW, outH, background.radius)
                }
            }
        }
        canvas.drawBitmap(card, null, dest, paint)
        return out
    }

    private fun fitRect(
        cw: Int,
        ch: Int,
        outW: Int,
        outH: Int,
    ): RectF {
        val scale = minOf(outW.toFloat() / cw, outH.toFloat() / ch)
        val w = cw * scale
        val h = ch * scale
        val left = (outW - w) / 2f
        val top = (outH - h) / 2f
        return RectF(left, top, left + w, top + h)
    }

    private fun coverRect(
        cw: Int,
        ch: Int,
        outW: Int,
        outH: Int,
    ): RectF {
        val scale = maxOf(outW.toFloat() / cw, outH.toFloat() / ch)
        val w = cw * scale
        val h = ch * scale
        val left = (outW - w) / 2f
        val top = (outH - h) / 2f
        return RectF(left, top, left + w, top + h)
    }

    private fun drawScaledBlur(
        canvas: Canvas,
        card: Bitmap,
        outW: Int,
        outH: Int,
        radius: Int,
    ) {
        val sw = 24
        val sh = (24f * card.height / card.width).roundToInt().coerceAtLeast(1)
        // createScaledBitmap returns its input unchanged when the size already matches.
        val small = Bitmap.createScaledBitmap(card, sw, sh, true)
        val blurred = Blur.blur(small, radius)
        canvas.drawBitmap(blurred, null, coverRect(blurred.width, blurred.height, outW, outH), paint)
        if (small !== card) small.recycle()
        blurred.recycle()
    }

    private fun drawEdgeStretch(
        canvas: Canvas,
        card: Bitmap,
        fit: RectF,
        outW: Int,
        outH: Int,
        radius: Int,
    ) {
        canvas.drawColor(0xFF000000.toInt())
        if (fit.left > 0.5f) {
            val stripW = max(4, (card.width * 0.03f).roundToInt())
            val left = blurredStrip(Bitmap.createBitmap(card, 0, 0, stripW, card.height), 8, 160, radius)
            val right = blurredStrip(Bitmap.createBitmap(card, card.width - stripW, 0, stripW, card.height), 8, 160, radius)
            canvas.drawBitmap(left, null, RectF(0f, 0f, fit.left + 1f, outH.toFloat()), paint)
            canvas.drawBitmap(right, null, RectF(fit.right - 1f, 0f, outW.toFloat(), outH.toFloat()), paint)
            left.recycle()
            right.recycle()
        } else if (fit.top > 0.5f) {
            val stripH = max(4, (card.height * 0.03f).roundToInt())
            val top = blurredStrip(Bitmap.createBitmap(card, 0, 0, card.width, stripH), 160, 8, radius)
            val bottom = blurredStrip(Bitmap.createBitmap(card, 0, card.height - stripH, card.width, stripH), 160, 8, radius)
            canvas.drawBitmap(top, null, RectF(0f, 0f, outW.toFloat(), fit.top + 1f), paint)
            canvas.drawBitmap(bottom, null, RectF(0f, fit.bottom - 1f, outW.toFloat(), outH.toFloat()), paint)
            top.recycle()
            bottom.recycle()
        }
    }

    private fun blurredStrip(
        strip: Bitmap,
        w: Int,
        h: Int,
        radius: Int,
    ): Bitmap {
        val scaled = Bitmap.createScaledBitmap(strip, w, h, true)
        val blurred = Blur.blur(scaled, radius)
        if (scaled !== strip) scaled.recycle()
        strip.recycle()
        return blurred
    }

    /** Full pipeline used for previews and the final save. */
    fun render(
        src: Bitmap,
        edit: PhotoEdit,
        outW: Int,
        outH: Int,
        workMaxEdge: Int,
    ): Bitmap {
        val corrected = correct(src, edit, workMaxEdge)
        val result = compose(corrected, edit.background, outW, outH)
        if (corrected !== src && corrected !== result) corrected.recycle()
        return result
    }
}
