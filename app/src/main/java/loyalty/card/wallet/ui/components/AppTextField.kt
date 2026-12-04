package loyalty.card.wallet.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Compact surface text field (44dp single line by default, grows with [minLines]).
 * [value] is the source of truth; edits are reported through [onValueChange].
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    textAlign: TextAlign = TextAlign.Start,
    fontWeight: FontWeight? = null,
    textColor: Color = Color.Unspecified,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    height: Dp = 44.dp,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onDone: (() -> Unit)? = null,
    inputModifier: Modifier = Modifier,
) {
    val state = rememberTextFieldState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentValue by rememberUpdatedState(value)
    val currentOnDone by rememberUpdatedState(onDone)

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .distinctUntilChanged()
            .collect { text -> if (text != currentValue) currentOnValueChange(text) }
    }
    LaunchedEffect(value) {
        if (state.text.toString() != value) state.setTextAndPlaceCursorAtEnd(value)
    }

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        modifier =
            modifier
                .fillMaxWidth()
                .then(if (singleLine) Modifier.height(height) else Modifier.heightIn(min = height)),
    ) {
        BasicTextField(
            state = state,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = if (singleLine) 0.dp else 12.dp)
                    .then(inputModifier),
            enabled = enabled,
            textStyle =
                MaterialTheme.typography.bodyMedium.copy(
                    color = if (textColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else textColor,
                    fontWeight = fontWeight ?: FontWeight.Normal,
                    textAlign = textAlign,
                ),
            keyboardOptions = keyboardOptions,
            onKeyboardAction =
                KeyboardActionHandler { defaultAction ->
                    defaultAction()
                    currentOnDone?.invoke()
                },
            lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minLines, maxLines),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            decorator = { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxWidth().then(if (singleLine) Modifier.fillMaxSize() else Modifier),
                    contentAlignment =
                        when (textAlign) {
                            TextAlign.Center -> Alignment.Center
                            TextAlign.End, TextAlign.Right -> Alignment.CenterEnd
                            else -> Alignment.CenterStart
                        },
                ) {
                    if (!placeholder.isNullOrEmpty() && state.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium.copy(textAlign = textAlign),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            maxLines = if (singleLine) 1 else minLines,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    innerTextField()
                }
            },
        )
    }
}

/** Convenience wrapper: the keyboard's Done action runs [onDone]. */
@Composable
fun AppTextFieldDone(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    minLines: Int = 1,
    enabled: Boolean = true,
    textAlign: TextAlign = TextAlign.Start,
    inputModifier: Modifier = Modifier,
) {
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = placeholder,
        singleLine = singleLine,
        minLines = minLines,
        enabled = enabled,
        textAlign = textAlign,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = ImeAction.Done),
        onDone = onDone,
        inputModifier = inputModifier,
    )
}
