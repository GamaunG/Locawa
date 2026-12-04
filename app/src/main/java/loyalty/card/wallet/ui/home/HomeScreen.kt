package loyalty.card.wallet.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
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
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.DEFAULT_CARD_COLOR
import loyalty.card.wallet.data.DisplayMode
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.ui.components.AppDropdownMenu
import loyalty.card.wallet.ui.components.AppDropdownMenuItem
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.AppTextFieldDone
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.dnd.DragDropState
import loyalty.card.wallet.ui.dnd.DragResult
import loyalty.card.wallet.ui.dnd.dragDropItem
import loyalty.card.wallet.ui.dnd.dragDropRoot
import loyalty.card.wallet.ui.dnd.movedBeyond
import loyalty.card.wallet.ui.dnd.rememberDragDropState
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.check
import loyalty.card.wallet.ui.icons.credit_card_heart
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
    var editingTitle by remember { mutableStateOf(false) }
    // Title edits stay in a draft; the wallet is written only when editing is confirmed.
    var titleDraft by remember(folderId) { mutableStateOf("") }
    var modeMenu by remember { mutableStateOf(false) }
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    val photoActions = rememberPhotoActions(onReady = onPhotoReady)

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
                    sorted.size to sorted.take(4).map { coversByCard[it.id] }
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
            if (w != null && w.card(folderId) == null) onBack?.invoke()
        }
    }

    fun startTitleEdit() {
        titleDraft = folder?.name.orEmpty()
        editingTitle = true
    }

    fun commitTitle() {
        editingTitle = false
        val target = folder ?: return
        if (titleDraft != target.name) container.applicationScope.launch { container.wallet.renameCard(target.id, titleDraft) }
    }

    BackHandler(enabled = editingTitle) { editingTitle = false }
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
        val activeSlot =
            folderTargetId?.let { fid -> displayed.indexOfFirst { it.id == fid }.takeIf { it >= 0 } } ?: curPreview
        val hitSlot = dd.slotAt(dd.dragCenter, activeSlot) ?: return
        if (hitSlot !in displayed.indices) return
        val targetItem = displayed[hitSlot]

        if (hitSlot == curPreview) {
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

        // Hovering over an existing folder keeps the folder stationary and arms drop-into-folder.
        if (targetItem.isFolder) {
            folderTargetId = targetItem.id
            mergeArmed = true
            edgeHoverSlot = null
            return
        }

        // Root card over another card: center holds for folder merge; far side or edge dwell reorders live.
        val hitRect = dd.slotRects[hitSlot] ?: return
        val mergeRect = insetRect(hitRect, MERGE_INSET_FRACTION)
        val p = dd.dragCenter
        if (mergeRect.contains(p)) {
            edgeHoverSlot = null
            if (folderTargetId != targetItem.id) {
                folderTargetId = targetItem.id
                mergeArmed = false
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

    LaunchedEffect(dd.draggingId) {
        if (dd.draggingId == null) return@LaunchedEffect
        snapshotFlow { Triple(dd.dragCenter, dd.overAppBar, dd.slotRects.size) }
            .collect { evaluateTarget() }
    }

    // Folder merge: hovering steadily inside the target card's center arms merge mode; releasing creates the folder.
    val tolerancePx = with(density) { 14.dp.toPx() }
    LaunchedEffect(dd.draggingId, folderTargetId) {
        val draggedId = dd.draggingId ?: return@LaunchedEffect
        val targetId = folderTargetId ?: return@LaunchedEffect
        val w = wallet ?: return@LaunchedEffect
        val d = w.card(draggedId) ?: return@LaunchedEffect
        val t = w.card(targetId) ?: return@LaunchedEffect
        if (folderId != null || d.isFolder || t.isFolder || dd.overAppBar || mergeArmed) return@LaunchedEffect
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
                        evaluateTarget()
                    }
                }
            }
            delay(16)
        }
    }

    fun handleDrop(result: DragResult<Long>) {
        // Drops apply to the live persisted order; a list captured by an earlier
        // recomposition can lag behind and swallow the change.
        val dropPreviewIndex = previewIndex
        val dropFolderTargetId = folderTargetId
        val dropMergeArmed = mergeArmed
        clearDragUiState()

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
            onBack?.invoke()
            return
        }
        val targetCard = dropFolderTargetId?.let { data.card(it) }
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
                displayed.indexOfFirst { it.id == targetCard.id }.takeIf { it >= 0 }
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

    val draggingOverAppBar = folderId != null && dd.isActive

    Scaffold(
        topBar = {
            val barModifier =
                if (folderId != null) Modifier.onGloballyPositioned { dd.updateAppBarBounds(it.boundsInWindow()) } else Modifier
            val barColors =
                TopAppBarDefaults.topAppBarColors(
                    containerColor =
                        if (draggingOverAppBar) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    titleContentColor =
                        if (draggingOverAppBar) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                )
            if (draggingOverAppBar) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.remove_from_folder),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    colors = barColors,
                    modifier = barModifier,
                )
            } else {
                CenterAlignedTopAppBar(
                    title = {
                        if (editingTitle && folder != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                AppTextFieldDone(
                                    value = titleDraft,
                                    onValueChange = { titleDraft = it },
                                    onDone = { commitTitle() },
                                    placeholder = stringResource(R.string.folder_default_name),
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { commitTitle() },
                                ) { Icon(check, contentDescription = stringResource(R.string.done)) }
                            }
                        } else {
                            Text(
                                text = folder?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = if (folderId != null) Modifier.clickable { startTitleEdit() } else Modifier,
                            )
                        }
                    },
                    navigationIcon = {
                        if (folderId != null) {
                            TooltipIconButton(onClick = { onBack?.invoke() }, tooltip = stringResource(R.string.tooltip_back)) {
                                Icon(arrow_back, contentDescription = stringResource(R.string.back))
                            }
                        } else {
                            Box {
                                TooltipIconButton(onClick = { modeMenu = true }, tooltip = stringResource(R.string.tooltip_view_mode)) {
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
                        TooltipIconButton(onClick = onOpenSettings, tooltip = stringResource(R.string.tooltip_settings)) {
                            Icon(settings_icon, contentDescription = stringResource(R.string.tooltip_settings))
                        }
                    },
                    colors = barColors,
                    modifier = barModifier,
                )
            }
        },
        floatingActionButton = {
            if (items.isNotEmpty()) AddFabMenu(tooltip = stringResource(R.string.tooltip_add_card), onAction = ::handleAdd)
        },
        snackbarHost = { AppSnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .dragDropRoot(dd),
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
                                            folderCovers = meta?.second.orEmpty(),
                                            folderCardCount = if (item.isFolder) meta?.first ?: 0 else null,
                                            photoFiles = container.wallet.photos,
                                            dd = dd,
                                            highlighted = folderTargetId == item.id && dd.draggingId != item.id,
                                            showCardNames = settings.showCardNames,
                                            onOpenCard = onOpenCard,
                                            onOpenFolder = onOpenFolder,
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
                                        Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                            TileItem(
                                                item = item,
                                                slotIndex = index,
                                                maxSlotHeightPx = maxSlotHeightPx,
                                                cover = if (item.isFolder) null else coversByCard[item.id],
                                                folderCovers = meta?.second.orEmpty(),
                                                folderCardCount = if (item.isFolder) meta?.first ?: 0 else null,
                                                photoFiles = container.wallet.photos,
                                                dd = dd,
                                                highlighted = folderTargetId == item.id && dd.draggingId != item.id,
                                                showCardNames = settings.showCardNames,
                                                onOpenCard = onOpenCard,
                                                onOpenFolder = onOpenFolder,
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

            // Ghost of the dragged card following the finger.
            val bounds = dd.draggedBounds
            if (dragged != null && bounds != null && data != null) {
                val root = dd.rootPositionInWindow
                val folderAction = !dragged.isFolder && folderTargetId != null && mergeArmed
                Box(
                    modifier =
                        Modifier
                            .zIndex(10f)
                            .graphicsLayer {
                                translationX = dd.dragCenter.x - dd.grabOffset.x - root.x
                                translationY = dd.dragCenter.y - dd.grabOffset.y - root.y
                            }.size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() }),
                ) {
                    CardTile(
                        card = dragged,
                        cover = coversByCard[dragged.id],
                        folderCovers = folderMeta[dragged.id]?.second.orEmpty(),
                        photoFiles = container.wallet.photos,
                        showName = settings.showCardNames,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (folderAction) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            shadowElevation = 4.dp,
                            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
                        ) {
                            Icon(
                                imageVector = folder_icon,
                                contentDescription = null,
                                modifier = Modifier.padding(6.dp).size(18.dp),
                            )
                        }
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
    folderCovers: List<Photo?>,
    folderCardCount: Int?,
    photoFiles: PhotoFiles,
    dd: DragDropState<Long>,
    highlighted: Boolean,
    showCardNames: Boolean,
    onOpenCard: (Long) -> Unit,
    onOpenFolder: (Long) -> Unit,
    onDragStarted: () -> Unit,
    onDrop: (DragResult<Long>) -> Unit,
    onCancel: () -> Unit,
) {
    val count = folderCardCount?.let { n -> pluralStringResource(R.plurals.card_count, n, n) }
    val isDragged = dd.draggingId == item.id
    CardTile(
        card = item,
        cover = cover,
        folderCovers = folderCovers,
        photoFiles = photoFiles,
        countText = count,
        highlighted = highlighted,
        dimmed = isDragged,
        showName = showCardNames,
        onClick = { if (item.isFolder) onOpenFolder(item.id) else onOpenCard(item.id) },
        modifier =
            Modifier
                .fillMaxWidth()
                .dragDropItem(
                    state = dd,
                    id = item.id,
                    slotIndex = slotIndex,
                    freezeSlotsWhileActive = true,
                    maxSlotHeightPx = maxSlotHeightPx,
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
