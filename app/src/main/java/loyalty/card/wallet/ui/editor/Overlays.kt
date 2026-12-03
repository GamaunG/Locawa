package loyalty.card.wallet.ui.editor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import loyalty.card.wallet.R
import kotlin.math.roundToInt

enum class EditorTool {
    PERSPECTIVE,
    CROP,
}

/** Corner being dragged together with the finger position in window coordinates. */
data class CornerDrag(
    val index: Int,
    val fingerInWindow: Offset,
)

private val HandleVisual = 22.dp
private val HandleTouch = 40.dp

/**
 * Image with either the perspective quad or the crop rect on top. Corners are
 * draggable; the parent receives [CornerDrag] to show the magnifier.
 */
@Composable
fun EditorCanvas(
    image: ImageBitmap,
    state: EditorState,
    tool: EditorTool,
    modifier: Modifier = Modifier,
    onCornerDrag: (CornerDrag?) -> Unit,
) {
    val density = LocalDensity.current
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) }
    val handleBounds = remember { mutableStateMapOf<Int, Rect>() }
    var canvasOrigin by remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    val accent = MaterialTheme.colorScheme.primary

    BoxWithConstraints(
        modifier =
            modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.85f))
                .onGloballyPositioned { canvasOrigin = it.positionInWindow() },
    ) {
        val scale = minOf(maxWidth / image.width, maxHeight / image.height)
        val drawW = scale * image.width
        val drawH = scale * image.height
        val origin = with(density) { Offset(((maxWidth - drawW) / 2).toPx(), ((maxHeight - drawH) / 2).toPx()) }
        val drawSize = with(density) { Size(drawW.toPx(), drawH.toPx()) }
        val snapDistance = with(density) { 14.dp.toPx() } / drawSize.width

        fun corner(i: Int): Offset = origin + Offset(state.quad[i * 2] * drawSize.width, state.quad[i * 2 + 1] * drawSize.height)

        val crop = if (state.crop.isEmpty()) EditorState.fullCrop() else state.crop

        fun cropCorner(i: Int): Offset =
            origin +
                Offset(
                    (if (i == 0 || i == 3) crop[0] else crop[2]) * drawSize.width,
                    (if (i < 2) crop[1] else crop[3]) * drawSize.height,
                )

        val selection =
            Path().apply {
                val points = if (tool == EditorTool.PERSPECTIVE) (0 until 4).map(::corner) else (0 until 4).map(::cropCorner)
                moveTo(points[0].x, points[0].y)
                for (i in 1 until 4) lineTo(points[i].x, points[i].y)
                close()
            }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(
                image = image,
                dstOffset = IntOffset(origin.x.roundToInt(), origin.y.roundToInt()),
                dstSize = IntSize(drawSize.width.roundToInt(), drawSize.height.roundToInt()),
            )
            val outside = Path()
            outside.op(Path().apply { addRect(Rect(Offset.Zero, size)) }, selection, PathOperation.Difference)
            clipPath(outside) { drawRect(Color.Black.copy(alpha = 0.45f)) }
            drawPath(selection, Color.White, style = Stroke(width = 2.dp.toPx(), pathEffect = dash))
        }

        if (tool == EditorTool.CROP && state.cropSnapped) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = accent,
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
            ) {
                Text(
                    text = stringResource(R.string.editor_card_ratio),
                    color = MaterialTheme.colorScheme.onPrimary,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
        }

        for (i in 0 until 4) {
            val p = if (tool == EditorTool.PERSPECTIVE) corner(i) else cropCorner(i)
            Box(
                modifier =
                    Modifier
                        .offset {
                            IntOffset(
                                (p.x - with(density) { HandleTouch / 2 }.toPx()).roundToInt(),
                                (p.y - with(density) { HandleTouch / 2 }.toPx()).roundToInt(),
                            )
                        }.size(HandleTouch)
                        .onGloballyPositioned { handleBounds[i] = it.boundsInWindow() }
                        .pointerInput(tool, i) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val b = handleBounds[i] ?: return@detectDragGestures
                                    onCornerDrag(CornerDrag(i, b.topLeft + pos))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val b = handleBounds[i] ?: return@detectDragGestures
                                    val finger = b.topLeft + change.position
                                    val canvasPos = finger - canvasOrigin
                                    val nx = ((canvasPos.x - origin.x) / drawSize.width).coerceIn(0f, 1f)
                                    val ny = ((canvasPos.y - origin.y) / drawSize.height).coerceIn(0f, 1f)
                                    if (tool == EditorTool.PERSPECTIVE) {
                                        state.moveCorner(i, nx, ny, snapDistance)
                                    } else {
                                        state.moveCropCorner(i, nx, ny)
                                    }
                                    onCornerDrag(CornerDrag(i, finger))
                                },
                                onDragEnd = { onCornerDrag(null) },
                                onDragCancel = { onCornerDrag(null) },
                            )
                        },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(HandleVisual)
                            .clip(CircleShape)
                            .background(Color.White)
                            .border(3.dp, accent, CircleShape),
                )
            }
        }
    }
}

