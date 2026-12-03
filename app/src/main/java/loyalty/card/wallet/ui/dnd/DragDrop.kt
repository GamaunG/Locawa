package loyalty.card.wallet.ui.dnd

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Long-press drag and drop for a set of keyed items. Items report their visual
 * bounds (and optionally index-keyed slot bounds for live-reordering lists);
 * the state tracks the dragged key, the finger position and the target with
 * boundary hysteresis, and the layout renders the ghost in a root overlay.
 */
@Stable
class DragDropState<T : Any>(
    private val hysteresisPx: Float = 0f,
) {
    var draggingId by mutableStateOf<T?>(null)
        private set
    var dragCenter by mutableStateOf(Offset.Zero)
        private set
    var grabOffset by mutableStateOf(Offset.Zero)
        private set
    var draggedBounds by mutableStateOf<Rect?>(null)
        private set
    var targetId by mutableStateOf<T?>(null)
        private set
    var rootPositionInWindow by mutableStateOf(Offset.Zero)
    var appBarBounds by mutableStateOf<Rect?>(null)
        private set
    val itemBounds: MutableMap<T, Rect> = mutableStateMapOf()
    val slotBounds: MutableMap<T, Rect> = mutableStateMapOf()
    val slotRects: MutableMap<Int, Rect> = mutableStateMapOf()

    val isActive: Boolean get() = draggingId != null
    val overAppBar: Boolean get() = appBarBounds?.contains(dragCenter) == true

    fun startDrag(
        id: T,
        fingerInWindow: Offset,
    ) {
        val bounds = itemBounds[id] ?: return
        draggingId = id
        draggedBounds = bounds
        dragCenter = fingerInWindow
        grabOffset = fingerInWindow - bounds.topLeft
        targetId = null
    }

    fun dragBy(delta: Offset) {
        if (draggingId == null) return
        dragCenter += delta
        retarget()
    }

    fun retarget() {
        val id = draggingId ?: return
        if (overAppBar) {
            targetId = null
            return
        }
        if (slotBounds.isEmpty()) return
        val next = hitTest(slotBounds, dragCenter, targetId ?: id)
        targetId = if (next == id) null else next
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
        slotBounds.keys.toList().forEach { key ->
            slotBounds[key]?.let { slotBounds[key] = it.translate(delta) }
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
        val result = DragResult(id, targetId, overAppBar)
        clear()
        return result
    }

    fun cancelDrag() = clear()

    private fun clear() {
        draggingId = null
        targetId = null
        draggedBounds = null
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
    val targetId: T?,
    val overAppBar: Boolean,
)

@Composable
fun <T : Any> rememberDragDropState(): DragDropState<T> {
    val hysteresisPx = with(LocalDensity.current) { 8.dp.toPx() }
    return remember(hysteresisPx) { DragDropState(hysteresisPx) }
}

/** Marker for the overlay root; converts window coordinates to the overlay's local space. */
fun Modifier.dragDropRoot(state: DragDropState<*>): Modifier = onGloballyPositioned { state.rootPositionInWindow = it.positionInWindow() }

/**
 * Registers an item for drag and drop; [onDrop] receives the result of a finished drag.
 * Pass [slotIndex] with [freezeSlotsWhileActive] when the list animates live reorder
 * previews so slot geometry stays anchored while cards slide between slots.
 */
@Composable
fun <T : Any> Modifier.dragDropItem(
    state: DragDropState<T>,
    id: T,
    slotIndex: Int? = null,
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
        onDispose {
            state.itemBounds.remove(id)
            if (slotIndex == null && !state.isActive) state.slotBounds.remove(id)
        }
    }
    if (slotIndex != null) {
        DisposableEffect(slotIndex) {
            onDispose { if (!state.isActive) state.slotRects.remove(slotIndex) }
        }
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
            if (slotIndex != null) {
                if (!state.isActive || !freezeSlotsWhileActive || slotIndex !in state.slotRects) {
                    state.slotRects[slotIndex] = slotRect
                }
            } else if (!state.isActive || !freezeSlotsWhileActive || id !in state.slotBounds) {
                state.slotBounds[id] = slotRect
            }
        }.pointerInput(id) {
            detectDragGesturesAfterLongPress(
                onDragStart = { pos ->
                    val topLeft = state.itemBounds[id]?.topLeft ?: return@detectDragGesturesAfterLongPress
                    state.startDrag(id, topLeft + pos)
                    if (state.isActive) currentOnStarted.value()
                },
                onDrag = { change, amount ->
                    change.consume()
                    state.dragBy(amount)
                },
                onDragEnd = {
                    state.endDrag()?.let { currentOnDrop.value(it) }
                },
                onDragCancel = {
                    state.cancelDrag()
                    currentOnCancel.value()
                },
            )
        }
}

/** True when the finger has moved more than [tolerancePx] from [anchor]. */
fun movedBeyond(
    anchor: Offset,
    position: Offset,
    tolerancePx: Float,
): Boolean = abs(anchor.x - position.x) > tolerancePx || abs(anchor.y - position.y) > tolerancePx
