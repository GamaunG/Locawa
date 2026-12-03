package loyalty.card.wallet.ui.editor

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import loyalty.card.wallet.data.Background
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.PhotoEdit

/**
 * Mutable editing session: normalized perspective quad, crop rect, background and
 * JPEG quality. Geometry is kept in normalized coordinates so rotation and
 * re-opening with a differently sized source are lossless.
 */
class EditorState(
    initial: PhotoEdit,
) {
    /** TL, TR, BR, BL normalized to the source image. */
    var quad by mutableStateOf(initial.quad.takeIf { it.size == 8 }?.toFloatArray() ?: defaultQuad())
        private set

    /** left, top, right, bottom normalized to the perspective-corrected image. */
    var crop by mutableStateOf(initial.crop.takeIf { it.size == 4 }?.toFloatArray() ?: FloatArray(0))
        private set

    var background by mutableStateOf(initial.background)
    var quality by mutableIntStateOf(DEFAULT_QUALITY)
    var cropSnapped by mutableStateOf(false)
        private set

    fun edit(): PhotoEdit =
        PhotoEdit(
            quad = quad.toList(),
            crop = crop.toList(),
            background = background,
        )

    fun isDefault(): Boolean = quad.contentEquals(defaultQuad()) && crop.isEmpty() && background == Background()

    fun reset() {
        quad = defaultQuad()
        crop = FloatArray(0)
        background = Background()
        cropSnapped = false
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
            if (kotlin.math.abs(nx - cornersX[index]) < snapDistance) cornersX[index] else nx
        val sy =
            if (kotlin.math.abs(ny - cornersY[index]) < snapDistance) cornersY[index] else ny
        quad =
            quad.copyOf().also {
                it[index * 2] = sx
                it[index * 2 + 1] = sy
            }
    }

    /** Moves a crop corner with a soft snap to the card aspect ratio. */
    fun moveCropCorner(
        index: Int,
        x: Float,
        y: Float,
    ) {
        val c = if (crop.isEmpty()) fullCrop() else crop
        val l = c[0]
        val t = c[1]
        val r = c[2]
        val b = c[3]
        val nx = x.coerceIn(0.02f, 0.98f)
        val ny = y.coerceIn(0.02f, 0.98f)
        var left = l
        var top = t
        var right = r
        var bottom = b
        when (index) {
            0 -> {
                left = nx.coerceAtMost(right - 0.05f)
                top = ny.coerceAtMost(bottom - 0.05f)
            }
            1 -> {
                right = nx.coerceAtLeast(left + 0.05f)
                top = ny.coerceAtMost(bottom - 0.05f)
            }
            2 -> {
                right = nx.coerceAtLeast(left + 0.05f)
                bottom = ny.coerceAtLeast(top + 0.05f)
            }
            else -> {
                left = nx.coerceAtMost(right - 0.05f)
                bottom = ny.coerceAtLeast(top + 0.05f)
            }
        }
        val w = right - left
        val h = bottom - top
        val ratio = w / h
        val within = kotlin.math.abs(ratio - CARD_RATIO) / CARD_RATIO < CROP_SNAP_BAND
        cropSnapped = within
        if (within) {
            val targetH = w / CARD_RATIO
            val targetW = h * CARD_RATIO
            // Keep the dragged corner fixed and adjust the opposite edge along the smaller change.
            val useHeight = kotlin.math.abs(targetH - h) <= kotlin.math.abs(targetW - w)
            if (useHeight) {
                if (index == 0 || index == 1) top = bottom - targetH else bottom = top + targetH
            } else {
                if (index == 0 || index == 3) left = right - targetW else right = left + targetW
            }
        }
        crop = floatArrayOf(left.coerceIn(0f, 1f), top.coerceIn(0f, 1f), right.coerceIn(0f, 1f), bottom.coerceIn(0f, 1f))
    }

    /** Rotates the geometry together with a 90 degree clockwise rotation of the source. */
    fun rotatedGeometry(): Pair<FloatArray, FloatArray> {
        // Clockwise rotation: old TL becomes TR, and so on.
        val newQuad = FloatArray(8)
        for (i in 0 until 4) {
            val j = (i + 1) % 4
            newQuad[i * 2] = 1f - quad[j * 2 + 1]
            newQuad[i * 2 + 1] = quad[j * 2]
        }
        val newCrop =
            if (crop.isEmpty()) {
                FloatArray(0)
            } else {
                floatArrayOf(1f - crop[3], crop[0], 1f - crop[1], crop[2])
            }
        return newQuad to newCrop
    }

    fun applyRotated(
        newQuad: FloatArray,
        newCrop: FloatArray,
    ) {
        quad = newQuad
        crop = newCrop
    }

    companion object {
        const val DEFAULT_QUALITY = 85
        const val CROP_SNAP_BAND = 0.06f

        fun defaultQuad(): FloatArray = floatArrayOf(0f, 0f, 1f, 0f, 1f, 1f, 0f, 1f)

        /** Full crop rect used while the crop tool is active but no crop has been set. */
        fun fullCrop(): FloatArray = floatArrayOf(0f, 0f, 1f, 1f)
    }
}

/** Rotates [src] 90 degrees clockwise; the caller owns the input's lifetime. */
fun rotate90(src: Bitmap): Bitmap {
    val m = Matrix().apply { postRotate(90f) }
    return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
}
