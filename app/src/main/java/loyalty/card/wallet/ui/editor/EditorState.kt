package loyalty.card.wallet.ui.editor

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import loyalty.card.wallet.data.Background
import loyalty.card.wallet.data.PhotoEdit
import loyalty.card.wallet.imaging.Perspective
import kotlin.math.abs

/**
 * Mutable editing session: the normalized perspective quad, background and
 * JPEG quality. Geometry is kept in normalized coordinates so rotation and
 * re-opening with a differently sized source are lossless. The quad is the
 * only frame the editor manipulates; recorded crop rectangles are folded
 * into it on load (see [foldCropIntoQuad]).
 */
class EditorState(
    initial: PhotoEdit,
) {
    /** TL, TR, BR, BL normalized to the source image. */
    var quad by mutableStateOf(initial.quad.takeIf { it.size == 8 }?.toFloatArray() ?: defaultQuad())
        private set

    var background by mutableStateOf(initial.background)
    var quality by mutableIntStateOf(DEFAULT_QUALITY)

    fun edit(): PhotoEdit = PhotoEdit(quad = quad.toList(), background = background)

    fun isDefault(): Boolean = quad.contentEquals(defaultQuad()) && background == Background()

    fun reset() {
        quad = defaultQuad()
        background = Background()
    }

    fun resetTo(targetQuad: FloatArray) {
        quad = targetQuad.copyOf()
        background = Background()
    }

    /** Moves a perspective corner; snaps to the image corners when close. */
    fun moveCorner(
        index: Int,
        x: Float,
        y: Float,
        snapDistance: Float,
    ) {
        val nx = x.coerceIn(0f, 1f)
        val ny = y.coerceIn(0f, 1f)
        val cornersX = floatArrayOf(0f, 1f, 1f, 0f)
        val cornersY = floatArrayOf(0f, 0f, 1f, 1f)
        val sx =
            if (abs(nx - cornersX[index]) < snapDistance) cornersX[index] else nx
        val sy =
            if (abs(ny - cornersY[index]) < snapDistance) cornersY[index] else ny
        quad =
            quad.copyOf().also {
                it[index * 2] = sx
                it[index * 2 + 1] = sy
            }
    }

    /**
     * Moves edge [index] (0 top, 1 right, 2 bottom, 3 left) so that its midpoint
     * follows the finger. Both of its corners translate by the same amount and
     * the whole edge stays clamped inside the image, like a rigid side.
     */
    fun moveEdge(
        index: Int,
        x: Float,
        y: Float,
    ) {
        val i0 = index
        val i1 = (index + 1) % 4
        val midX = (quad[i0 * 2] + quad[i1 * 2]) / 2f
        val midY = (quad[i0 * 2 + 1] + quad[i1 * 2 + 1]) / 2f
        val minX = quad[i0 * 2].coerceAtMost(quad[i1 * 2])
        val maxX = quad[i0 * 2].coerceAtLeast(quad[i1 * 2])
        val minY = quad[i0 * 2 + 1].coerceAtMost(quad[i1 * 2 + 1])
        val maxY = quad[i0 * 2 + 1].coerceAtLeast(quad[i1 * 2 + 1])
        val dx = (x - midX).coerceIn(-minX, 1f - maxX)
        val dy = (y - midY).coerceIn(-minY, 1f - maxY)
        quad =
            quad.copyOf().also {
                it[i0 * 2] += dx
                it[i0 * 2 + 1] += dy
                it[i1 * 2] += dx
                it[i1 * 2 + 1] += dy
            }
    }

    /** Corner [index] (0..3) or the midpoint of edge [index] - 4 (4..7), normalized. */
    fun guidePoint(index: Int): Offset =
        if (index < 4) {
            Offset(quad[index * 2], quad[index * 2 + 1])
        } else {
            val e = index - 4
            val i1 = (e + 1) % 4
            Offset((quad[e * 2] + quad[i1 * 2]) / 2f, (quad[e * 2 + 1] + quad[i1 * 2 + 1]) / 2f)
        }

    /** Rotates the quad together with a 90 degree rotation of the source. */
    fun rotatedGeometry(clockwise: Boolean): FloatArray {
        val newQuad = FloatArray(8)
        for (i in 0 until 4) {
            if (clockwise) {
                val j = (i + 3) % 4
                newQuad[i * 2] = 1f - quad[j * 2 + 1]
                newQuad[i * 2 + 1] = quad[j * 2]
            } else {
                val j = (i + 1) % 4
                newQuad[i * 2] = quad[j * 2 + 1]
                newQuad[i * 2 + 1] = 1f - quad[j * 2]
            }
        }
        return newQuad
    }

    fun applyRotated(newQuad: FloatArray) {
        quad = newQuad
    }

    companion object {
        const val DEFAULT_QUALITY = 85

        fun defaultQuad(): FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)
    }
}

/** Rotates [src] by [degrees]; the caller owns the input's lifetime. */
fun rotateBitmap(
    src: Bitmap,
    degrees: Float,
): Bitmap {
    val m = Matrix().apply { postRotate(degrees) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}

/**
 * Folds a legacy crop rect — recorded against the perspective-corrected image —
 * back into the quad, so the single quad the editor manipulates reproduces the
 * exact stored look and the two never disagree again.
 */
fun foldCropIntoQuad(
    edit: PhotoEdit,
    width: Int,
    height: Int,
): PhotoEdit {
    if (edit.crop.size != 4) return edit.copy(crop = emptyList())
    val q: List<Float> = edit.quad.takeIf { it.size == 8 } ?: EditorState.defaultQuad().toList()
    val qPx = FloatArray(8) { i -> if (i % 2 == 0) q[i] * width else q[i] * height }
    val h = Perspective.homography(qPx) ?: return edit.copy(crop = emptyList())

    fun point(u: Float, v: Float): Pair<Float, Float> {
        // homography() normalizes h[8] to 1 and returns only eight coefficients.
        val w = h[6] * u + h[7] * v + 1.0
        return (((h[0] * u + h[1] * v + h[2]) / w / width).coerceIn(0.0, 1.0).toFloat()) to
            (((h[3] * u + h[4] * v + h[5]) / w / height).coerceIn(0.0, 1.0).toFloat())
    }
    val l = edit.crop[0]
    val t = edit.crop[1]
    val r = edit.crop[2]
    val b = edit.crop[3]
    val tl = point(l, t)
    val tr = point(r, t)
    val br = point(r, b)
    val bl = point(l, b)
    return edit.copy(
        quad = listOf(tl.first, tl.second, tr.first, tr.second, br.first, br.second, bl.first, bl.second),
        crop = emptyList(),
    )
}
