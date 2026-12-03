package loyalty.card.wallet.imaging

import android.graphics.Bitmap
import java.io.File

/** Launcher shortcut icons derived from card photos. */
object AdaptiveIcon {
    /** Full-size adaptive icon layer: 108dp at the highest common density. */
    private const val LAYER = 432

    /**
     * Center-cropped square of [file] scaled to the adaptive icon layer size, or
     * null when the file cannot be decoded. Launchers mask the layer to a circle
     * or squircle themselves.
     */
    fun fromPhoto(file: File): Bitmap? {
        val src = BitmapIo.decodeScaled(file, LAYER) ?: return null
        val side = minOf(src.width, src.height)
        val left = (src.width - side) / 2
        val top = (src.height - side) / 2
        val square = Bitmap.createBitmap(src, left, top, side, side)
        if (square !== src) src.recycle()
        val out =
            if (side == LAYER) {
                square
            } else {
                Bitmap.createScaledBitmap(square, LAYER, LAYER, true).also { scaled ->
                    if (scaled !== square) square.recycle()
                }
            }
        return out
    }
}
