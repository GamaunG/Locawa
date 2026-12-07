package loyalty.card.wallet.ui.home

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.calculateTargetValue
import androidx.compose.animation.core.spring
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.CardNamesMode
import loyalty.card.wallet.data.DisplayMode
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.data.SettingsStore.Companion.MAX_GRID_COLUMNS_LANDSCAPE
import loyalty.card.wallet.data.SettingsStore.Companion.MAX_GRID_COLUMNS_PORTRAIT
import loyalty.card.wallet.data.SettingsStore.Companion.MIN_GRID_COLUMNS
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.AppDropdownMenu
import loyalty.card.wallet.ui.components.AppDropdownMenuItem
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.AppTextFieldDone
import loyalty.card.wallet.ui.components.ConfirmDestructiveDialog
import loyalty.card.wallet.ui.components.DialogButton
import loyalty.card.wallet.ui.components.EditableAppBarTitle
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.components.rememberEditableTitleState
import loyalty.card.wallet.ui.dnd.DragDropState
import loyalty.card.wallet.ui.dnd.DragResult
import loyalty.card.wallet.ui.dnd.dragDropItem
import loyalty.card.wallet.ui.dnd.dragDropRoot
import loyalty.card.wallet.ui.dnd.movedBeyond
import loyalty.card.wallet.ui.dnd.rememberDragDropState
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.create_new_folder
import loyalty.card.wallet.ui.icons.credit_card_heart
import loyalty.card.wallet.ui.icons.delete
import loyalty.card.wallet.ui.icons.drive_file_move
import loyalty.card.wallet.ui.icons.folder_off
import loyalty.card.wallet.ui.icons.grid_view
import loyalty.card.wallet.ui.icons.image
import loyalty.card.wallet.ui.icons.photo_camera
import loyalty.card.wallet.ui.icons.playlist_add_check
import loyalty.card.wallet.ui.icons.qr_code_2
import loyalty.card.wallet.ui.icons.view_agenda
import loyalty.card.wallet.ui.icons.view_list
import java.io.File
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import loyalty.card.wallet.ui.icons.folder as folder_icon
import loyalty.card.wallet.ui.icons.settings as settings_icon

private const val FOLDER_HOVER_MS = 350L
private const val EDGE_DWELL_MS = 180L
private const val MERGE_INSET_FRACTION = 0.22f
private val STACK_BAND = 58.dp

