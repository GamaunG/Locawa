package loyalty.card.wallet.ui.editor

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Handle being dragged together with the finger position in window coordinates. */
data class CornerDrag(
    val index: Int,
    val fingerInWindow: Offset,
    val canvasDrawSize: Size,
)

private val HandleVisual = 22.dp
private val EdgeHandleVisual = 16.dp
private val HandleTouch = 40.dp
private val CanvasPadding = 20.dp
private val EdgePanZone = 20.dp
private const val MIN_VIEW_SPAN = 0.25f

private data class CanvasGeometry(
    val srcX: Int,
    val srcY: Int,
    val srcW: Int,
    val srcH: Int,
    val evx0: Float,
    val evy0: Float,
    val evW: Float,
    val evH: Float,
    val origin: Offset,
    val drawSize: Size,
)

private fun computeTargetView(quad: FloatArray): Rect {
    var minX = 1f
    var minY = 1f
    var maxX = 0f
    var maxY = 0f
    for (i in 0 until 4) {
        minX = minOf(minX, quad[i * 2])
        maxX = maxOf(maxX, quad[i * 2])
        minY = minOf(minY, quad[i * 2 + 1])
        maxY = maxOf(maxY, quad[i * 2 + 1])
    }
    val qw = (maxX - minX).coerceAtLeast(0.15f)
    val qh = (maxY - minY).coerceAtLeast(0.15f)
    val padX = maxOf(qw * 0.18f, 0.04f)
    val padY = maxOf(qh * 0.18f, 0.04f)
    var left = (minX - padX).coerceIn(0f, 1f)
    var right = (maxX + padX).coerceIn(0f, 1f)
    var top = (minY - padY).coerceIn(0f, 1f)
    var bottom = (maxY + padY).coerceIn(0f, 1f)
    if (right - left < MIN_VIEW_SPAN) {
        val cx = (left + right) / 2f
        left = (cx - MIN_VIEW_SPAN / 2f).coerceIn(0f, 1f - MIN_VIEW_SPAN)
        right = left + MIN_VIEW_SPAN
    }
    if (bottom - top < MIN_VIEW_SPAN) {
        val cy = (top + bottom) / 2f
        top = (cy - MIN_VIEW_SPAN / 2f).coerceIn(0f, 1f - MIN_VIEW_SPAN)
        bottom = top + MIN_VIEW_SPAN
    }
    return Rect(left, top, right, bottom)
}

private fun computeGeometry(
    view: Rect,
    image: ImageBitmap,
    maxW: Float,
    maxH: Float,
    padPx: Float,
): CanvasGeometry {
    val srcX = (view.left * image.width).roundToInt().coerceIn(0, image.width - 1)
    val srcY = (view.top * image.height).roundToInt().coerceIn(0, image.height - 1)
    val srcRight = (view.right * image.width).roundToInt().coerceIn(srcX + 1, image.width)
    val srcBottom = (view.bottom * image.height).roundToInt().coerceIn(srcY + 1, image.height)
    val srcW = srcRight - srcX
    val srcH = srcBottom - srcY
    val evx0 = srcX.toFloat() / image.width
    val evy0 = srcY.toFloat() / image.height
    val evW = srcW.toFloat() / image.width
    val evH = srcH.toFloat() / image.height
    val availW = (maxW - padPx * 2).coerceAtLeast(1f)
    val availH = (maxH - padPx * 2).coerceAtLeast(1f)
    val scale = minOf(availW / srcW, availH / srcH)
    val drawW = srcW * scale
    val drawH = srcH * scale
    val origin = Offset((maxW - drawW) / 2f, (maxH - drawH) / 2f)
    return CanvasGeometry(srcX, srcY, srcW, srcH, evx0, evy0, evW, evH, origin, Size(drawW, drawH))
}

/**
 * Image with the perspective quad on top. The viewport smoothly zooms toward
 * the active quad once a drag finishes so smaller selections remain easy to
 * refine; pulling a handle near the viewport edge expands the view outward.
 */
