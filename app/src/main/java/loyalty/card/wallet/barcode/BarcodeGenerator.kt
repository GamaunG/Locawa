package loyalty.card.wallet.barcode

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object BarcodeGenerator {
    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private val writer = MultiFormatWriter()

    /** Renders [content] so that it fits a square of [sizePx]; 1D symbols are shorter. */
    fun render(
        content: String,
        format: BarcodeFormat,
        sizePx: Int,
    ): ImageBitmap {
        val width = sizePx.coerceAtLeast(32)
        val height = if (format.is2D) width else (width * 0.36f).toInt().coerceAtLeast(24)
        // AztecWriter parses ERROR_CORRECTION as an integer percent; the QR enum
        // value makes it throw, so the hint is QR-only.
        val hints =
            buildMap {
                put(EncodeHintType.MARGIN, 1)
                put(EncodeHintType.CHARACTER_SET, "UTF-8")
                if (format == BarcodeFormat.QR_CODE) put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M)
            }
        val matrix = writer.encode(content, format.zxing, width, height, hints)
        val w = matrix.width
        val h = matrix.height
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                pixels[row + x] = if (matrix.get(x, y)) BLACK else WHITE
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    suspend fun renderAsync(
        content: String,
        format: BarcodeFormat,
        sizePx: Int,
    ): ImageBitmap = withContext(Dispatchers.Default) { render(content, format, sizePx) }
}