/** Main list of cards; with a non-null [folderId] it shows the contents of that folder instead. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    container: AppContainer,
    folderId: Long?,
    onOpenCard: (Long) -> Unit,
    onOpenFolder: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onPhotoReady: (File) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val wallet by container.wallet.state.collectAsStateWithLifecycle()
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val density = LocalDensity.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val storedGridColumns = if (isLandscape) settings.gridColumnsLandscape else settings.gridColumnsPortrait
    val maxGridColumns = if (isLandscape) MAX_GRID_COLUMNS_LANDSCAPE else MAX_GRID_COLUMNS_PORTRAIT
    var liveGridColumns by remember(isLandscape, storedGridColumns) { mutableIntStateOf(storedGridColumns) }
    val dd = rememberDragDropState<Long>()
    val gridState = rememberLazyGridState()
    val stackState = remember(folderId) { StackDeckState() }
    var showGenerate by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    val photoActions = rememberPhotoActions(onReady = onPhotoReady)

    var selectedIds by remember(folderId) { mutableStateOf<Set<Long>>(emptySet()) }
    var moveMode by remember(folderId) { mutableStateOf(false) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var leftFolder by remember(folderId) { mutableStateOf(false) }

    var dragSelectStartIndex by remember(folderId) { mutableIntStateOf(-1) }
    var initialSelectedBeforeDrag by remember(folderId) { mutableStateOf<Set<Long>>(emptySet()) }
    var isDragSelecting by remember(folderId) { mutableStateOf(false) }
    var dragSelectPointerOffset by remember(folderId) { mutableStateOf<Offset?>(null) }

    fun leaveFolderOnce() {
        if (!leftFolder) {
            leftFolder = true
            onBack?.invoke()
        }
    }

    // Optimistic state bridges the gap between drop and disk persistence so items never flash back.
    var pendingOrder by remember(folderId) { mutableStateOf<List<Long>?>(null) }
    var pendingHiddenIds by remember(folderId) { mutableStateOf<Set<Long>>(emptySet()) }

    val rawItems = wallet?.itemsIn(folderId).orEmpty()
    val items =
        remember(rawItems, pendingOrder, pendingHiddenIds) {
            val visible = if (pendingHiddenIds.isEmpty()) rawItems else rawItems.filter { it.id !in pendingHiddenIds }
            val order = pendingOrder ?: return@remember visible
            val rank = order.withIndex().associate { it.value to it.index }
            visible.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
        }
    val currentItemsState = rememberUpdatedState(items)

    val availableFolders =
        remember(wallet, folderId) {
            wallet
                ?.cards
                ?.filter { it.isFolder && it.id != folderId }
                ?.sortedBy { it.sortIndex }
                .orEmpty()
        }

    LaunchedEffect(rawItems, availableFolders) {
        if (selectedIds.isNotEmpty()) {
            val valid = rawItems.map { it.id }.toSet()
            val filtered = selectedIds.intersect(valid)
            if (filtered != selectedIds) selectedIds = filtered
            if (filtered.isEmpty()) moveMode = false
        }
        if (moveMode && folderId == null && availableFolders.isEmpty()) {
            moveMode = false
        }
    }

    val inSelectionMode = selectedIds.isNotEmpty()
    val showSelectionUi = (inSelectionMode || isDragSelecting) && !moveMode
    BackHandler(enabled = inSelectionMode && !moveMode) { selectedIds = emptySet() }
    BackHandler(enabled = moveMode) { moveMode = false }

    val rangeIndices =
        remember(items, selectedIds) {
            items.mapIndexedNotNull { idx, item ->
                if (item.id in selectedIds) idx else null
            }
        }
    val canSelectRange =
        rangeIndices.size >= 2 &&
            (rangeIndices.last() - rangeIndices.first() + 1 > rangeIndices.size)

    val viewConfig = LocalViewConfiguration.current
    val dragSelectViewConfig =
        remember(viewConfig) {
            object : ViewConfiguration by viewConfig {
                override val longPressTimeoutMillis: Long = 300L
            }
        }
    val activeViewConfig = if (inSelectionMode && !moveMode) dragSelectViewConfig else viewConfig

    // Pre-index covers and folder collages once per wallet change so drag/scroll frames avoid O(N) filtering and sorting.
    val coversByCard =
        remember(wallet) {
            val w = wallet ?: return@remember emptyMap()
            w.photos
                .groupBy { it.cardId }
                .mapValues { (_, list) -> list.minByOrNull { it.sortIndex } }
        }
    val folderMeta =
        remember(wallet, coversByCard) {
            val w = wallet ?: return@remember emptyMap()
            w.cards
                .filter { !it.isFolder && it.folderId != null }
                .groupBy { it.folderId!! }
                .mapValues { (_, list) ->
                    val sorted = list.sortedBy { it.sortIndex }
                    sorted.size to sorted.take(4).map { FolderCardPreview(it, coversByCard[it.id]) }
                }
        }
    val folder = if (folderId != null) wallet?.card(folderId) else null
    val lifecycleOwner = LocalLifecycleOwner.current
    // The folder was deleted or dissolved elsewhere (e.g. its last card was removed
    // from the card screen); close once this folder screen becomes active again.
    LaunchedEffect(folderId, wallet, lifecycleOwner) {
        if (folderId == null) return@LaunchedEffect
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val w = wallet
            if (w != null && w.card(folderId) == null) leaveFolderOnce()
        }
    }

    val titleEdit =
        rememberEditableTitleState(folderId) { newName ->
            val target = folder ?: return@rememberEditableTitleState
            if (newName != target.name) {
                container.applicationScope.launch { container.wallet.renameCard(target.id, newName) }
            }
        }

    val dragged = dd.draggingId?.let { id -> items.firstOrNull { it.id == id } }

    var previewIndex by remember { mutableStateOf<Int?>(null) }
    var folderTargetId by remember { mutableStateOf<Long?>(null) }
    var mergeArmed by remember { mutableStateOf(false) }
    var edgeHoverSlot by remember { mutableStateOf<Int?>(null) }

    val displayed =
        remember(items, dd.draggingId, previewIndex) {
            moveToIndex(items, dd.draggingId, previewIndex)
        }
    val moveTargets =
        remember(moveMode, folderId, displayed, availableFolders) {
            if (!moveMode) {
                emptyList()
            } else if (folderId == null) {
                displayed.filter { it.isFolder }
            } else {
                availableFolders
            }
        }
    val shownItems = if (moveMode) moveTargets else displayed

    val displayedIds = remember(displayed) { displayed.map { it.id } }
    var lastGridOrder by remember(folderId) { mutableStateOf(displayedIds) }
    SideEffect {
        if (displayedIds != lastGridOrder) {
            // Keep the viewport anchored by index during drag/drop so moving the first
            // visible item does not make LazyVerticalGrid jump the scroll after its key.
            if (!moveMode &&
                settings.displayMode == DisplayMode.GRID &&
                (dd.isActive || pendingOrder != null || pendingHiddenIds.isNotEmpty())
            ) {
                val maxIdx = (displayedIds.size - 1).coerceAtLeast(0)
                gridState.requestScrollToItem(
                    gridState.firstVisibleItemIndex.coerceAtMost(maxIdx),
                    gridState.firstVisibleItemScrollOffset,
                )
            }
            lastGridOrder = displayedIds
        }
    }

    fun clearDragUiState() {
        previewIndex = null
        folderTargetId = null
        mergeArmed = false
        edgeHoverSlot = null
    }

    fun syncGridSlots(layoutInfo: LazyGridLayoutInfo = gridState.layoutInfo): Boolean {
        val bounds = listBounds ?: return false
        val originX = bounds.left + with(density) { 16.dp.toPx() }
        val originY = bounds.top - layoutInfo.viewportStartOffset
        val visible = layoutInfo.visibleItemsInfo
        val visibleIndices = HashSet<Int>(visible.size)
        var changed = false
        for (itemInfo in visible) {
            visibleIndices.add(itemInfo.index)
            val left = originX + itemInfo.offset.x
            val top = originY + itemInfo.offset.y
            val rect = Rect(left, top, left + itemInfo.size.width, top + itemInfo.size.height)
            if (dd.slotRects[itemInfo.index] != rect) {
                dd.slotRects[itemInfo.index] = rect
                changed = true
            }
        }
        if (dd.slotRects.keys.removeAll { it !in visibleIndices }) {
            changed = true
        }
        return changed
    }

    fun itemIndexAt(localOffset: Offset): Int? =
        when (settings.displayMode) {
            DisplayMode.GRID -> {
                val layoutInfo = gridState.layoutInfo
                val visibleItems = layoutInfo.visibleItemsInfo
                if (visibleItems.isEmpty()) {
                    null
                } else {
                    val contentX = localOffset.x - with(density) { 16.dp.toPx() }
                    val contentY = localOffset.y + layoutInfo.viewportStartOffset
                    val hit =
                        visibleItems.firstOrNull { item ->
                            contentX >= item.offset.x &&
                                contentX <= item.offset.x + item.size.width &&
                                contentY >= item.offset.y &&
                                contentY <= item.offset.y + item.size.height
                        } ?: visibleItems.minByOrNull { item ->
                            val cx = item.offset.x + item.size.width / 2f
                            val cy = item.offset.y + item.size.height / 2f
                            val dx = contentX - cx
                            val dy = contentY - cy
                            dx * dx + dy * dy
                        }
                    hit?.index
                }
            }
            DisplayMode.STACK -> {
                stackState.indexAtY(localOffset.y)
            }
        }

    fun applyDragSelectAt(localOffset: Offset) {
        val startIndex = dragSelectStartIndex
        if (startIndex == -1) return
        val currentList = currentItemsState.value
        if (currentList.isEmpty()) return
        val rawIdx = itemIndexAt(localOffset) ?: return
        val currIndex = rawIdx.coerceIn(0, currentList.lastIndex)
        val clampedStart = startIndex.coerceIn(0, currentList.lastIndex)
        val minIdx = min(clampedStart, currIndex)
        val maxIdx = max(clampedStart, currIndex)

        val rangeIds =
            currentList
                .subList(minIdx, min(maxIdx + 1, currentList.size))
                .map { it.id }
                .toSet()

        selectedIds =
            initialSelectedBeforeDrag.toMutableSet().apply {
                for (id in rangeIds) {
                    if (id in initialSelectedBeforeDrag) {
                        remove(id)
                    } else {
                        add(id)
                    }
                }
            }
    }

    val currentInSelectionMode = rememberUpdatedState(inSelectionMode)
    val currentMoveMode = rememberUpdatedState(moveMode)
    val currentSelectedIds = rememberUpdatedState(selectedIds)
    val currentItemIndexAt = rememberUpdatedState(::itemIndexAt)
    val currentApplyDragSelect = rememberUpdatedState(::applyDragSelectAt)

    LaunchedEffect(dd.isActive, items.size, settings.displayMode) {
        if (!dd.isActive) {
            if (settings.displayMode == DisplayMode.GRID) {
                dd.slotRects.clear()
            } else {
                dd.slotRects.keys.removeAll { it >= items.size }
            }
            clearDragUiState()
        }
    }

    fun evaluateTarget() {
        val draggedId = dd.draggingId ?: return
        val liveItems = currentItemsState.value
        val d = liveItems.firstOrNull { it.id == draggedId } ?: return
        val origIndex = liveItems.indexOfFirst { it.id == draggedId }.takeIf { it >= 0 } ?: return
        val curPreview = previewIndex ?: origIndex
        if (dd.overAppBar) {
            folderTargetId = null
            mergeArmed = false
            edgeHoverSlot = null
            previewIndex = origIndex
            return
        }
        // Derive the visual order directly from curPreview so back-to-back events
        // before recomposition never read a stale list.
        val curDisplayed = moveToIndex(liveItems, draggedId, curPreview)
        val activeSlot =
            folderTargetId?.let { fid -> curDisplayed.indexOfFirst { it.id == fid }.takeIf { it >= 0 } } ?: curPreview
        val hitSlot = dd.slotAt(dd.dragCenter, activeSlot) ?: return
        if (hitSlot !in curDisplayed.indices) return
        val targetItem = curDisplayed[hitSlot]

        if (hitSlot == curPreview || targetItem.id == draggedId) {
            folderTargetId = null
            mergeArmed = false
            edgeHoverSlot = null
            return
        }

        // Inside a folder or dragging a folder: no folder nesting, always live-reorder.
        if (folderId != null || d.isFolder) {
            folderTargetId = null
            mergeArmed = false
            edgeHoverSlot = null
            previewIndex = hitSlot
            return
        }

        // Root card over another card or folder: center holds for folder merge/drop;
        // far side or edge dwell slides the target out of the way to reorder.
        val hitRect = dd.slotRects[hitSlot] ?: return
        val mergeRect = insetRect(hitRect, MERGE_INSET_FRACTION)
        val p = dd.dragCenter
        if (mergeRect.contains(p)) {
            edgeHoverSlot = null
            if (folderTargetId != targetItem.id) {
                folderTargetId = targetItem.id
                mergeArmed = targetItem.isFolder
            }
            return
        }

        val curRect = dd.slotRects[curPreview]
        val beyondCenter =
            curRect == null ||
                (
                    (p.x - hitRect.center.x) * (hitRect.center.x - curRect.center.x) +
                        (p.y - hitRect.center.y) * (hitRect.center.y - curRect.center.y)
                ) > 0f
        if (beyondCenter) {
            folderTargetId = null
            mergeArmed = false
            edgeHoverSlot = null
            previewIndex = hitSlot
        } else {
            folderTargetId = null
            mergeArmed = false
            edgeHoverSlot = hitSlot
        }
    }

    val currentEvaluateTarget by rememberUpdatedState { evaluateTarget() }

    LaunchedEffect(dd.isActive, settings.displayMode) {
        if (!dd.isActive || settings.displayMode != DisplayMode.GRID) return@LaunchedEffect
        // Derive grid slots directly from LazyGridLayoutInfo so animateItem() and
        // auto-scroll never shift or freeze slot rects at stale animated bounds.
        snapshotFlow { gridState.layoutInfo }
            .collect {
                if (syncGridSlots(it)) currentEvaluateTarget()
            }
    }

    LaunchedEffect(dd.draggingId) {
        if (dd.draggingId == null) return@LaunchedEffect
        snapshotFlow { Triple(dd.dragCenter, dd.overAppBar, dd.slotRects.size) }
            .collect { currentEvaluateTarget() }
    }

    // Folder merge: hovering steadily inside the target card's center arms merge mode; releasing creates the folder.
    val tolerancePx = with(density) { 14.dp.toPx() }
    LaunchedEffect(dd.draggingId, folderTargetId) {
        val draggedId = dd.draggingId ?: return@LaunchedEffect
        val targetId = folderTargetId ?: return@LaunchedEffect
        val w = wallet ?: return@LaunchedEffect
        val d = w.card(draggedId) ?: return@LaunchedEffect
        val t = w.card(targetId) ?: return@LaunchedEffect
        if (folderId != null || targetId == draggedId || d.isFolder || t.isFolder || dd.overAppBar || mergeArmed) {
            return@LaunchedEffect
        }
        var anchor = dd.dragCenter
        var lastMoveMs = System.currentTimeMillis()
        while (dd.draggingId == draggedId && folderTargetId == targetId && !mergeArmed) {
            if (!dd.overAppBar) {
                if (movedBeyond(anchor, dd.dragCenter, tolerancePx)) {
                    anchor = dd.dragCenter
                    lastMoveMs = System.currentTimeMillis()
                } else if (System.currentTimeMillis() - lastMoveMs >= FOLDER_HOVER_MS) {
                    mergeArmed = true
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    break
                }
            } else {
                lastMoveMs = System.currentTimeMillis()
            }
            delay(16)
        }
    }

    // Dwell on a near edge outside the merge zone slides the target out of the way.
    LaunchedEffect(dd.draggingId, edgeHoverSlot) {
        val slot = edgeHoverSlot ?: return@LaunchedEffect
        delay(EDGE_DWELL_MS)
        if (dd.draggingId != null && edgeHoverSlot == slot && !dd.overAppBar) {
            previewIndex = slot
            edgeHoverSlot = null
        }
    }

    // Auto-scroll while dragging near the list edges.
    LaunchedEffect(dd.draggingId) {
        val threshold = with(density) { 72.dp.toPx() }
        val maxSpeedPxPerSec = with(density) { 1600.dp.toPx() }
        var lastFrameNanos = 0L
        while (dd.isActive) {
            val frameNanos = withFrameNanos { it }
            val dt =
                if (lastFrameNanos == 0L) {
                    0f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
            lastFrameNanos = frameNanos
            val bounds = listBounds
            if (dt > 0f && bounds != null && !dd.overAppBar) {
                val y = dd.dragCenter.y
                val speed =
                    when {
                        y < bounds.top + threshold -> {
                            -maxSpeedPxPerSec * ((bounds.top + threshold - y) / threshold).coerceIn(0.25f, 1f)
                        }
                        y > bounds.bottom - threshold -> {
                            maxSpeedPxPerSec *
                                ((y - (bounds.bottom - threshold)) / threshold).coerceIn(
                                    0.25f,
                                    1f,
                                )
                        }
                        else -> {
                            0f
                        }
                    }
                val delta = speed * dt
                if (delta != 0f) {
                    when (settings.displayMode) {
                        DisplayMode.GRID -> {
                            val scrolled = gridState.scrollBy(delta)
                            if (scrolled != 0f) {
                                syncGridSlots(gridState.layoutInfo)
                                currentEvaluateTarget()
                            }
                        }
                        DisplayMode.STACK -> {
                            val before = stackState.containerScrollPx
                            stackState.applyScrollDelta(delta)
                            val scrolled = stackState.containerScrollPx - before
                            if (scrolled != 0f) {
                                dd.shiftSlots(Offset(0f, -scrolled))
                                currentEvaluateTarget()
                            }
                        }
                    }
                }
            }
        }
    }

    // Auto-scroll while drag-selecting near the list edges.
    LaunchedEffect(isDragSelecting) {
        if (!isDragSelecting) return@LaunchedEffect
        val threshold = with(density) { 72.dp.toPx() }
        val maxSpeedPxPerSec = with(density) { 1600.dp.toPx() }
        var lastFrameNanos = 0L
        while (isDragSelecting) {
            val frameNanos = withFrameNanos { it }
            val dt =
                if (lastFrameNanos == 0L) {
                    0f
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                }
            lastFrameNanos = frameNanos
            val offset = dragSelectPointerOffset
            val bounds = listBounds
            if (dt > 0f && offset != null && bounds != null) {
                val y = offset.y
                val speed =
                    when {
                        y < threshold -> {
                            -maxSpeedPxPerSec * ((threshold - y) / threshold).coerceIn(0.25f, 1f)
                        }
                        y > bounds.height - threshold -> {
                            maxSpeedPxPerSec *
                                ((y - (bounds.height - threshold)) / threshold).coerceIn(
                                    0.25f,
                                    1f,
                                )
                        }
                        else -> {
                            0f
                        }
                    }
                val delta = speed * dt
                if (delta != 0f) {
                    val scrolled =
                        when (settings.displayMode) {
                            DisplayMode.GRID -> {
                                gridState.scrollBy(delta)
                            }
                            DisplayMode.STACK -> {
                                val before = stackState.containerScrollPx
                                stackState.applyScrollDelta(delta)
                                stackState.containerScrollPx - before
                            }
                        }
                    if (scrolled != 0f) {
                        currentApplyDragSelect.value(offset)
                    }
                }
            }
        }
    }

    val overAppBar = folderId != null && dd.isActive && dd.overAppBar
    LaunchedEffect(overAppBar) {
        if (overAppBar) hapticTick(haptics)
    }

    fun handleDrop(result: DragResult<Long>) {
        // Drops apply to the live persisted order; a list captured by an earlier
        // recomposition can lag behind and swallow the change.
        val dropPreviewIndex = previewIndex
        val dropFolderTargetId = folderTargetId
        val dropMergeArmed = mergeArmed
        clearDragUiState()

        if (!result.moved) {
            selectedIds = setOf(result.draggedId)
            return
        }

        val data = container.wallet.state.value ?: return
        val d = data.card(result.draggedId) ?: return
        // Drops run in the application scope on Main so closing this screen right
        // after a drop cannot cancel the write, while Compose state stays main-thread bound.
        if (folderId != null && result.overAppBar) {
            pendingHiddenIds = pendingHiddenIds + result.draggedId
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                try {
                    container.wallet.moveCard(result.draggedId, null, Int.MAX_VALUE)
                } finally {
                    pendingHiddenIds = pendingHiddenIds - result.draggedId
                }
            }
            leaveFolderOnce()
            return
        }
        val targetCard = dropFolderTargetId?.let { data.card(it) }?.takeIf { it.id != d.id }
        if (targetCard != null && !d.isFolder && targetCard.isFolder && targetCard.folderId == d.folderId) {
            pendingHiddenIds = pendingHiddenIds + result.draggedId
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                try {
                    container.wallet.moveCard(result.draggedId, targetCard.id, Int.MAX_VALUE)
                } finally {
                    pendingHiddenIds = pendingHiddenIds - result.draggedId
                }
            }
            return
        }
        if (targetCard != null && dropMergeArmed && folderId == null && !d.isFolder && !targetCard.isFolder) {
            pendingHiddenIds = pendingHiddenIds + result.draggedId
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                val created =
                    try {
                        container.wallet.createFolderFromDrag(result.draggedId, targetCard.id)
                    } finally {
                        pendingHiddenIds = pendingHiddenIds - result.draggedId
                    }
                if (created != null) snackbar.showSnackbar(context.getString(R.string.folder_created))
            }
            return
        }
        val current = data.itemsIn(folderId)
        val targetSlot =
            if (targetCard != null) {
                moveToIndex(currentItemsState.value, result.draggedId, dropPreviewIndex)
                    .indexOfFirst { it.id == targetCard.id }
                    .takeIf { it >= 0 }
            } else {
                dropPreviewIndex
            }
        val order = moveToIndex(current, result.draggedId, targetSlot).map { it.id }
        if (order != current.map { it.id }) {
            pendingOrder = order
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                try {
                    container.wallet.reorder(folderId, order)
                } finally {
                    if (pendingOrder == order) pendingOrder = null
                }
            }
        }
    }

    fun moveSelectedTo(targetFolderId: Long?) {
        val ids = selectedIds
        moveMode = false
        selectedIds = emptySet()
        container.applicationScope.launch(Dispatchers.Main.immediate) {
            val dissolved = container.wallet.moveCards(ids, targetFolderId)
            if (folderId != null && folderId in dissolved) leaveFolderOnce()
        }
    }

    fun handleAdd(action: AddAction) {
        when (action) {
            AddAction.TAKE_PHOTO -> photoActions.takePhoto()
            AddAction.PICK_FILE -> photoActions.pickFile()
            AddAction.GENERATE -> showGenerate = true
        }
    }

    val selectedItems = items.filter { it.id in selectedIds }
    val allSelectedCards = selectedItems.isNotEmpty() && selectedItems.all { !it.isFolder }
    val allSelectedFolders = selectedItems.isNotEmpty() && selectedItems.all { it.isFolder }
    val canMoveToFolder = allSelectedCards && (folderId != null || availableFolders.isNotEmpty())
    val draggingInFolder = folderId != null && dd.isActive

    // Wrap Scaffold in the drag-drop root so the floating ghost renders above the TopAppBar without clipping.
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .dragDropRoot(dd),
    ) {
        Scaffold(
            topBar = {
                val barModifier =
                    if (folderId != null) Modifier.onGloballyPositioned { dd.updateAppBarBounds(it.boundsInWindow()) } else Modifier
                when {
                    draggingInFolder -> {
                        TopAppBar(
                            title = {
                                Text(
                                    text = stringResource(R.string.remove_from_folder),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            colors =
                                TopAppBarDefaults.topAppBarColors(
                                    containerColor =
                                        if (overAppBar) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        },
                                    titleContentColor =
                                        if (overAppBar) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                ),
                            modifier = barModifier,
                        )
                    }
                    moveMode && folderId != null -> {
                        TopAppBar(
                            navigationIcon = {
                                TooltipIconButton(
                                    onClick = { moveMode = false },
                                    tooltip = stringResource(R.string.back),
                                ) {
                                    Icon(arrow_back, contentDescription = stringResource(R.string.back))
                                }
                            },
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = folder_off,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.move_to_main_screen_action),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            colors =
                                TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                            modifier = barModifier.clickable { moveSelectedTo(null) },
                        )
                    }
                    moveMode -> {
                        TopAppBar(
                            navigationIcon = {
                                TooltipIconButton(
                                    onClick = { moveMode = false },
                                    tooltip = stringResource(R.string.back),
                                ) {
                                    Icon(arrow_back, contentDescription = stringResource(R.string.back))
                                }
                            },
                            title = {
                                Text(
                                    text = stringResource(R.string.move_to_folder_prompt),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = barModifier,
                        )
                    }
                    showSelectionUi -> {
                        TopAppBar(
                            navigationIcon = {
                                TooltipIconButton(
                                    onClick = { selectedIds = emptySet() },
                                    tooltip = stringResource(R.string.back),
                                ) {
                                    Icon(arrow_back, contentDescription = stringResource(R.string.back))
                                }
                            },
                            title = {
                                Text(
                                    text = stringResource(R.string.selected_count, selectedIds.size),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            actions = {
                                if (canSelectRange) {
                                    TooltipIconButton(
                                        onClick = {
                                            val minIdx = rangeIndices.first()
                                            val maxIdx = rangeIndices.last()
                                            val rangeIds = items.subList(minIdx, maxIdx + 1).map { it.id }.toSet()
                                            selectedIds = selectedIds + rangeIds
                                        },
                                        tooltip = stringResource(R.string.selection_select_range),
                                    ) {
                                        Icon(
                                            imageVector = playlist_add_check,
                                            contentDescription = stringResource(R.string.selection_select_range),
                                        )
                                    }
                                }
                            },
                            modifier = barModifier,
                        )
                    }
                    else -> {
                        CenterAlignedTopAppBar(
                            title = {
                                if (folderId != null && folder != null) {
                                    EditableAppBarTitle(
                                        state = titleEdit,
                                        rawTitle = folder.name,
                                        displayTitle = folder.name.ifBlank { stringResource(R.string.folder_default_name) },
                                        placeholder = stringResource(R.string.folder_default_name),
                                        showEditIcon = true,
                                    )
                                } else {
                                    Text(
                                        text = stringResource(R.string.app_name),
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            },
                            navigationIcon = {
                                if (folderId != null) {
                                    TooltipIconButton(
                                        onClick = {
                                            if (titleEdit.editing) titleEdit.cancel() else leaveFolderOnce()
                                        },
                                        tooltip = stringResource(R.string.tooltip_back),
                                    ) {
                                        Icon(arrow_back, contentDescription = stringResource(R.string.back))
                                    }
                                } else {
                                    Box {
                                        TooltipIconButton(
                                            onClick = { modeMenu = true },
                                            tooltip = stringResource(R.string.tooltip_view_mode),
                                        ) {
                                            Icon(
                                                viewModeIcon(settings.displayMode, liveGridColumns),
                                                contentDescription = stringResource(R.string.tooltip_view_mode),
                                            )
                                        }
                                        AppDropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                                            AppDropdownMenuItem(
                                                text = stringResource(R.string.view_mode_list),
                                                selected = settings.displayMode == DisplayMode.GRID && liveGridColumns == 1,
                                                leadingIcon = view_list,
                                                onClick = {
                                                    modeMenu = false
                                                    scope.launch {
                                                        if (liveGridColumns != 1) {
                                                            liveGridColumns = 1
                                                            container.settings.setGridColumns(isLandscape, 1)
                                                        }
                                                        if (settings.displayMode != DisplayMode.GRID) {
                                                            container.settings.setDisplayMode(DisplayMode.GRID)
                                                        }
                                                    }
                                                },
                                            )
                                            AppDropdownMenuItem(
                                                text = stringResource(R.string.view_mode_grid),
                                                selected = settings.displayMode == DisplayMode.GRID && liveGridColumns > 1,
                                                leadingIcon = grid_view,
                                                onClick = {
                                                    modeMenu = false
                                                    scope.launch {
                                                        if (liveGridColumns == 1) {
                                                            liveGridColumns = 2
                                                            container.settings.setGridColumns(isLandscape, 2)
                                                        }
                                                        if (settings.displayMode != DisplayMode.GRID) {
                                                            container.settings.setDisplayMode(DisplayMode.GRID)
                                                        }
                                                    }
                                                },
                                            )
                                            AppDropdownMenuItem(
                                                text = stringResource(R.string.view_mode_stack),
                                                selected = settings.displayMode == DisplayMode.STACK,
                                                leadingIcon = view_agenda,
                                                onClick = {
                                                    modeMenu = false
                                                    scope.launch { container.settings.setDisplayMode(DisplayMode.STACK) }
                                                },
                                            )
                                        }
                                    }
                                }
                            },
                            actions = {
                                if (folderId == null) {
                                    TooltipIconButton(onClick = onOpenSettings, tooltip = stringResource(R.string.tooltip_settings)) {
                                        Icon(settings_icon, contentDescription = stringResource(R.string.tooltip_settings))
                                    }
                                }
                            },
                            modifier = barModifier,
                        )
                    }
                }
            },
            floatingActionButton = {
                when {
                    moveMode -> {}
                    showSelectionUi -> {
                        SelectionToolbar(
                            showDissolve = folderId == null && allSelectedFolders,
                            showMove = canMoveToFolder,
                            showCreateFolder = folderId == null && allSelectedCards,
                            onDissolve = {
                                val ids = selectedIds
                                selectedIds = emptySet()
                                container.applicationScope.launch {
                                    container.wallet.dissolveFolders(ids)
                                }
                            },
                            onMove = { moveMode = true },
                            onCreateFolder = { showCreateFolder = true },
                            onDelete = { confirmDeleteSelected = true },
                        )
                    }
                    items.isNotEmpty() -> {
                        AddFabMenu(tooltip = stringResource(R.string.tooltip_add_card), onAction = { handleAdd(it) })
                    }
                }
            },
            snackbarHost = { AppSnackbarHost(snackbar) },
            containerColor = MaterialTheme.colorScheme.surface,
        ) { padding ->
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(padding),
            ) {
                if (wallet != null && !moveMode && items.isEmpty()) EmptyState(onAction = { handleAdd(it) })

                val contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)
                val listModifier =
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { listBounds = it.boundsInWindow() }
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                if (!currentInSelectionMode.value || currentMoveMode.value) return@awaitEachGesture
                                val drag = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                                if (!currentInSelectionMode.value || currentMoveMode.value) return@awaitEachGesture
                                val startIndex = currentItemIndexAt.value(drag.position) ?: return@awaitEachGesture
                                val startList = currentItemsState.value
                                if (startIndex !in startList.indices) return@awaitEachGesture

                                hapticTick(haptics)
                                dragSelectStartIndex = startIndex
                                initialSelectedBeforeDrag = currentSelectedIds.value
                                isDragSelecting = true
                                dragSelectPointerOffset = drag.position
                                currentApplyDragSelect.value(drag.position)

                                try {
                                    while (true) {
                                        // Consume in Initial pass so inner clickables and scrollables cancel.
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == drag.id }
                                        if (change == null || !change.pressed) {
                                            change?.consume()
                                            break
                                        }
                                        dragSelectPointerOffset = change.position
                                        currentApplyDragSelect.value(change.position)
                                        event.changes.forEach { it.consume() }
                                    }
                                } finally {
                                    dragSelectStartIndex = -1
                                    initialSelectedBeforeDrag = emptySet()
                                    isDragSelecting = false
                                    dragSelectPointerOffset = null
                                }
                            }
                        }
                val data = wallet
                // An empty scrollable list still occupies this box and wins hit testing,
                // which would swallow taps on the empty-state buttons underneath it.
                if (data != null && moveMode && shownItems.isEmpty() && folderId != null) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = folder_off,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = stringResource(R.string.move_only_main_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(20.dp))
                        FilledTonalButton(onClick = { moveSelectedTo(null) }) {
                            Text(stringResource(R.string.move_to_main_screen_action))
                        }
                    }
                } else if (data != null && shownItems.isNotEmpty()) {
                    CompositionLocalProvider(LocalViewConfiguration provides activeViewConfig) {
                        when (settings.displayMode) {
                            DisplayMode.GRID -> {
                                LazyVerticalGrid(
                                    columns = GridCells.Fixed(liveGridColumns),
                                    state = gridState,
                                    contentPadding = contentPadding,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier =
                                        listModifier.pointerInput(isLandscape, maxGridColumns) {
                                            awaitEachGesture {
                                                var zoomAccum = 1f
                                                var prevSpan = 0f
                                                var pinching = false
                                                while (true) {
                                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                                    if (dd.isActive || isDragSelecting) {
                                                        pinching = false
                                                        prevSpan = 0f
                                                        zoomAccum = 1f
                                                        if (event.changes.none { it.pressed }) break
                                                        continue
                                                    }
                                                    val pressed = event.changes.filter { it.pressed }
                                                    if (pressed.isEmpty()) break
                                                    if (pressed.size >= 2) {
                                                        val p1 = pressed[0].position
                                                        val p2 = pressed[1].position
                                                        val span = hypot(p1.x - p2.x, p1.y - p2.y)
                                                        if (!pinching) {
                                                            if (span > 0f) {
                                                                pinching = true
                                                                prevSpan = span
                                                                zoomAccum = 1f
                                                            }
                                                        } else if (prevSpan > 0f && span > 0f) {
                                                            val factor = span / prevSpan
                                                            prevSpan = span
                                                            zoomAccum *= factor
                                                            if (zoomAccum <= 0.80f) {
                                                                val next = (liveGridColumns + 1).coerceIn(MIN_GRID_COLUMNS, maxGridColumns)
                                                                if (next != liveGridColumns) {
                                                                    liveGridColumns = next
                                                                    hapticTick(haptics)
                                                                    scope.launch { container.settings.setGridColumns(isLandscape, next) }
                                                                }
                                                                zoomAccum = 1f
                                                            } else if (zoomAccum >= 1.25f) {
                                                                val next = (liveGridColumns - 1).coerceIn(MIN_GRID_COLUMNS, maxGridColumns)
                                                                if (next != liveGridColumns) {
                                                                    liveGridColumns = next
                                                                    hapticTick(haptics)
                                                                    scope.launch { container.settings.setGridColumns(isLandscape, next) }
                                                                }
                                                                zoomAccum = 1f
                                                            }
                                                        }
                                                        // Consume two-finger events so the grid does not scroll or start a drag mid-pinch.
                                                        pressed.forEach { it.consume() }
                                                    } else if (pinching) {
                                                        pinching = false
                                                        prevSpan = 0f
                                                        zoomAccum = 1f
                                                    }
                                                }
                                            }
                                        },
                                    content = {
                                        itemsIndexed(shownItems, key = { _, item -> item.id }) { index, item ->
                                            val meta = if (item.isFolder) folderMeta[item.id] else null
                                            Box(
                                                modifier = Modifier.animateItem().fillMaxWidth(),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Box(
                                                    modifier =
                                                        if (liveGridColumns == 1) {
                                                            Modifier.widthIn(max = 640.dp).fillMaxWidth()
                                                        } else {
                                                            Modifier.fillMaxWidth()
                                                        },
                                                ) {
                                                    TileItem(
                                                        item = item,
                                                        slotIndex = index,
                                                        trackSlots = false,
                                                        maxSlotHeightPx = null,
                                                        cover = if (item.isFolder) null else coversByCard[item.id],
                                                        folderCards = meta?.second.orEmpty(),
                                                        folderCardCount = if (item.isFolder) meta?.first ?: 0 else null,
                                                        photoFiles = container.wallet.photos,
                                                        dd = dd,
                                                        highlighted = folderTargetId == item.id && dd.draggingId != item.id,
                                                        cardNamesMode = settings.cardNamesMode,
                                                        topName = false,
                                                        selectionMode = showSelectionUi,
                                                        selected = !moveMode && item.id in selectedIds,
                                                        dragEnabled = !inSelectionMode && !moveMode && !isDragSelecting,
                                                        onClick = {
                                                            when {
                                                                moveMode -> {
                                                                    moveSelectedTo(item.id)
                                                                }
                                                                inSelectionMode -> {
                                                                    selectedIds =
                                                                        if (item.id in selectedIds) {
                                                                            selectedIds - item.id
                                                                        } else {
                                                                            selectedIds + item.id
                                                                        }
                                                                }
                                                                item.isFolder -> {
                                                                    onOpenFolder(item.id)
                                                                }
                                                                else -> {
                                                                    onOpenCard(item.id)
                                                                }
                                                            }
                                                        },
                                                        onDragStarted = {
                                                            syncGridSlots(gridState.layoutInfo)
                                                            previewIndex =
                                                                currentItemsState.value
                                                                    .indexOfFirst { it.id == item.id }
                                                                    .takeIf { it >= 0 }
                                                            hapticTick(haptics)
                                                        },
                                                        onDrop = { handleDrop(it) },
                                                        onCancel = { clearDragUiState() },
                                                    )
                                                }
                                            }
                                        }
                                    },
                                )
                            }
                            DisplayMode.STACK -> {
                                StackDeck(
                                    items = shownItems,
                                    stackState = stackState,
                                    dd = dd,
                                    coversByCard = coversByCard,
                                    folderMeta = folderMeta,
                                    photoFiles = container.wallet.photos,
                                    folderTargetId = folderTargetId,
                                    cardNamesMode = settings.cardNamesMode,
                                    selectionMode = showSelectionUi,
                                    selectedIds = if (moveMode) emptySet() else selectedIds,
                                    dragEnabled = !inSelectionMode && !moveMode && !isDragSelecting,
                                    scrollEnabled = !dd.isActive && !isDragSelecting && shownItems.size > 1,
                                    onItemClick = { item ->
                                        when {
                                            moveMode -> {
                                                moveSelectedTo(item.id)
                                            }
                                            inSelectionMode -> {
                                                selectedIds =
                                                    if (item.id in selectedIds) {
                                                        selectedIds - item.id
                                                    } else {
                                                        selectedIds + item.id
                                                    }
                                            }
                                            item.isFolder -> {
                                                onOpenFolder(item.id)
                                            }
                                            else -> {
                                                onOpenCard(item.id)
                                            }
                                        }
                                    },
                                    onDragStarted = { item ->
                                        previewIndex =
                                            currentItemsState.value
                                                .indexOfFirst { it.id == item.id }
                                                .takeIf { it >= 0 }
                                        hapticTick(haptics)
                                    },
                                    onDrop = { handleDrop(it) },
                                    onCancel = { clearDragUiState() },
                                    modifier = listModifier,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Ghost of the dragged card following the finger above the entire screen including the TopAppBar.
        val bounds = dd.draggedBounds
        val data = wallet
        if (dragged != null && bounds != null && data != null) {
            val root = dd.rootPositionInWindow
            val folderAction = !dragged.isFolder && folderTargetId != null && mergeArmed
            val ghostScale = if (folderAction || overAppBar) 0.92f else 1f
            Box(
                modifier =
                    Modifier
                        .zIndex(10f)
                        .graphicsLayer {
                            translationX = dd.dragCenter.x - dd.grabOffset.x - root.x
                            translationY = dd.dragCenter.y - dd.grabOffset.y - root.y
                            scaleX = ghostScale
                            scaleY = ghostScale
                        }.size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() }),
            ) {
                CardTile(
                    card = dragged,
                    cover = coversByCard[dragged.id],
                    folderCards = folderMeta[dragged.id]?.second.orEmpty(),
                    photoFiles = container.wallet.photos,
                    namesMode = settings.cardNamesMode,
                    topName = settings.displayMode == DisplayMode.STACK,
                    modifier = Modifier.fillMaxSize(),
                )
                if (folderAction || overAppBar) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        shadowElevation = 4.dp,
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                    ) {
                        Icon(
                            imageVector = if (overAppBar) folder_off else folder_icon,
                            contentDescription = null,
                            modifier = Modifier.padding(6.dp).size(18.dp),
                        )
                    }
                }
            }
        }
    }

    if (showGenerate) {
        GenerateCodeDialog(
            onDismiss = { showGenerate = false },
            showNameAndColor = true,
            onCreate = { name, content, format, appearance ->
                showGenerate = false
                container.applicationScope.launch(Dispatchers.Main.immediate) {
                    val id = container.wallet.addCard(name.orEmpty(), appearance.color, folderId, appearance)
                    container.wallet.addCode(id, content, format.name)
                    onOpenCard(id)
                }
            },
        )
    }

    ConfirmDestructiveDialog(
        visible = confirmDeleteSelected,
        title = stringResource(R.string.selection_delete_title),
        message =
            stringResource(
                if (selectedItems.any {
                        it.isFolder
                    }
                ) {
                    R.string.selection_delete_with_folders_message
                } else {
                    R.string.selection_delete_message
                },
                selectedIds.size,
            ),
        confirmText = stringResource(R.string.delete),
        dismissText = stringResource(R.string.cancel),
        onConfirm = {
            val ids = selectedIds
            confirmDeleteSelected = false
            selectedIds = emptySet()
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                val dissolved = container.wallet.deleteCards(ids)
                if (folderId != null && folderId in dissolved) leaveFolderOnce()
            }
        },
        onDismiss = { confirmDeleteSelected = false },
    )

    if (showCreateFolder) {
        val suggested = remember(wallet) { container.wallet.nextFolderName(wallet?.cards.orEmpty()) }
        CreateFolderDialog(
            initialName = suggested,
            onDismiss = { showCreateFolder = false },
            onCreate = { name ->
                val ids = selectedIds
                showCreateFolder = false
                selectedIds = emptySet()
                container.applicationScope.launch {
                    container.wallet.createFolderWithCards(name, ids)
                }
            },
        )
    }
}

@Stable
private class StackDeckState {
    var progress by mutableFloatStateOf(0f)
    var itemCount by mutableIntStateOf(0)
        private set
    var stepPx by mutableFloatStateOf(300f)
        private set
    var containerScrollPx by mutableFloatStateOf(0f)
        private set
    private var maxContainerScrollPx = 0f
    private var topPadPx = 0f
    private var cardHeightPx = 300f
    private var bandHeightPx = 100f

    fun updateGeometry(
        count: Int,
        step: Float,
        maxScroll: Float,
        topPad: Float,
        cardHeight: Float,
        bandHeight: Float,
    ) {
        itemCount = count
        stepPx = step.coerceAtLeast(1f)
        maxContainerScrollPx = maxScroll.coerceAtLeast(0f)
        topPadPx = topPad
        cardHeightPx = cardHeight.coerceAtLeast(1f)
        bandHeightPx = bandHeight.coerceAtLeast(1f)
        val maxProg = (count - 1).coerceAtLeast(0).toFloat()
        if (progress > maxProg) progress = maxProg
        containerScrollPx = computeContainerScroll(progress, count, maxContainerScrollPx)
    }

    fun indexAtY(localY: Float): Int? {
        if (itemCount <= 0) return null
        var curY = topPadPx - containerScrollPx
        for (index in 0 until itemCount) {
            val weight = (1f - abs(progress - index)).coerceIn(0f, 1f)
            val slotH = if (index == itemCount - 1) cardHeightPx else bandHeightPx + weight * (cardHeightPx - bandHeightPx)
            val bottom = curY + slotH
            if (localY <= bottom || index == itemCount - 1) {
                return index
            }
            curY = bottom
        }
        return itemCount - 1
    }

    fun applyScrollDelta(deltaPx: Float): Float {
        if (itemCount <= 1) return 0f
        val maxProg = (itemCount - 1).toFloat()
        val oldProg = progress
        val newProg = (oldProg + deltaPx / stepPx).coerceIn(0f, maxProg)
        val consumed = (newProg - oldProg) * stepPx
        progress = newProg
        containerScrollPx = computeContainerScroll(newProg, itemCount, maxContainerScrollPx)
        return consumed
    }

    private fun computeContainerScroll(
        prog: Float,
        count: Int,
        maxScroll: Float,
    ): Float {
        if (count <= 1 || maxScroll <= 0f) return 0f
        return (prog / (count - 1)) * maxScroll
    }
}

/**
 * Scrollable card deck: one card at a time expands to its full height while the
 * surrounding cards collapse into overlapping bands, snapping to the nearest card
 * on fling or release.
 */