@Composable
fun EditorCanvas(
    image: ImageBitmap,
    state: EditorState,
    modifier: Modifier = Modifier,
    onCornerDrag: (CornerDrag?) -> Unit,
) {
    val density = LocalDensity.current
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) }
    val handleBounds = remember { mutableStateMapOf<Int, Rect>() }
    var canvasOrigin by remember { mutableStateOf(Offset.Zero) }
    var activeHandle by remember { mutableStateOf<Int?>(null) }
    var lastFingerInWindow by remember { mutableStateOf<Offset?>(null) }
    val accent = MaterialTheme.colorScheme.primary

    // Re-keyed on image so rotation snaps to the rotated frame immediately.
    val initView = remember(image) { computeTargetView(state.quad) }
    val animLeft = remember(image) { Animatable(initView.left) }
    val animTop = remember(image) { Animatable(initView.top) }
    val animRight = remember(image) { Animatable(initView.right) }
    val animBottom = remember(image) { Animatable(initView.bottom) }

    // Freeze zoom while dragging; settle around the new quad on release, reset, or external change.
    LaunchedEffect(image, activeHandle, state.quad) {
        if (activeHandle != null) return@LaunchedEffect
        val target = computeTargetView(state.quad)
        coroutineScope {
            launch { animLeft.animateTo(target.left, tween(240)) }
            launch { animTop.animateTo(target.top, tween(240)) }
            launch { animRight.animateTo(target.right, tween(240)) }
            launch { animBottom.animateTo(target.bottom, tween(240)) }
        }
    }

    BoxWithConstraints(
        modifier = modifier.onGloballyPositioned { canvasOrigin = it.positionInWindow() },
    ) {
        val maxW = constraints.maxWidth.toFloat()
        val maxH = constraints.maxHeight.toFloat()
        val padPx = with(density) { CanvasPadding.toPx() }
        val edgeZonePx = with(density) { EdgePanZone.toPx() }
        val view = Rect(animLeft.value, animTop.value, animRight.value, animBottom.value)
        val geom = computeGeometry(view, image, maxW, maxH, padPx)
        val fullImageDrawSize = Size(geom.drawSize.width / geom.evW, geom.drawSize.height / geom.evH)
        // pointerInput blocks outlive recompositions; the drag callbacks must read
        // the geometry of the current frame, not the one captured when they started.
        val currentGeom by rememberUpdatedState(geom)
        val currentFullImageDrawSize by rememberUpdatedState(fullImageDrawSize)
        val currentOnCornerDrag by rememberUpdatedState(onCornerDrag)

        // Expand the zoomed viewport when the finger pushes against an edge.
        LaunchedEffect(image, activeHandle, maxW, maxH) {
            val idx = activeHandle ?: return@LaunchedEffect
            val step = 0.015f
            while (activeHandle == idx) {
                val finger = lastFingerInWindow
                if (finger != null) {
                    val curView = Rect(animLeft.value, animTop.value, animRight.value, animBottom.value)
                    val curGeom = computeGeometry(curView, image, maxW, maxH, padPx)
                    val canvasPos = finger - canvasOrigin
                    var changed = false
                    if (canvasPos.x < curGeom.origin.x + edgeZonePx && curView.left > 0f) {
                        animLeft.snapTo((curView.left - step).coerceAtLeast(0f))
                        changed = true
                    }
                    if (canvasPos.x > curGeom.origin.x + curGeom.drawSize.width - edgeZonePx && curView.right < 1f) {
                        animRight.snapTo((curView.right + step).coerceAtMost(1f))
                        changed = true
                    }
                    if (canvasPos.y < curGeom.origin.y + edgeZonePx && curView.top > 0f) {
                        animTop.snapTo((curView.top - step).coerceAtLeast(0f))
                        changed = true
                    }
                    if (canvasPos.y > curGeom.origin.y + curGeom.drawSize.height - edgeZonePx && curView.bottom < 1f) {
                        animBottom.snapTo((curView.bottom + step).coerceAtMost(1f))
                        changed = true
                    }
                    if (changed) {
                        val nextView = Rect(animLeft.value, animTop.value, animRight.value, animBottom.value)
                        val nextGeom = computeGeometry(nextView, image, maxW, maxH, padPx)
                        val nx =
                            (nextGeom.evx0 + ((canvasPos.x - nextGeom.origin.x) / nextGeom.drawSize.width) * nextGeom.evW).coerceIn(
                                0f,
                                1f,
                            )
                        val ny =
                            (nextGeom.evy0 + ((canvasPos.y - nextGeom.origin.y) / nextGeom.drawSize.height) * nextGeom.evH).coerceIn(
                                0f,
                                1f,
                            )
                        if (idx < 4) state.moveCorner(idx, nx, ny) else state.moveEdge(idx - 4, nx, ny)
                        val fullSize = Size(nextGeom.drawSize.width / nextGeom.evW, nextGeom.drawSize.height / nextGeom.evH)
                        currentOnCornerDrag(CornerDrag(idx, finger, fullSize))
                    }
                }
                delay(16)
            }
        }

        fun toCanvas(nx: Float, ny: Float): Offset =
            geom.origin +
                Offset(
                    ((nx - geom.evx0) / geom.evW) * geom.drawSize.width,
                    ((ny - geom.evy0) / geom.evH) * geom.drawSize.height,
                )

        fun corner(i: Int): Offset = toCanvas(state.quad[i * 2], state.quad[i * 2 + 1])

        fun edgeMid(i: Int): Offset {
            val j = (i + 1) % 4
            return toCanvas(
                (state.quad[i * 2] + state.quad[j * 2]) / 2f,
                (state.quad[i * 2 + 1] + state.quad[j * 2 + 1]) / 2f,
            )
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawImage(
                image = image,
                srcOffset = IntOffset(geom.srcX, geom.srcY),
                srcSize = IntSize(geom.srcW, geom.srcH),
                dstOffset = IntOffset(geom.origin.x.roundToInt(), geom.origin.y.roundToInt()),
                dstSize = IntSize(geom.drawSize.width.roundToInt(), geom.drawSize.height.roundToInt()),
            )
            // Build the selection path inside Canvas reading state.quad directly so
            // Compose always invalidates the frame and shaded overlay during drag.
            val q = state.quad
            val p0 = toCanvas(q[0], q[1])
            val p1 = toCanvas(q[2], q[3])
            val p2 = toCanvas(q[4], q[5])
            val p3 = toCanvas(q[6], q[7])
            val selection =
                Path().apply {
                    moveTo(p0.x, p0.y)
                    lineTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    close()
                }
            clipPath(selection, ClipOp.Difference) {
                drawRect(
                    Color.Black.copy(alpha = 0.45f),
                    topLeft = geom.origin,
                    size = geom.drawSize,
                )
            }
            drawPath(selection, Color.White, style = Stroke(width = 2.dp.toPx(), pathEffect = dash))
        }

        // 0..3 drag single corners; 4..7 translate whole edges.
        for (i in 0 until 8) {
            val isEdge = i >= 4
            val p = if (isEdge) edgeMid(i - 4) else corner(i)
            val visual = if (isEdge) EdgeHandleVisual else HandleVisual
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
                        .pointerInput(i) {
                            detectDragGestures(
                                onDragStart = { pos ->
                                    val b = handleBounds[i] ?: return@detectDragGestures
                                    val finger = b.topLeft + pos
                                    activeHandle = i
                                    lastFingerInWindow = finger
                                    currentOnCornerDrag(CornerDrag(i, finger, currentFullImageDrawSize))
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val b = handleBounds[i] ?: return@detectDragGestures
                                    val finger = b.topLeft + change.position
                                    lastFingerInWindow = finger
                                    val g = currentGeom
                                    val canvasPos = finger - canvasOrigin
                                    val nx = (g.evx0 + ((canvasPos.x - g.origin.x) / g.drawSize.width) * g.evW).coerceIn(0f, 1f)
                                    val ny =
                                        (g.evy0 + ((canvasPos.y - g.origin.y) / g.drawSize.height) * g.evH).coerceIn(
                                            0f,
                                            1f,
                                        )
                                    if (i < 4) {
                                        state.moveCorner(i, nx, ny)
                                    } else {
                                        state.moveEdge(i - 4, nx, ny)
                                    }
                                    currentOnCornerDrag(CornerDrag(i, finger, currentFullImageDrawSize))
                                },
                                onDragEnd = {
                                    activeHandle = null
                                    lastFingerInWindow = null
                                    onCornerDrag(null)
                                },
                                onDragCancel = {
                                    activeHandle = null
                                    lastFingerInWindow = null
                                    onCornerDrag(null)
                                },
                            )
                        },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier =
                        Modifier
                            .size(visual)
                            .clip(CircleShape)
                            .background(if (isEdge) accent else Color.White)
                            .border(3.dp, if (isEdge) Color.White else accent, CircleShape),
                )
            }
        }
    }
}

/**
 * Zoomed view of the image around the dragged handle with guide lines, placed
 * so it stays on screen and away from the finger.
 */
@Composable
fun Magnifier(
    image: ImageBitmap,
    point: Offset,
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
    val srcX = (point.x * image.width - srcW / 2).roundToInt().coerceIn(0, image.width - srcW)
    val srcY = (point.y * image.height - srcH / 2).roundToInt().coerceIn(0, image.height - srcH)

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
            val sx = (point.x * image.width - srcX) / srcW * this.size.width
            val sy = (point.y * image.height - srcY) / srcH * this.size.height
            drawLine(Color.White, Offset(sx, 0f), Offset(sx, this.size.height), strokeWidth = 1.5f)
            drawLine(Color.White, Offset(0f, sy), Offset(this.size.width, sy), strokeWidth = 1.5f)
        }
    }
}
