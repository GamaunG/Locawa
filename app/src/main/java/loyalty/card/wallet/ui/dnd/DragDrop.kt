package loyalty.card.wallet.ui.dnd

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Long-press drag and drop for a set of keyed, ordered items. Items report their
 * visual bounds and index-keyed slot bounds; the state tracks the dragged key,
 * the finger position and the slot under it with boundary hysteresis, and the
 * layout renders the ghost in a root overlay.
 */
@Stable
class DragDropState<T : Any>(
    private val hysteresisPx: Float = 0f,
    private val dragSlopPx: Float = 0f,
) {
    var draggingId by mutableStateOf<T?>(null)
        private set
    var dragCenter by mutableStateOf(Offset.Zero)
        private set
    var grabOffset by mutableStateOf(Offset.Zero)
        private set
    var draggedBounds by mutableStateOf<Rect?>(null)
        private set
    var hasMoved by mutableStateOf(false)
        private set
    var rootPositionInWindow by mutableStateOf(Offset.Zero)
    var appBarBounds by mutableStateOf<Rect?>(null)
        private set
    val itemBounds: MutableMap<T, Rect> = mutableStateMapOf()
    val slotRects: MutableMap<Int, Rect> = mutableStateMapOf()

    private var dragStartCenter = Offset.Zero

    val isActive: Boolean get() = draggingId != null
    val overAppBar: Boolean get() = appBarBounds?.contains(dragCenter) == true

    fun startDrag(
        id: T,
        fingerInWindow: Offset,
    ) {
        val bounds = itemBounds[id] ?: return
        draggingId = id
        draggedBounds = bounds
        dragStartCenter = fingerInWindow
        dragCenter = fingerInWindow
        grabOffset = fingerInWindow - bounds.topLeft
        hasMoved = false
    }

    fun dragBy(delta: Offset) {
        if (draggingId == null) return
        dragCenter += delta
        if (!hasMoved && movedBeyond(dragStartCenter, dragCenter, dragSlopPx)) {
            hasMoved = true
        }
    }

    fun slotAt(
        point: Offset,
        currentSlot: Int?,
    ): Int? {
        if (slotRects.isEmpty()) return currentSlot
        return hitTest(slotRects, point, currentSlot)
    }

    fun shiftSlots(delta: Offset) {
        if (delta == Offset.Zero) return
        slotRects.keys.toList().forEach { key ->
            slotRects[key]?.let { slotRects[key] = it.translate(delta) }
        }
    }

    private fun <K> hitTest(
        rects: Map<K, Rect>,
        point: Offset,
        current: K?,
    ): K? {
        val curRect = current?.let { rects[it] }
        if (curRect != null && curRect.inflate(hysteresisPx).contains(point)) {
            return current
        }
        rects.entries
            .firstOrNull { (_, r) -> r.contains(point) }
            ?.key
            ?.let { return it }
        val best = rects.entries.minByOrNull { (_, r) -> distanceSquared(r.center, point) } ?: return current
        if (curRect == null) return best.key
        val dBest = hypot(best.value.center.x - point.x, best.value.center.y - point.y)
        val dCur = hypot(curRect.center.x - point.x, curRect.center.y - point.y)
        return if (dBest + hysteresisPx < dCur) best.key else current
    }

    fun updateAppBarBounds(rect: Rect?) {
        appBarBounds = rect
    }

    fun endDrag(): DragResult<T>? {
        val id = draggingId ?: return null
        val result = DragResult(id, overAppBar, hasMoved)
        clear()
        return result
    }

    fun cancelDrag() = clear()

    private fun clear() {
        draggingId = null
        draggedBounds = null
        hasMoved = false
    }

    private fun distanceSquared(
        a: Offset,
        b: Offset,
    ): Float {
        val dx = a.x - b.x
        val dy = a.y - b.y
        return dx * dx + dy * dy
    }
}

data class DragResult<T : Any>(
    val draggedId: T,
    /** True when the finger was released over the app bar (the "move out of folder" zone). */
    val overAppBar: Boolean,
    /** False when the user released after a long press without dragging past touch slop. */
    val moved: Boolean = true,
)

@Composable
fun <T : Any> rememberDragDropState(): DragDropState<T> {
    val hysteresisPx = with(LocalDensity.current) { 8.dp.toPx() }
    val dragSlopPx = LocalViewConfiguration.current.touchSlop
    return remember(hysteresisPx, dragSlopPx) { DragDropState(hysteresisPx, dragSlopPx) }
}

/** Marker for the overlay root; converts window coordinates to the overlay's local space. */
fun Modifier.dragDropRoot(state: DragDropState<*>): Modifier = onGloballyPositioned { state.rootPositionInWindow = it.positionInWindow() }

/**
 * Registers item [id] at list position [slotIndex] for drag and drop; [onDrop]
 * receives the result of a finished drag. With [freezeSlotsWhileActive] the slot
 * geometry stays anchored while the list animates its live reorder preview.
 */
@Composable
fun <T : Any> Modifier.dragDropItem(
    state: DragDropState<T>,
    id: T,
    slotIndex: Int,
    freezeSlotsWhileActive: Boolean = false,
    maxSlotHeightPx: Float? = null,
    enabled: Boolean = true,
    onDragStarted: () -> Unit = {},
    onDrop: (DragResult<T>) -> Unit = {},
    onCancel: () -> Unit = {},
): Modifier {
    if (!enabled) return this
    val currentOnDrop = rememberUpdatedState(onDrop)
    val currentOnCancel = rememberUpdatedState(onCancel)
    val currentOnStarted = rememberUpdatedState(onDragStarted)
    DisposableEffect(id) {
        onDispose { state.itemBounds.remove(id) }
    }
    DisposableEffect(slotIndex) {
        onDispose { if (!state.isActive) state.slotRects.remove(slotIndex) }
    }
    return this
        .onGloballyPositioned {
            if (!it.isAttached) return@onGloballyPositioned
            val bounds = it.boundsInWindow()
            state.itemBounds[id] = bounds
            val slotRect =
                if (maxSlotHeightPx != null && bounds.height > maxSlotHeightPx) {
                    bounds.copy(bottom = bounds.top + maxSlotHeightPx)
                } else {
                    bounds
                }
            if (!state.isActive || !freezeSlotsWhileActive || slotIndex !in state.slotRects) {
                state.slotRects[slotIndex] = slotRect
            }
        }.pointerInput(id) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val drag = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                val topLeft = state.itemBounds[id]?.topLeft ?: return@awaitEachGesture
                state.startDrag(id, topLeft + drag.position)
                if (!state.isActive) return@awaitEachGesture
                currentOnStarted.value()
                try {
                    while (true) {
                        // Consume in Initial pass so the inner clickable cancels instead of firing onClick on release.
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == drag.id }
                        if (change == null || !change.pressed) {
                            change?.consume()
                            state.endDrag()?.let { currentOnDrop.value(it) }
                            break
                        }
                        val delta = change.positionChange()
                        if (delta != Offset.Zero) {
                            state.dragBy(delta)
                        }
                        change.consume()
                    }
                } catch (e: CancellationException) {
                    state.cancelDrag()
                    currentOnCancel.value()
                    throw e
                }
            }
        }
}

/** True when the finger has moved more than [tolerancePx] from [anchor]. */
fun movedBeyond(
    anchor: Offset,
    position: Offset,
    tolerancePx: Float,
): Boolean = abs(anchor.x - position.x) > tolerancePx || abs(anchor.y - position.y) > tolerancePx