@Composable
private fun StackDeck(
    items: List<Card>,
    stackState: StackDeckState,
    dd: DragDropState<Long>,
    coversByCard: Map<Long, Photo?>,
    folderMeta: Map<Long, Pair<Int, List<FolderCardPreview>>>,
    photoFiles: PhotoFiles,
    folderTargetId: Long?,
    cardNamesMode: CardNamesMode,
    selectionMode: Boolean,
    selectedIds: Set<Long>,
    dragEnabled: Boolean,
    scrollEnabled: Boolean,
    onItemClick: (Card) -> Unit,
    onDragStarted: (Card) -> Unit,
    onDrop: (DragResult<Long>) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val scrollableState = rememberScrollableState { delta -> stackState.applyScrollDelta(delta) }
    val decay = rememberSplineBasedDecay<Float>()
    val flingBehavior =
        remember(stackState, decay) {
            object : FlingBehavior {
                override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                    val count = stackState.itemCount
                    if (count <= 1) return initialVelocity
                    val step = stackState.stepPx
                    val startPx = stackState.progress * step
                    val maxPx = (count - 1) * step
                    val projectedPx = decay.calculateTargetValue(startPx, initialVelocity).coerceIn(0f, maxPx)
                    val targetIndex = (projectedPx / step).roundToInt().coerceIn(0, count - 1)
                    val targetPx = targetIndex * step
                    var last = startPx
                    var remainingVelocity = initialVelocity
                    animate(
                        initialValue = startPx,
                        targetValue = targetPx,
                        initialVelocity = initialVelocity,
                        animationSpec =
                            spring(
                                stiffness = Spring.StiffnessMediumLow,
                                dampingRatio = Spring.DampingRatioNoBouncy,
                            ),
                    ) { value, velocity ->
                        val delta = value - last
                        last = value
                        scrollBy(delta)
                        remainingVelocity = velocity
                    }
                    return remainingVelocity
                }
            }
        }

    BoxWithConstraints(
        modifier =
            modifier
                .clipToBounds()
                .scrollable(
                    state = scrollableState,
                    orientation = Orientation.Vertical,
                    reverseDirection = true,
                    enabled = scrollEnabled,
                    flingBehavior = flingBehavior,
                ),
    ) {
        val topPadPx = with(density) { 8.dp.toPx() }
        val bottomPadPx = with(density) { 96.dp.toPx() }
        val horizPadPx = with(density) { 16.dp.toPx() }
        val maxCardWidthPx = with(density) { 640.dp.toPx() }
        val bandPx = with(density) { STACK_BAND.toPx() }
        val viewportW = constraints.maxWidth.toFloat()
        val viewportH = constraints.maxHeight.toFloat()
        val cardW = minOf((viewportW - horizPadPx * 2).coerceAtLeast(1f), maxCardWidthPx)
        val cardH = cardW / CARD_RATIO
        val stepPx = (cardH * 0.65f).coerceAtLeast(bandPx)
        val totalH = topPadPx + (items.size - 1).coerceAtLeast(0) * bandPx + cardH + bottomPadPx
        val maxScroll = (totalH - viewportH).coerceAtLeast(0f)

        SideEffect {
            stackState.updateGeometry(items.size, stepPx, maxScroll, topPadPx, cardH, bandPx)
        }

        val prog = stackState.progress
        val draggedIndex = dd.draggingId?.let { id -> items.indexOfFirst { it.id == id } } ?: -1
        var curY = topPadPx - stackState.containerScrollPx

        Box(modifier = Modifier.fillMaxSize()) {
            for (index in items.indices) {
                val item = items[index]
                val weight = (1f - abs(prog - index)).coerceIn(0f, 1f)
                val slotH = if (index == items.lastIndex) cardH else bandPx + weight * (cardH - bandPx)
                val itemTop = curY
                val itemBottom = itemTop + cardH
                curY += slotH

                val visible = (index == draggedIndex) || (itemBottom > -bandPx && itemTop < viewportH + bandPx)
                if (!visible) continue

                val maxSlotHeightPx = if (index < items.lastIndex && weight < 0.5f) bandPx else null
                val meta = if (item.isFolder) folderMeta[item.id] else null

                key(item.id) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .offset { IntOffset(0, itemTop.roundToInt()) }
                                .padding(horizontal = 16.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(
                            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                            contentAlignment = Alignment.Center,
                        ) {
                            TileItem(
                                item = item,
                                slotIndex = index,
                                maxSlotHeightPx = maxSlotHeightPx,
                                cover = if (item.isFolder) null else coversByCard[item.id],
                                folderCards = meta?.second.orEmpty(),
                                folderCardCount = if (item.isFolder) meta?.first ?: 0 else null,
                                photoFiles = photoFiles,
                                dd = dd,
                                highlighted = folderTargetId == item.id && dd.draggingId != item.id,
                                cardNamesMode = cardNamesMode,
                                topName = true,
                                selectionMode = selectionMode,
                                selected = item.id in selectedIds,
                                dragEnabled = dragEnabled,
                                onClick = { onItemClick(item) },
                                onDragStarted = { onDragStarted(item) },
                                onDrop = onDrop,
                                onCancel = onCancel,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SelectionToolbar(
    showDissolve: Boolean,
    showMove: Boolean,
    showCreateFolder: Boolean,
    onDissolve: () -> Unit,
    onMove: () -> Unit,
    onCreateFolder: () -> Unit,
    onDelete: () -> Unit,
) {
    val hasSecondaryActions = showDissolve || showMove || showCreateFolder
    HorizontalFloatingToolbar(
        expanded = hasSecondaryActions,
        colors = FloatingToolbarDefaults.vibrantFloatingToolbarColors(),
        floatingActionButton = {
            TooltipBox(
                positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
                tooltip = { PlainTooltip { Text(stringResource(R.string.delete)) } },
                state = rememberTooltipState(),
            ) {
                FloatingToolbarDefaults.StandardFloatingActionButton(
                    onClick = onDelete,
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                ) {
                    Icon(imageVector = delete, contentDescription = stringResource(R.string.delete))
                }
            }
        },
    ) {
        if (showDissolve) {
            ToolbarIconButton(
                icon = folder_off,
                tooltip = stringResource(R.string.selection_dissolve_folder),
                onClick = onDissolve,
            )
        }
        if (showMove) {
            ToolbarIconButton(
                icon = drive_file_move,
                tooltip = stringResource(R.string.selection_move_to_folder),
                onClick = onMove,
            )
        }
        if (showCreateFolder) {
            ToolbarIconButton(
                icon = create_new_folder,
                tooltip = stringResource(R.string.selection_create_folder),
                onClick = onCreateFolder,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolbarIconButton(
    icon: ImageVector,
    tooltip: String,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Above),
        tooltip = { PlainTooltip { Text(tooltip) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick) {
            Icon(imageVector = icon, contentDescription = tooltip)
        }
    }
}

@Composable
private fun CreateFolderDialog(
    initialName: String,
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }
    AppDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.create_folder_title),
        confirm =
            DialogButton(
                text = stringResource(R.string.create_folder_confirm),
                onClick = { onCreate(name) },
            ),
        dismiss = DialogButton(text = stringResource(R.string.cancel)),
    ) {
        AppTextFieldDone(
            value = name,
            onValueChange = { name = it },
            onDone = { onCreate(name) },
            placeholder = stringResource(R.string.folder_default_name),
            inputModifier = Modifier.focusRequester(focusRequester),
        )
    }
}

private fun hapticTick(haptics: HapticFeedback) {
    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
}

private fun viewModeIcon(
    mode: DisplayMode,
    gridColumns: Int,
) = when (mode) {
    DisplayMode.GRID -> if (gridColumns == 1) view_list else grid_view
    DisplayMode.STACK -> view_agenda
}

private fun insetRect(
    rect: Rect,
    fraction: Float,
): Rect {
    val dx = rect.width * fraction
    val dy = rect.height * fraction
    return Rect(rect.left + dx, rect.top + dy, rect.right - dx, rect.bottom - dy)
}

internal fun moveToIndex(
    items: List<Card>,
    draggingId: Long?,
    targetIndex: Int?,
): List<Card> {
    if (draggingId == null || targetIndex == null) return items
    val dragged = items.firstOrNull { it.id == draggingId } ?: return items
    val currentIndex = items.indexOfFirst { it.id == draggingId }
    if (currentIndex < 0 || currentIndex == targetIndex) return items
    val base = items.filter { it.id != draggingId }.toMutableList()
    base.add(targetIndex.coerceIn(0, base.size), dragged)
    return base
}

@Composable
private fun TileItem(
    item: Card,
    slotIndex: Int,
    trackSlots: Boolean = true,
    maxSlotHeightPx: Float?,
    cover: Photo?,
    folderCards: List<FolderCardPreview>,
    folderCardCount: Int?,
    photoFiles: PhotoFiles,
    dd: DragDropState<Long>,
    highlighted: Boolean,
    cardNamesMode: CardNamesMode,
    topName: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
    dragEnabled: Boolean,
    onClick: () -> Unit,
    onDragStarted: () -> Unit,
    onDrop: (DragResult<Long>) -> Unit,
    onCancel: () -> Unit,
) {
    val count = folderCardCount?.let { n -> pluralStringResource(R.plurals.card_count, n, n) }
    val isDragged = dd.draggingId == item.id
    CardTile(
        card = item,
        cover = cover,
        folderCards = folderCards,
        photoFiles = photoFiles,
        countText = count,
        compactCountText = folderCardCount?.toString(),
        highlighted = highlighted,
        dimmed = isDragged,
        namesMode = cardNamesMode,
        topName = topName,
        selectionMode = selectionMode,
        selected = selected,
        onClick = onClick,
        modifier =
            Modifier
                .fillMaxWidth()
                .dragDropItem(
                    state = dd,
                    id = item.id,
                    slotIndex = slotIndex,
                    freezeSlotsWhileActive = true,
                    trackSlots = trackSlots,
                    maxSlotHeightPx = maxSlotHeightPx,
                    enabled = dragEnabled,
                    onDragStarted = onDragStarted,
                    onDrop = onDrop,
                    onCancel = onCancel,
                ).graphicsLayer { alpha = if (isDragged) 0.35f else 1f },
    )
}

@Composable
private fun EmptyState(onAction: (AddAction) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(credit_card_heart, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(64.dp))
        Spacer(Modifier.height(16.dp))
        Text(stringResource(R.string.empty_title), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(6.dp))
        Text(
            stringResource(R.string.empty_message),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        FilledTonalButton(onClick = { onAction(AddAction.TAKE_PHOTO) }, modifier = Modifier.fillMaxWidth()) {
            Icon(photo_camera, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.add_take_photo))
        }
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(onClick = { onAction(AddAction.PICK_FILE) }, modifier = Modifier.fillMaxWidth()) {
            Icon(image, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.add_pick_file))
        }
        Spacer(Modifier.height(8.dp))
        FilledTonalButton(onClick = { onAction(AddAction.GENERATE) }, modifier = Modifier.fillMaxWidth()) {
            Icon(qr_code_2, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.add_generate))
        }
    }
}
