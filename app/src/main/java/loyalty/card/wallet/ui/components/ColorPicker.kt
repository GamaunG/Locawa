package loyalty.card.wallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import loyalty.card.wallet.ui.icons.check
import loyalty.card.wallet.ui.icons.palette
import kotlin.math.roundToInt

private val PRESET_COLORS =
    listOf(
        0xFFE04A4FL,
        0xFFD32F2FL,
        0xFFE6A100L,
        0xFF2E7D32L,
        0xFF00838FL,
        0xFF1565C0L,
        0xFF6A1B9AL,
        0xFFAD1457L,
        0xFF5D4037L,
        0xFF37474FL,
    )

/** Preset swatches plus a custom HSV picker; tapping the active preset invokes [onDeselect] when provided. */
@Composable
fun ColorSwatchPicker(
    selected: Long,
    onSelect: (Long) -> Unit,
    customTitle: String,
    confirmText: String,
    cancelText: String,
    onDeselect: (() -> Unit)? = null,
    hasSelection: Boolean = true,
) {
    val isCustom = hasSelection && selected !in PRESET_COLORS
    var showPicker by remember { mutableStateOf(false) }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(PRESET_COLORS) { color ->
            val isSelected = hasSelection && selected == color
            Swatch(
                color = Color(color),
                selected = isSelected,
                onClick = {
                    if (isSelected && onDeselect != null) onDeselect() else onSelect(color)
                },
            )
        }
        item {
            Box {
                Swatch(
                    color = if (isCustom) Color(selected) else MaterialTheme.colorScheme.surfaceContainerHighest,
                    selected = isCustom,
                    onClick = { showPicker = true },
                ) {
                    if (!isCustom) Icon(palette, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (showPicker) {
                    HsvPickerDialog(
                        initial = if (isCustom) selected else PRESET_COLORS.first(),
                        title = customTitle,
                        confirmText = confirmText,
                        cancelText = cancelText,
                        onDismiss = { showPicker = false },
                        onPick = {
                            onSelect(it)
                            showPicker = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun Swatch(
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    content: @Composable (() -> Unit)? = null,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = color,
        onClick = onClick,
        modifier = Modifier.size(40.dp),
        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null,
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (selected) {
                Icon(check, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            } else {
                content?.invoke()
            }
        }
    }
}

/** Saturation/value panel and hue bar with a live preview. */
@Composable
fun HsvPickerDialog(
    initial: Long,
    title: String,
    confirmText: String,
    cancelText: String,
    onDismiss: () -> Unit,
    onPick: (Long) -> Unit,
) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toInt(), it) } }
    var hue by remember { mutableFloatStateOf(hsv[0]) }
    var sat by remember { mutableFloatStateOf(hsv[1]) }
    var bri by remember { mutableFloatStateOf(hsv[2]) }
    val current = hsvColor(hue, sat, bri)

    AppDialog(
        onDismiss = onDismiss,
        title = title,
        confirm = DialogButton(text = confirmText, onClick = { onPick(current.argbValue) }),
        dismiss = DialogButton(text = cancelText),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SvPanel(hue = hue, sat = sat, bri = bri, onChange = { s, v ->
                sat = s
                bri = v
            })
            HueBar(hue = hue, onChange = { hue = it })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(current))
                Text(
                    text = "#%06X".format(current.argbValue and 0xFFFFFF),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun hsvColor(
    h: Float,
    s: Float,
    v: Float,
): Color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))

// Compose packs sRGB into the upper half of Color.value, so the ARGB channels
// must be read through toArgb(); masking value directly would always yield 0.
private val Color.argbValue: Long get() = toArgb().toLong() and 0xFFFFFFFFL

@Composable
private fun SvPanel(
    hue: Float,
    sat: Float,
    bri: Float,
    onChange: (sat: Float, value: Float) -> Unit,
) {
    val density = LocalDensity.current
    val panelHeight = 180.dp
    val pointer = 20.dp
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(panelHeight)
                .clip(RoundedCornerShape(16.dp))
                .background(hsvColor(hue, 1f, 1f))
                .background(Brush.horizontalGradient(listOf(Color.White, Color.Transparent)))
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
                .pointerInput(Unit) {
                    fun apply(
                        p: Offset,
                    ) = onChange(
                        (p.x / size.width.coerceAtLeast(1)).coerceIn(0f, 1f),
                        (1f - p.y / size.height.coerceAtLeast(1)).coerceIn(0f, 1f),
                    )
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        apply(down.position)
                        drag(down.id) { change ->
                            apply(change.position)
                            change.consume()
                        }
                    }
                },
    ) {
        val half = with(density) { pointer.toPx() } / 2f
        Box(
            modifier =
                Modifier
                    .offset { IntOffset((sat * maxWidth.toPx() - half).roundToInt(), ((1f - bri) * maxHeight.toPx() - half).roundToInt()) }
                    .size(pointer)
                    .clip(CircleShape)
                    .background(hsvColor(hue, sat, bri))
                    .border(3.dp, Color.White, CircleShape),
        )
    }
}

@Composable
private fun HueBar(
    hue: Float,
    onChange: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val barHeight = 28.dp
    val colors = remember { (0..360 step 30).map { hsvColor(it.toFloat(), 1f, 1f) } }
    BoxWithConstraints(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(barHeight)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(colors))
                .pointerInput(Unit) {
                    fun apply(p: Offset) = onChange(((p.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 359.9f))
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        apply(down.position)
                        drag(down.id) { change ->
                            apply(change.position)
                            change.consume()
                        }
                    }
                },
    ) {
        val half = with(density) { 14.dp.toPx() } / 2f
        Box(
            modifier =
                Modifier
                    .offset { IntOffset(((hue / 360f) * maxWidth.toPx() - half).roundToInt(), 0) }
                    .size(width = 14.dp, height = barHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .border(3.dp, Color.White, RoundedCornerShape(14.dp)),
        )
    }
}
