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
    CHECK_DIGIT,
}

/**
 * Mirrors the restrictions of the ZXing writers so that anything passing
 * [normalize] is guaranteed to render.
 */
object CodeValidator {
    private val CODE_39_EXTRA = setOf('-', '.', ' ', '$', '/', '+', '%')
    private val CODABAR_EXTRA = setOf('-', '$', ':', '/', '.', '+')
    private val CODABAR_GUARDS = setOf('A', 'B', 'C', 'D')
    private val CODABAR_ALT_GUARDS = setOf('T', 'N', '*', 'E')

    /** ZXing rejects 1D symbols longer than this. */
    private const val MAX_1D_LENGTH = 80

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
            BarcodeFormat.CODE_128 -> {
                // Code128Writer accepts printable ASCII (0x20..0x7E) up to 80 characters.
                when {
                    text.any { it.code >= 0x7F || it.code < 0x20 } -> text to CodeProblem.CHARSET
                    text.length > MAX_1D_LENGTH -> text to CodeProblem.LENGTH
                    else -> text to null
                }
            }
            BarcodeFormat.CODE_93 -> {
                if (text.any { it.code > 0x7F }) return text to CodeProblem.CHARSET
                // Lower case and punctuation are written as two-symbol escapes.
                val expanded =
                    text.sumOf {
                        if (it in '0'..'9' || it in 'A'..'Z' || it == ' ' || it == '$' || it == '%' || it == '+') 1 else 2
                    }
                if (expanded > MAX_1D_LENGTH) text to CodeProblem.LENGTH else text to null
            }
            BarcodeFormat.CODE_39 -> {
                val upper = text.uppercase()
                when {
                    upper.any { it !in 'A'..'Z' && it !in '0'..'9' && it !in CODE_39_EXTRA } -> text to CodeProblem.CHARSET
                    upper.length > MAX_1D_LENGTH -> text to CodeProblem.LENGTH
                    else -> upper to null
                }
            }
            BarcodeFormat.CODABAR -> {
                codabar(text)
            }
            BarcodeFormat.ITF -> {
                if (text.any { it !in '0'..'9' }) return text to CodeProblem.DIGITS_ONLY
                if (text.length % 2 != 0) return text to CodeProblem.EVEN_DIGITS
                if (text.length > MAX_1D_LENGTH) return text to CodeProblem.LENGTH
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
                upcE(text)
            }
        }
    }

    /**
     * Codabar needs A-D (or T, N, *, E) guards at both ends; plain content is
     * wrapped into the default A...A frame. Letters inside the content are not
     * encodable, so a stray guard on one end only is reported instead of wrapped.
     */
    private fun codabar(text: String): Pair<String, CodeProblem?> {
        val first = text.first().uppercaseChar()
        val last = text.last().uppercaseChar()
        val bothNormal = first in CODABAR_GUARDS && last in CODABAR_GUARDS
        val bothAlt = first in CODABAR_ALT_GUARDS && last in CODABAR_ALT_GUARDS
        val hasGuards = (bothNormal || bothAlt) && text.length >= 3
        val body = if (hasGuards) text.substring(1, text.length - 1) else text
        if (body.any { it.uppercaseChar() !in '0'..'9' && it.uppercaseChar() !in CODABAR_EXTRA }) {
            // Also covers a guard on one end only, which the writer rejects.
            return text to CodeProblem.CHARSET
        }
        if (hasGuards) return text to null
        if (text.length + 2 > MAX_1D_LENGTH) return text to CodeProblem.LENGTH
        return "A${body}A" to null
    }

    private fun digitsWithCheck(
        text: String,
        bodyLen: Int,
        fullLen: Int,
    ): Pair<String, CodeProblem?> {
        if (text.any { it !in '0'..'9' }) return text to CodeProblem.DIGITS_ONLY
        return when (text.length) {
            bodyLen -> text + checkDigit(text) to null
            fullLen -> if (checkDigit(text.substring(0, bodyLen)) == text.last()) text to null else text to CodeProblem.CHECK_DIGIT
            else -> text to CodeProblem.LENGTH
        }
    }

    /**
     * UPC-E is 7 digits (check digit computed) or 8 digits (check digit
     * verified); only number systems 0 and 1 exist. The checksum is that of the
     * expanded UPC-A code, not of the compressed digits.
     */
    private fun upcE(text: String): Pair<String, CodeProblem?> {
        if (text.any { it !in '0'..'9' }) return text to CodeProblem.DIGITS_ONLY
        if (text.length !in 7..8) return text to CodeProblem.LENGTH
        if (text.first() !in '0'..'1') return text to CodeProblem.CHARSET
        val expected = checkDigit(expandUpcE(text.substring(0, 7)))
        return if (text.length == 7) {
            text + expected to null
        } else if (text.last() != expected) {
            text to CodeProblem.CHECK_DIGIT
        } else {
            text to null
        }
    }

    /** Expands the 7 leading UPC-E digits (number system + 6 digits) into the 12-digit UPC-A body. */
    private fun expandUpcE(seven: String): String {
        val d = seven.substring(1)
        val out = StringBuilder(12).append(seven[0])
        when (d[5]) {
            '0', '1', '2' -> {
                out
                    .append(d, 0, 2)
                    .append(d[5])
                    .append("0000")
                    .append(d, 2, 3)
            }
            '3' -> {
                out.append(d, 0, 3).append("00000").append(d, 3, 2)
            }
            '4' -> {
                out.append(d, 0, 4).append("00000").append(d[4])
            }
            else -> {
                out.append(d, 0, 5).append("0000").append(d[5])
            }
        }
        return out.toString()
    }

    /** EAN/UPC modulus-10 check digit of [body]. */
    private fun checkDigit(body: String): Char {
        val sum = body.reversed().withIndex().sumOf { (i, c) -> (c - '0') * if (i % 2 == 0) 3 else 1 }
        return '0' + (10 - sum % 10) % 10
    }
}