/** Current normalized position of the dragged corner. */
fun EditorState.cornerNormalized(
    index: Int,
    tool: EditorTool,
): Offset {
    val c = if (crop.isEmpty()) EditorState.fullCrop() else crop
    return when (tool) {
        EditorTool.PERSPECTIVE -> {
            Offset(quad[index * 2], quad[index * 2 + 1])
        }
        EditorTool.CROP -> {
            Offset(
                if (index == 0 || index == 3) c[0] else c[2],
                if (index < 2) c[1] else c[3],
            )
        }
    }
}

/**
 * Zoomed view of the image around the dragged corner with guide lines, placed so
 * it stays on screen and away from the finger.
 */
@Composable
fun Magnifier(
    image: ImageBitmap,
    corner: Offset,
    fingerLocal: Offset,
    canvasDrawWidthPx: Float,
    canvasDrawHeightPx: Float,
    screenWidthPx: Float,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val sizePx = with(density) { 104.dp.toPx() }
    val margin = with(density) { 8.dp.toPx() }
    val x = (fingerLocal.x - sizePx / 2).coerceIn(margin, screenWidthPx - sizePx - margin)
    val above = fingerLocal.y - sizePx - with(density) { 36.dp.toPx() }
    val y = if (above > margin) above else fingerLocal.y + with(density) { 28.dp.toPx() }

    // Show what the canvas shows in this box, halved for a 2x zoom.
    val srcWFrac = (sizePx / canvasDrawWidthPx).coerceIn(0.02f, 0.5f) * 0.5f
    val srcHFrac = (sizePx / canvasDrawHeightPx).coerceIn(0.02f, 0.5f) * 0.5f
    val srcW = (image.width * srcWFrac).roundToInt().coerceAtLeast(8)
    val srcH = (image.height * srcHFrac).roundToInt().coerceAtLeast(8)
    val srcX = (corner.x * image.width - srcW / 2).roundToInt().coerceIn(0, image.width - srcW)
    val srcY = (corner.y * image.height - srcH / 2).roundToInt().coerceIn(0, image.height - srcH)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color.Black,
        shadowElevation = 6.dp,
        modifier =
            modifier
                .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                .size(with(density) { sizePx.toDp() }),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(3.dp)) {
            drawImage(
                image = image,
                srcOffset = IntOffset(srcX, srcY),
                srcSize = IntSize(srcW, srcH),
                dstSize = IntSize(this.size.width.roundToInt(), this.size.height.roundToInt()),
            )
            val sx = (corner.x * image.width - srcX) / srcW * this.size.width
            val sy = (corner.y * image.height - srcY) / srcH * this.size.height
            drawLine(Color.White, Offset(sx, 0f), Offset(sx, this.size.height), strokeWidth = 1.5f)
            drawLine(Color.White, Offset(0f, sy), Offset(this.size.width, sy), strokeWidth = 1.5f)
        }
    }
}
