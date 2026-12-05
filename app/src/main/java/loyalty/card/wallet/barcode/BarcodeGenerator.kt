package loyalty.card.wallet.barcode

import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitArray
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

object BarcodeGenerator {
    const val CARD_SIZE_PX = 640
    private const val BLACK = 0xFF000000.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private val writer = MultiFormatWriter()

    private data class CacheKey(
        val content: String,
        val format: BarcodeFormat,
        val sizePx: Int,
    )

    private val cache =
        object : LruCache<CacheKey, ImageBitmap>(cacheSizeKb()) {
            override fun sizeOf(
                key: CacheKey,
                value: ImageBitmap,
            ): Int = (value.width * value.height * 4 / 1024).coerceAtLeast(1)
        }

    private val inFlight = HashMap<CacheKey, CompletableDeferred<ImageBitmap>>()

    private fun cacheSizeKb(): Int =
        (Runtime.getRuntime().maxMemory() / 1024L / 10L)
            .coerceIn(8 * 1024L, 32 * 1024L)
            .toInt()

    fun cached(
        content: String,
        format: BarcodeFormat,
        sizePx: Int,
    ): ImageBitmap? = cache.get(CacheKey(content, format, sizePx))

    /** Renders [content] so that it fits a square of [sizePx]; 1D symbols are shorter. */
    fun render(
        content: String,
        format: BarcodeFormat,
        sizePx: Int,
    ): ImageBitmap {
        val key = CacheKey(content, format, sizePx)
        cache.get(key)?.let { return it }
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
        val bitRow = BitArray(w)
        if (!format.is2D) {
            fillRow(matrix, 0, bitRow, pixels, 0, w)
            for (y in 1 until h) {
                System.arraycopy(pixels, 0, pixels, y * w, w)
            }
        } else {
            for (y in 0 until h) {
                fillRow(matrix, y, bitRow, pixels, y * w, w)
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap().also {
            cache.put(key, it)
        }
    }

    private fun fillRow(
        matrix: BitMatrix,
        y: Int,
        bitRow: BitArray,
        pixels: IntArray,
        rowOffset: Int,
        width: Int,
    ) {
        matrix.getRow(y, bitRow)
        val bits = bitRow.bitArray
        var x = 0
        var wordIdx = 0
        while (x < width) {
            val word = bits[wordIdx++]
            val end = minOf(x + 32, width)
            when (word) {
                0 -> {
                    pixels.fill(WHITE, rowOffset + x, rowOffset + end)
                }
                -1 -> {
                    pixels.fill(BLACK, rowOffset + x, rowOffset + end)
                }
                else -> {
                    var mask = 1
                    for (px in x until end) {
                        pixels[rowOffset + px] = if ((word and mask) != 0) BLACK else WHITE
                        mask = mask shl 1
                    }
                }
            }
            x = end
        }
    }

    suspend fun renderAsync(
        content: String,
        format: BarcodeFormat,
        sizePx: Int,
    ): ImageBitmap {
        cached(content, format, sizePx)?.let { return it }
        val key = CacheKey(content, format, sizePx)
        var created: CompletableDeferred<ImageBitmap>? = null
        val deferred =
            synchronized(inFlight) {
                cached(content, format, sizePx)?.let { return it }
                inFlight[key] ?: CompletableDeferred<ImageBitmap>().also {
                    inFlight[key] = it
                    created = it
                }
            }
        if (created == null) return deferred.await()
        return try {
            val bmp = withContext(Dispatchers.Default + NonCancellable) { render(content, format, sizePx) }
            created.complete(bmp)
            bmp
        } catch (t: Throwable) {
            created.completeExceptionally(t)
            throw t
        } finally {
            synchronized(inFlight) {
                if (inFlight[key] === created) inFlight.remove(key)
            }
        }
    }
}
