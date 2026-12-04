package loyalty.card.wallet.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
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
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.DEFAULT_CARD_COLOR
import loyalty.card.wallet.data.DisplayMode
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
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
import loyalty.card.wallet.ui.icons.qr_code_2
import loyalty.card.wallet.ui.icons.view_agenda
import loyalty.card.wallet.ui.icons.view_list
import java.io.File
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
    val dd = rememberDragDropState<Long>()
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    var showGenerate by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    val photoActions = rememberPhotoActions(onReady = onPhotoReady)

    var selectedIds by remember(folderId) { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDeleteSelected by remember { mutableStateOf(false) }
    var showCreateFolder by remember { mutableStateOf(false) }
    var showMoveToFolder by remember { mutableStateOf(false) }
    var leftFolder by remember(folderId) { mutableStateOf(false) }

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

    LaunchedEffect(rawItems) {
        if (selectedIds.isNotEmpty()) {
            val valid = rawItems.map { it.id }.toSet()
            val filtered = selectedIds.intersect(valid)
            if (filtered != selectedIds) selectedIds = filtered
        }
    }

    val inSelectionMode = selectedIds.isNotEmpty()
    BackHandler(enabled = inSelectionMode) { selectedIds = emptySet() }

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

    fun clearDragUiState() {
        previewIndex = null
        folderTargetId = null
        mergeArmed = false
        edgeHoverSlot = null
    }

    LaunchedEffect(dd.isActive, items.size) {
        if (!dd.isActive) {
            dd.slotRects.keys.removeAll { it >= items.size }
            clearDragUiState()
        }
    }

    fun evaluateTarget() {
        val draggedId = dd.draggingId ?: return
        val d = items.firstOrNull { it.id == draggedId } ?: return
        val origIndex = items.indexOfFirst { it.id == draggedId }.takeIf { it >= 0 } ?: return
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
        val curDisplayed = moveToIndex(items, draggedId, curPreview)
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

    val currentEvaluateTarget by rememberUpdatedState(::evaluateTarget)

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
        val step = with(density) { 14.dp.toPx() }
        while (dd.isActive) {
            val bounds = listBounds
            if (bounds != null && !dd.overAppBar) {
                val y = dd.dragCenter.y
                val delta =
                    when {
                        y < bounds.top + threshold -> -step * ((bounds.top + threshold - y) / threshold).coerceIn(0.2f, 1f)
                        y > bounds.bottom - threshold -> step * ((y - (bounds.bottom - threshold)) / threshold).coerceIn(0.2f, 1f)
                        else -> 0f
                    }
                if (delta != 0f) {
                    val state = if (settings.displayMode == DisplayMode.GRID) gridState else listState
                    val scrolled = state.scrollBy(delta)
                    if (scrolled != 0f) {
                        dd.shiftSlots(Offset(0f, -scrolled))
                        currentEvaluateTarget()
                    }
                }
            }
            delay(16)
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
                moveToIndex(items, result.draggedId, dropPreviewIndex)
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
    val availableFolders =
        remember(wallet, folderId) {
            wallet
                ?.cards
                ?.filter { it.isFolder && it.id != folderId }
                ?.sortedBy { it.sortIndex }
                .orEmpty()
        }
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
                    inSelectionMode -> {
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
                                                viewModeIcon(settings.displayMode),
                                                contentDescription = stringResource(R.string.tooltip_view_mode),
                                            )
                                        }
                                        AppDropdownMenu(expanded = modeMenu, onDismissRequest = { modeMenu = false }) {
                                            DisplayMode.entries.forEach { mode ->
                                                AppDropdownMenuItem(
                                                    text = stringResource(viewModeName(mode)),
                                                    selected = settings.displayMode == mode,
                                                    leadingIcon = viewModeIcon(mode),
                                                    onClick = {
                                                        modeMenu = false
                                                        scope.launch { container.settings.setDisplayMode(mode) }
                                                    },
                                                )
                                            }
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
                    inSelectionMode -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (folderId == null && allSelectedFolders) {
                                SelectionFab(
                                    icon = folder_off,
                                    tooltip = stringResource(R.string.selection_dissolve_folder),
                                    onClick = {
                                        val ids = selectedIds
                                        selectedIds = emptySet()
                                        container.applicationScope.launch {
                                            container.wallet.dissolveFolders(ids)
                                        }
                                    },
                                )
                            }
                            if (canMoveToFolder) {
                                SelectionFab(
                                    icon = drive_file_move,
                                    tooltip = stringResource(R.string.selection_move_to_folder),
                                    onClick = { showMoveToFolder = true },
                                )
                            }
                            if (folderId == null && allSelectedCards) {
                                SelectionFab(
                                    icon = create_new_folder,
                                    tooltip = stringResource(R.string.selection_create_folder),
                                    onClick = { showCreateFolder = true },
                                )
                            }
                            SelectionFab(
                                icon = delete,
                                tooltip = stringResource(R.string.delete),
                                containerColor = MaterialTheme.colorScheme.errorContainer,
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                onClick = { confirmDeleteSelected = true },
                            )
                        }
                    }
                    items.isNotEmpty() -> {
                        AddFabMenu(tooltip = stringResource(R.string.tooltip_add_card), onAction = ::handleAdd)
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
                if (wallet != null && items.isEmpty()) EmptyState(onAction = ::handleAdd)

                val contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp)
                val listModifier =
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { listBounds = it.boundsInWindow() }
                val data = wallet
                // An empty scrollable list still occupies this box and wins hit testing,
                // which would swallow taps on the empty-state buttons underneath it.
                if (data != null && items.isNotEmpty()) {
                    when (settings.displayMode) {
                        DisplayMode.GRID -> {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(settings.gridColumns),
                                state = gridState,
                                contentPadding = contentPadding,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = listModifier,
                                content = {
                                    itemsIndexed(displayed, key = { _, item -> item.id }) { index, item ->
                                        val meta = if (item.isFolder) folderMeta[item.id] else null
                                        Box(modifier = Modifier.animateItem()) {
                                            TileItem(
                                                item = item,
                                                slotIndex = index,
                                                maxSlotHeightPx = null,
                                                cover = if (item.isFolder) null else coversByCard[item.id],
                                                folderCards = meta?.second.orEmpty(),
                                                folderCardCount = if (item.isFolder) meta?.first ?: 0 else null,
                                                photoFiles = container.wallet.photos,
                                                dd = dd,
                                                highlighted = folderTargetId == item.id && dd.draggingId != item.id,
                                                showCardNames = settings.showCardNames,
                                                selectionMode = inSelectionMode,
                                                selected = item.id in selectedIds,
                                                onClick = {
                                                    if (inSelectionMode) {
                                                        selectedIds =
                                                            if (item.id in selectedIds) selectedIds - item.id else selectedIds + item.id
                                                    } else if (item.isFolder) {
                                                        onOpenFolder(item.id)
                                                    } else {
                                                        onOpenCard(item.id)
                                                    }
                                                },
                                                onDragStarted = {
                                                    previewIndex = items.indexOfFirst { it.id == item.id }.takeIf { it >= 0 }
                                                    hapticTick(haptics)
                                                },
                                                onDrop = ::handleDrop,
                                                onCancel = ::clearDragUiState,
                                            )
                                        }
                                    }
                                },
                            )
                        }
                        DisplayMode.LIST, DisplayMode.STACK -> {
                            val stack = settings.displayMode == DisplayMode.STACK
                            val bandPx = with(density) { STACK_BAND.toPx() }
                            LazyColumn(
                                state = listState,
                                contentPadding = contentPadding,
                                verticalArrangement = Arrangement.spacedBy(if (stack) 0.dp else 12.dp),
                                modifier = listModifier,
                            ) {
                                itemsIndexed(displayed, key = { _, item -> item.id }) { index, item ->
                                    val collapsed = stack && index < displayed.lastIndex
                                    val maxSlotHeightPx = if (collapsed) bandPx else null
                                    val meta = if (item.isFolder) folderMeta[item.id] else null
                                    Box(modifier = Modifier.animateItem()) {
                                        // Keep StackLayer in the tree across reorders so pointerInput is never disposed mid-drag.
                                        StackLayer(collapsed = collapsed) {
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
                                                    photoFiles = container.wallet.photos,
                                                    dd = dd,
                                                    highlighted = folderTargetId == item.id && dd.draggingId != item.id,
                                                    showCardNames = settings.showCardNames,
                                                    selectionMode = inSelectionMode,
                                                    selected = item.id in selectedIds,
                                                    onClick = {
                                                        if (inSelectionMode) {
                                                            selectedIds =
                                                                if (item.id in selectedIds) {
                                                                    selectedIds - item.id
                                                                } else {
                                                                    selectedIds + item.id
                                                                }
                                                        } else if (item.isFolder) {
                                                            onOpenFolder(item.id)
                                                        } else {
                                                            onOpenCard(item.id)
                                                        }
                                                    },
                                                    onDragStarted = {
                                                        previewIndex = items.indexOfFirst { it.id == item.id }.takeIf { it >= 0 }
                                                        hapticTick(haptics)
                                                    },
                                                    onDrop = ::handleDrop,
                                                    onCancel = ::clearDragUiState,
                                                )
                                            }
                                        }
                                    }
                                }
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
                    showName = settings.showCardNames,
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
            initialColor = DEFAULT_CARD_COLOR,
            onCreate = { name, content, format, color ->
                showGenerate = false
                container.applicationScope.launch {
                    val id = container.wallet.addCard(name.orEmpty(), color, folderId)
                    container.wallet.addCode(id, content, format.name)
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

    if (showMoveToFolder) {
        MoveToFolderDialog(
            folders = availableFolders,
            folderCounts = folderMeta.mapValues { it.value.first },
            showMainScreen = folderId != null,
            onDismiss = { showMoveToFolder = false },
            onSelect = { targetFolderId ->
                val ids = selectedIds
                showMoveToFolder = false
                selectedIds = emptySet()
                container.applicationScope.launch(Dispatchers.Main.immediate) {
                    val dissolved = container.wallet.moveCards(ids, targetFolderId)
                    if (folderId != null && folderId in dissolved) leaveFolderOnce()
                }
            },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectionFab(
    icon: ImageVector,
    tooltip: String,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
) {
    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(showTooltip) {
        if (showTooltip) {
            delay(2500L)
            showTooltip = false
        }
    }
    Box {
        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = 6.dp,
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = onClick,
                        onLongClick = { showTooltip = true },
                        onLongClickLabel = tooltip,
                    ),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = icon, contentDescription = tooltip, modifier = Modifier.size(24.dp))
            }
        }
        if (showTooltip) {
            Popup(
                alignment = Alignment.TopCenter,
                onDismissRequest = { showTooltip = false },
                offset = IntOffset(0, -with(LocalDensity.current) { 40.dp.roundToPx() }),
            ) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 4.dp) {
                    Text(
                        text = tooltip,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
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

@Composable
private fun MoveToFolderDialog(
    folders: List<Card>,
    folderCounts: Map<Long, Int>,
    showMainScreen: Boolean,
    onDismiss: () -> Unit,
    onSelect: (Long?) -> Unit,
) {
    AppDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.move_to_folder_title),
        dismiss = DialogButton(text = stringResource(R.string.cancel)),
    ) {
        LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
            if (showMainScreen) {
                item(key = "root") {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSelect(null) }
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(folder_off, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.move_to_main_screen),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
            items(folders, key = { it.id }) { target ->
                val count = folderCounts[target.id] ?: 0
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(target.id) }
                            .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(folder_icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = target.name.ifBlank { stringResource(R.string.folder_default_name) },
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = pluralStringResource(R.plurals.card_count, count, count),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun hapticTick(haptics: HapticFeedback) {
    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
}

private fun viewModeIcon(mode: DisplayMode) =
    when (mode) {
        DisplayMode.LIST -> view_list
        DisplayMode.GRID -> grid_view
        DisplayMode.STACK -> view_agenda
    }

private fun viewModeName(mode: DisplayMode): Int =
    when (mode) {
        DisplayMode.LIST -> R.string.view_mode_list
        DisplayMode.GRID -> R.string.view_mode_grid
        DisplayMode.STACK -> R.string.view_mode_stack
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
    maxSlotHeightPx: Float?,
    cover: Photo?,
    folderCards: List<FolderCardPreview>,
    folderCardCount: Int?,
    photoFiles: PhotoFiles,
    dd: DragDropState<Long>,
    highlighted: Boolean,
    showCardNames: Boolean,
    selectionMode: Boolean,
    selected: Boolean,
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
        highlighted = highlighted,
        dimmed = isDragged,
        showName = showCardNames,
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
                    maxSlotHeightPx = maxSlotHeightPx,
                    enabled = !selectionMode,
                    onDragStarted = onDragStarted,
                    onDrop = onDrop,
                    onCancel = onCancel,
                ).graphicsLayer { alpha = if (isDragged) 0.35f else 1f },
    )
}

/** Reports only the top band of the card when [collapsed] so the next one overlaps it, like a stack of cards. */
@Composable
private fun StackLayer(
    collapsed: Boolean,
    content: @Composable () -> Unit,
) {
    Layout(content = { content() }, modifier = Modifier.fillMaxWidth()) { measurable, constraints ->
        val placeable =
            measurable.first().measure(
                if (collapsed) constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity) else constraints,
            )
        val height = if (collapsed) minOf(placeable.height, STACK_BAND.roundToPx()) else placeable.height
        layout(placeable.width, height) { placeable.place(0, 0) }
    }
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
