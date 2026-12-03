package loyalty.card.wallet.barcode

import com.google.zxing.BarcodeFormat as ZxingFormat

/** Formats the app can both display and generate. */
enum class BarcodeFormat(
    val zxing: ZxingFormat,
    val is2D: Boolean,
) {
    QR_CODE(ZxingFormat.QR_CODE, true),
    DATA_MATRIX(ZxingFormat.DATA_MATRIX, true),
    AZTEC(ZxingFormat.AZTEC, true),
    PDF_417(ZxingFormat.PDF_417, true),
    EAN_13(ZxingFormat.EAN_13, false),
    EAN_8(ZxingFormat.EAN_8, false),
    UPC_A(ZxingFormat.UPC_A, false),
    UPC_E(ZxingFormat.UPC_E, false),
    CODE_128(ZxingFormat.CODE_128, false),
    CODE_39(ZxingFormat.CODE_39, false),
    CODE_93(ZxingFormat.CODE_93, false),
    ITF(ZxingFormat.ITF, false),
    CODABAR(ZxingFormat.CODABAR, false),
    ;

    companion object {
        fun fromName(name: String): BarcodeFormat? = entries.firstOrNull { it.name == name }
    }
}

/**
 * Formats offered when creating a code manually: the common symbologies loyalty
 * cards actually use. Rare ones stay scannable and stay valid for stored codes,
 * they are just not offered in the picker.
 */
val GENERATABLE_FORMATS: List<BarcodeFormat> =
    listOf(
        BarcodeFormat.QR_CODE,
        BarcodeFormat.DATA_MATRIX,
        BarcodeFormat.AZTEC,
        BarcodeFormat.PDF_417,
        BarcodeFormat.CODE_128,
        BarcodeFormat.CODE_39,
        BarcodeFormat.EAN_13,
        BarcodeFormat.EAN_8,
        BarcodeFormat.UPC_A,
        BarcodeFormat.ITF,
    )

/** Reason a value cannot be encoded in the chosen format. */
enum class CodeProblem {
    EMPTY,
    DIGITS_ONLY,
    LENGTH,
    EVEN_DIGITS,
    CHARSET,
}

object CodeValidator {
    private val CODE_39_EXTRA = setOf('-', '.', ' ', '$', '/', '+', '%')
    private val CODABAR_EXTRA = setOf('-', '$', ':', '/', '.', '+')

    /** Returns the content to store (possibly normalized, e.g. a computed check digit) and the problem, if any. */
    fun normalize(
        format: BarcodeFormat,
        raw: String,
    ): Pair<String, CodeProblem?> {
        val text = raw.trim()
        if (text.isEmpty()) return text to CodeProblem.EMPTY
        return when (format) {
            BarcodeFormat.QR_CODE, BarcodeFormat.DATA_MATRIX, BarcodeFormat.AZTEC, BarcodeFormat.PDF_417 -> {
                text to null
            }
            BarcodeFormat.CODE_128, BarcodeFormat.CODE_93 -> {
                if (text.any { it.code > 0xFF || it.code < 0x20 }) text to CodeProblem.CHARSET else text to null
            }
            BarcodeFormat.CODE_39 -> {
                val upper = text.uppercase()
                if (upper.any { it !in 'A'..'Z' && it !in '0'..'9' && it !in CODE_39_EXTRA }) {
                    text to CodeProblem.CHARSET
                } else {
                    upper to null
                }
            }
            BarcodeFormat.CODABAR -> {
                if (text.any { it !in '0'..'9' && it !in CODABAR_EXTRA }) {
                    text to CodeProblem.CHARSET
                } else {
                    val first = text.first()
                    val last = text.last()
                    if (first in 'A'..'D' && last in 'A'..'D' && text.length >= 3) text to null else "A${text}A" to null
                }
            }
            BarcodeFormat.ITF -> {
                if (text.any { it !in '0'..'9' }) return text to CodeProblem.DIGITS_ONLY
                if (text.length % 2 != 0) return text to CodeProblem.EVEN_DIGITS
                text to null
            }
            BarcodeFormat.EAN_13 -> {
                digitsWithCheck(text, 12, 13)
            }
            BarcodeFormat.EAN_8 -> {
                digitsWithCheck(text, 7, 8)
            }
            BarcodeFormat.UPC_A -> {
                digitsWithCheck(text, 11, 12)
            }
            BarcodeFormat.UPC_E -> {
                if (text.any { it !in '0'..'9' }) return text to CodeProblem.DIGITS_ONLY
                // The writer expands 6 digits itself and validates the check digit of 7/8 digit input.
                if (text.length !in 6..8) return text to CodeProblem.LENGTH
                text to null
            }
        }
    }

    private fun digitsWithCheck(
        text: String,
        bodyLen: Int,
        fullLen: Int,
    ): Pair<String, CodeProblem?> {
        if (text.any { it !in '0'..'9' }) return text to CodeProblem.DIGITS_ONLY
        return when (text.length) {
            bodyLen -> text + checkDigit(text) to null
            fullLen -> text to null
            else -> text to CodeProblem.LENGTH
        }
    }

    /** EAN/UPC modulus-10 check digit. */
    private fun checkDigit(body: String): Char {
        val sum = body.reversed().withIndex().sumOf { (i, c) -> (c - '0') * if (i % 2 == 0) 3 else 1 }
        return '0' + (10 - sum % 10) % 10
    }
}
