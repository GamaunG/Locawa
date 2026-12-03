package loyalty.card.wallet.barcode

import android.graphics.Bitmap
import android.graphics.Rect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import zxingcpp.BarcodeReader

data class ScannedCode(
    val content: String,
    val format: BarcodeFormat,
)

/** Decodes barcodes from still images with zxing-cpp. */
object BarcodeScanner {
    private val readFormats =
        setOf(
            BarcodeReader.Format.QR_CODE,
            BarcodeReader.Format.DATA_MATRIX,
            BarcodeReader.Format.AZTEC,
            BarcodeReader.Format.PDF_417,
            BarcodeReader.Format.COMPACT_PDF_417,
            BarcodeReader.Format.MICRO_PDF_417,
            BarcodeReader.Format.EAN_13,
            BarcodeReader.Format.EAN_8,
            BarcodeReader.Format.UPC_A,
            BarcodeReader.Format.UPC_E,
            BarcodeReader.Format.CODE_128,
            BarcodeReader.Format.CODE_39,
            BarcodeReader.Format.CODE_39_STD,
            BarcodeReader.Format.CODE_39_EXT,
            BarcodeReader.Format.CODE_93,
            BarcodeReader.Format.ITF,
            BarcodeReader.Format.CODABAR,
        )

    private val reader =
        BarcodeReader(
            BarcodeReader.Options(
                formats = readFormats,
                tryHarder = true,
                tryRotate = true,
                tryInvert = true,
                textMode = BarcodeReader.TextMode.PLAIN,
                maxNumberOfSymbols = 16,
            ),
        )

    private val mutex = Mutex()

    suspend fun scan(bitmap: Bitmap): List<ScannedCode> =
        withContext(Dispatchers.Default) {
            mutex.withLock {
                runCatching { reader.read(bitmap, Rect(), 0) }
                    .getOrDefault(emptyList())
                    .mapNotNull { r -> r.text?.let { ScannedCode(it, mapFormat(r.format)) } }
                    .distinct()
            }
        }

    private fun mapFormat(f: BarcodeReader.Format): BarcodeFormat =
        when (f) {
            BarcodeReader.Format.DATA_MATRIX -> BarcodeFormat.DATA_MATRIX
            BarcodeReader.Format.AZTEC -> BarcodeFormat.AZTEC
            BarcodeReader.Format.PDF_417, BarcodeReader.Format.COMPACT_PDF_417, BarcodeReader.Format.MICRO_PDF_417 -> BarcodeFormat.PDF_417
            BarcodeReader.Format.EAN_13 -> BarcodeFormat.EAN_13
            BarcodeReader.Format.EAN_8 -> BarcodeFormat.EAN_8
            BarcodeReader.Format.UPC_A -> BarcodeFormat.UPC_A
            BarcodeReader.Format.UPC_E -> BarcodeFormat.UPC_E
            BarcodeReader.Format.CODE_128 -> BarcodeFormat.CODE_128
            BarcodeReader.Format.CODE_39, BarcodeReader.Format.CODE_39_STD, BarcodeReader.Format.CODE_39_EXT -> BarcodeFormat.CODE_39
            BarcodeReader.Format.CODE_93 -> BarcodeFormat.CODE_93
            BarcodeReader.Format.ITF, BarcodeReader.Format.ITF_14 -> BarcodeFormat.ITF
            BarcodeReader.Format.CODABAR -> BarcodeFormat.CODABAR
            else -> BarcodeFormat.QR_CODE
        }
}
