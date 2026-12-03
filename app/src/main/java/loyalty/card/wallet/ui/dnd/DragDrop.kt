package loyalty.card.wallet.ui.dnd

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.runtime.Composable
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
import kotlin.math.abs

/**
 * Long-press drag and drop for a set of keyed items. Items report their window
 * bounds; the state tracks the dragged key, the finger position and the nearest
 * target, and the layout renders the ghost in a root overlay.
 */
@Stable
class DragDropState<T : Any> {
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
        retarget()
    }

    fun dragBy(delta: Offset) {
        dragCenter += delta
        retarget()
    }

    fun retarget() {
        val id = draggingId ?: return
        targetId =
            itemBounds
                .filterKeys { it != id }
                .entries
                .minByOrNull { (_, b) -> distanceSquared(b.center, dragCenter) }
                ?.key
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
fun <T : Any> rememberDragDropState(): DragDropState<T> = remember { DragDropState() }

/** Marker for the overlay root; converts window coordinates to the overlay's local space. */
fun Modifier.dragDropRoot(state: DragDropState<*>): Modifier = onGloballyPositioned { state.rootPositionInWindow = it.positionInWindow() }

/** Registers an item for drag and drop; [onDrop] receives the result of a finished drag. */
@Composable
fun <T : Any> Modifier.dragDropItem(
    state: DragDropState<T>,
    id: T,
    enabled: Boolean = true,
    onDragStarted: () -> Unit = {},
    onDrop: (DragResult<T>) -> Unit = {},
    onCancel: () -> Unit = {},
): Modifier {
    if (!enabled) return this
    val currentOnDrop = rememberUpdatedState(onDrop)
    val currentOnCancel = rememberUpdatedState(onCancel)
    val currentOnStarted = rememberUpdatedState(onDragStarted)
    return this
        .onGloballyPositioned { state.itemBounds[id] = it.boundsInWindow() }
        .pointerInput(id) {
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
