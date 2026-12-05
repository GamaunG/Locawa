package loyalty.card.wallet.imaging

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import java.io.File
import kotlin.math.roundToInt

/**
 * Crop parameters for an adaptive shortcut icon: [zoom] >= 1 relative to the
 * cover fit of the visible safe frame, and center offset normalized to the
 * visible safe frame size.
 */
data class IconCrop(
    val zoom: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
)

/** Launcher shortcut icons derived from card photos. */
object AdaptiveIcon {
    /** Full-size adaptive icon layer: 108dp at the highest common density. */
    private const val LAYER = 432

    /** Launchers mask the 108dp layer down to the center 72dp (2/3 of the canvas). */
    const val SAFE_FRAME_FRACTION = 72f / 108f
    const val MAX_ZOOM = 6f
    private const val SAFE_FRAME = LAYER * SAFE_FRAME_FRACTION

    /**
     * Renders [file] into a 432x432 adaptive icon layer using [crop], or null
     * when the file cannot be decoded. The outer 18dp bleed uses edge-clamped
     * pixels so the visible 72dp frame matches the dialog preview without gaps.
     */
    fun fromPhoto(
        file: File,
        crop: IconCrop = IconCrop(),
    ): Bitmap? {
        val zoom = crop.zoom.coerceIn(1f, MAX_ZOOM)
        val maxEdge = (720 * zoom).roundToInt().coerceIn(720, 2048)
        val src = BitmapIo.decodeScaled(file, maxEdge) ?: return null
        val baseScale = maxOf(SAFE_FRAME / src.width, SAFE_FRAME / src.height)
        val scale = baseScale * zoom
        val maxDx = ((src.width * scale - SAFE_FRAME) / 2f).coerceAtLeast(0f)
        val maxDy = ((src.height * scale - SAFE_FRAME) / 2f).coerceAtLeast(0f)
        val dx = (crop.offsetX * SAFE_FRAME).coerceIn(-maxDx, maxDx)
        val dy = (crop.offsetY * SAFE_FRAME).coerceIn(-maxDy, maxDy)

        val out = Bitmap.createBitmap(LAYER, LAYER, Bitmap.Config.ARGB_8888)
        val shader = BitmapShader(src, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.setLocalMatrix(
            Matrix().apply {
                postTranslate(-src.width / 2f, -src.height / 2f)
                postScale(scale, scale)
                postTranslate(LAYER / 2f + dx, LAYER / 2f + dy)
            },
        )
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { this.shader = shader }
        Canvas(out).drawRect(0f, 0f, LAYER.toFloat(), LAYER.toFloat(), paint)
        paint.shader = null
        src.recycle()
        return out
    }
}
