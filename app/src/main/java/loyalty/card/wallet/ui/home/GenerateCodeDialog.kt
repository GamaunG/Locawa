package loyalty.card.wallet.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import loyalty.card.wallet.R
import loyalty.card.wallet.barcode.BarcodeFormat
import loyalty.card.wallet.barcode.BarcodeGenerator
import loyalty.card.wallet.barcode.CodeProblem
import loyalty.card.wallet.barcode.CodeValidator
import loyalty.card.wallet.barcode.GENERATABLE_FORMATS
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.AppSelectField
import loyalty.card.wallet.ui.components.AppTextField
import loyalty.card.wallet.ui.components.AppTextFieldDone
import loyalty.card.wallet.ui.components.ColorSwatchPicker
import loyalty.card.wallet.ui.components.DialogButton

fun barcodeFormatName(format: BarcodeFormat): Int =
    when (format) {
        BarcodeFormat.QR_CODE -> R.string.format_qr_code
        BarcodeFormat.DATA_MATRIX -> R.string.format_data_matrix
        BarcodeFormat.AZTEC -> R.string.format_aztec
        BarcodeFormat.PDF_417 -> R.string.format_pdf_417
        BarcodeFormat.EAN_13 -> R.string.format_ean_13
        BarcodeFormat.EAN_8 -> R.string.format_ean_8
        BarcodeFormat.UPC_A -> R.string.format_upc_a
        BarcodeFormat.UPC_E -> R.string.format_upc_e
        BarcodeFormat.CODE_128 -> R.string.format_code_128
        BarcodeFormat.CODE_39 -> R.string.format_code_39
        BarcodeFormat.CODE_93 -> R.string.format_code_93
        BarcodeFormat.ITF -> R.string.format_itf
        BarcodeFormat.CODABAR -> R.string.format_codabar
    }

@Composable
fun codeProblemText(problem: CodeProblem?): String? =
    when (problem) {
        null -> null
        CodeProblem.EMPTY -> stringResource(R.string.code_problem_empty)
        CodeProblem.DIGITS_ONLY -> stringResource(R.string.code_problem_digits)
        CodeProblem.LENGTH -> stringResource(R.string.code_problem_length)
        CodeProblem.EVEN_DIGITS -> stringResource(R.string.code_problem_even)
        CodeProblem.CHARSET -> stringResource(R.string.code_problem_charset)
        CodeProblem.CHECK_DIGIT -> stringResource(R.string.code_problem_check_digit)
    }

/** Dialog for a manually entered code; optionally names a new card and picks its color. */
@Composable
fun GenerateCodeDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String?, content: String, format: BarcodeFormat, color: Long) -> Unit,
    showNameAndColor: Boolean,
    initialColor: Long,
    initialContent: String = "",
    initialFormat: BarcodeFormat = BarcodeFormat.QR_CODE,
    title: String = stringResource(R.string.generate_title),
    confirmText: String = stringResource(R.string.save),
) {
    var name by remember { mutableStateOf("") }
    var content by remember { mutableStateOf(initialContent) }
    var format by remember { mutableStateOf(initialFormat) }
    var color by remember { mutableLongStateOf(initialColor) }
    val (normalized, problem) = CodeValidator.normalize(format, content)
    val problemText = codeProblemText(problem)
    val nameFocusRequester = remember { FocusRequester() }
    val contentFocusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (showNameAndColor) {
            nameFocusRequester.requestFocus()
        } else {
            contentFocusRequester.requestFocus()
        }
    }

    AppDialog(
        onDismiss = onDismiss,
        title = title,
        confirm =
            DialogButton(
                text = confirmText,
                enabled = problem == null,
                onClick = { onCreate(name.ifBlank { null }, normalized, format, color) },
            ),
        dismiss = DialogButton(text = stringResource(R.string.cancel)),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (showNameAndColor) {
                AppTextField(
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.generate_name_label) + " · " + stringResource(R.string.generate_name_hint),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    onDone = { contentFocusRequester.requestFocus() },
                    inputModifier = Modifier.focusRequester(nameFocusRequester),
                )
            }
            AppTextFieldDone(
                value = content,
                onValueChange = { content = it },
                onDone = {
                    if (problem == null) {
                        onCreate(name.ifBlank { null }, normalized, format, color)
                        onDismiss()
                    }
                },
                placeholder = stringResource(R.string.generate_code_label),
                inputModifier = Modifier.focusRequester(contentFocusRequester),
            )
            if (problemText != null) {
                Text(
                    text = problemText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Text(
                text = stringResource(R.string.generate_format_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // The stored format stays selectable so editing an exotic stored
            // code does not silently switch it to another symbology.
            val formats =
                if (initialFormat in GENERATABLE_FORMATS) {
                    GENERATABLE_FORMATS
                } else {
                    listOf(initialFormat) + GENERATABLE_FORMATS
                }
            AppSelectField(
                value = stringResource(barcodeFormatName(format)),
                options = formats.map { stringResource(barcodeFormatName(it)) },
                onSelect = { format = formats[it] },
            )
            CodePreview(normalized, format, problem == null)
            if (showNameAndColor) {
                Text(
                    text = stringResource(R.string.generate_color_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ColorSwatchPicker(
                    selected = color,
                    onSelect = { color = it },
                    customTitle = stringResource(R.string.generate_color_label),
                    confirmText = stringResource(R.string.ok),
                    cancelText = stringResource(R.string.cancel),
                )
            }
        }
    }
}

/** Live barcode preview; renders nothing until the input is valid. */
@Composable
fun CodePreview(
    content: String,
    format: BarcodeFormat,
    valid: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!valid) return
    val bitmap by produceState<ImageBitmap?>(initialValue = null, content, format) {
        value = runCatching { BarcodeGenerator.renderAsync(content, format, 480) }.getOrNull()
    }
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth().height(140.dp),
            )
        } ?: Box(Modifier.fillMaxWidth().height(140.dp))
    }
}
