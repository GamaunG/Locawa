package loyalty.card.wallet.ui.home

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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.DEFAULT_CARD_COLOR
import loyalty.card.wallet.data.DisplayMode
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.data.WalletData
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
import loyalty.card.wallet.ui.icons.settings as settings_icon

private const val FOLDER_HOVER_MS = 450L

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
    val listState = LazyListState()
    val gridState = LazyGridState()
    var showGenerate by remember { mutableStateOf(false) }
    var editingTitle by remember { mutableStateOf(false) }
    var modeMenu by remember { mutableStateOf(false) }
    var listBounds by remember { mutableStateOf<Rect?>(null) }
    val photoActions = rememberPhotoActions(onReady = onPhotoReady)

    val items = wallet?.itemsIn(folderId).orEmpty()
    val folder = if (folderId != null) wallet?.card(folderId) else null
    val dragged = dd.draggingId?.let { id -> items.firstOrNull { it.id == id } }

    // Preview order while dragging: the dragged item takes the place of the nearest target.
    val displayed = remember(items, dd.draggingId, dd.targetId) { displayOrder(items, dd.draggingId, dd.targetId) }

    // Folder merge: hovering a card over a folder for a moment groups them.
    var hoverAnchor by remember { mutableStateOf<Offset?>(null) }
    val tolerancePx = with(density) { 14.dp.toPx() }
    LaunchedEffect(dd.targetId) { hoverAnchor = dd.dragCenter }
    LaunchedEffect(dd.dragCenter) {
        val anchor = hoverAnchor
        if (anchor != null && movedBeyond(anchor, dd.dragCenter, tolerancePx)) hoverAnchor = dd.dragCenter
    }
    LaunchedEffect(dd.targetId, hoverAnchor) {
        val draggedId = dd.draggingId ?: return@LaunchedEffect
        val targetId = dd.targetId ?: return@LaunchedEffect
        val w = wallet ?: return@LaunchedEffect
        val d = w.card(draggedId) ?: return@LaunchedEffect
        val t = w.card(targetId) ?: return@LaunchedEffect
        if (d.isFolder || !t.isFolder || dd.overAppBar) return@LaunchedEffect
        delay(FOLDER_HOVER_MS)
        if (dd.draggingId == draggedId && dd.targetId == targetId && !dd.overAppBar) {
            val created = container.wallet.createFolderFromDrag(draggedId, targetId)
            dd.cancelDrag()
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            if (created != null) snackbar.showSnackbar(context.getString(R.string.folder_created))
        }
    }

    // Auto-scroll while dragging near the list edges.
    LaunchedEffect(dd.draggingId) {
        val threshold = with(density) { 72.dp.toPx() }
        val step = with(density) { 14.dp.toPx() }
        while (dd.isActive) {
            val bounds = listBounds
            if (bounds != null) {
                val y = dd.dragCenter.y
                val delta =
                    when {
                        y < bounds.top + threshold -> -step * ((bounds.top + threshold - y) / threshold).coerceIn(0.2f, 1f)
                        y > bounds.bottom - threshold -> step * ((y - (bounds.bottom - threshold)) / threshold).coerceIn(0.2f, 1f)
                        else -> 0f
                    }
                if (delta != 0f) {
                    val state = if (settings.displayMode == DisplayMode.GRID) gridState else listState
                    state.scrollBy(delta)
                    dd.retarget()
                }
            }
            delay(16)
        }
    }

    fun handleDrop(result: DragResult<Long>) {
        // Drops apply to the live persisted order; a list captured by an earlier
        // recomposition can lag behind and swallow the change.
        val data = container.wallet.state.value ?: return
        val d = data.card(result.draggedId) ?: return
        if (folderId != null && result.overAppBar) {
            scope.launch { container.wallet.moveCard(result.draggedId, null, Int.MAX_VALUE) }
            onBack?.invoke()
            return
        }
        val t = result.targetId?.let { data.card(it) }
        if (t != null && !d.isFolder && t.isFolder && t.folderId == d.folderId) {
            scope.launch { container.wallet.moveCard(result.draggedId, t.id, Int.MAX_VALUE) }
            return
        }
        val current = data.itemsIn(folderId)
        val order = displayOrder(current, result.draggedId, result.targetId).map { it.id }
        if (order != current.map { it.id }) scope.launch { container.wallet.reorder(folderId, order) }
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
                                    value = folder.name,
                                    onValueChange = { name -> scope.launch { container.wallet.renameCard(folder.id, name) } },
                                    onDone = { editingTitle = false },
                                    placeholder = stringResource(R.string.folder_default_name),
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = { editingTitle = false },
                                ) { Icon(check, contentDescription = stringResource(R.string.done)) }
                            }
                        } else {
                            Text(
                                text = folder?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.app_name),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = if (folderId != null) Modifier.clickable { editingTitle = true } else Modifier,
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
                                items(displayed, key = { it.id }) { item ->
                                    TileItem(
                                        item,
                                        data,
                                        container.wallet.photos,
                                        dd,
                                        settings.showCardNames,
                                        onOpenCard,
                                        onOpenFolder,
                                        ::handleDrop,
                                        { hapticTick(haptics) },
                                    )
                                }
                            },
                        )
                    }
                    DisplayMode.LIST, DisplayMode.STACK -> {
                        val stack = settings.displayMode == DisplayMode.STACK
                        LazyColumn(
                            state = listState,
                            contentPadding = contentPadding,
                            verticalArrangement = Arrangement.spacedBy(if (stack) 0.dp else 12.dp),
                            modifier = listModifier,
                        ) {
                            itemsIndexed(displayed, key = { _, item -> item.id }) { index, item ->
                                val tile: @Composable () -> Unit = {
                                    Box(modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        TileItem(
                                            item,
                                            data,
                                            container.wallet.photos,
                                            dd,
                                            settings.showCardNames,
                                            onOpenCard,
                                            onOpenFolder,
                                            ::handleDrop,
                                            { hapticTick(haptics) },
                                        )
                                    }
                                }
                                if (stack && index < displayed.lastIndex) StackLayer { tile() } else tile()
                            }
                        }
                    }
                }
            }

            // Ghost of the dragged card following the finger.
            val bounds = dd.draggedBounds
            if (dragged != null && bounds != null && data != null) {
                val root = dd.rootPositionInWindow
                CardTile(
                    card = dragged,
                    cover = data.coverOf(dragged.id),
                    folderCovers = folderCovers(data, dragged),
                    photoFiles = container.wallet.photos,
                    modifier =
                        Modifier
                            .zIndex(10f)
                            .graphicsLayer {
                                translationX = dd.dragCenter.x - dd.grabOffset.x - root.x
                                translationY = dd.dragCenter.y - dd.grabOffset.y - root.y
                            }.size(with(density) { bounds.width.toDp() }, with(density) { bounds.height.toDp() }),
                )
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
                scope.launch {
                    val id = container.wallet.addCard(name.orEmpty(), color)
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

internal fun displayOrder(
    items: List<Card>,
    draggingId: Long?,
    targetId: Long?,
): List<Card> {
    if (draggingId == null || targetId == null || draggingId == targetId) return items
    val dragged = items.firstOrNull { it.id == draggingId } ?: return items
    val base = items.filter { it.id != draggingId }
    val index = base.indexOfFirst { it.id == targetId }
    if (index < 0) return items
    return base.toMutableList().apply { add(index, dragged) }
}

private fun folderCovers(
    wallet: WalletData,
    folder: Card,
): List<loyalty.card.wallet.data.Photo?> = wallet.cardsIn(folder.id).take(4).map { wallet.coverOf(it.id) }

@Composable
private fun TileItem(
    item: Card,
    wallet: WalletData,
    photoFiles: PhotoFiles,
    dd: DragDropState<Long>,
    showCardNames: Boolean,
    onOpenCard: (Long) -> Unit,
    onOpenFolder: (Long) -> Unit,
    onDrop: (DragResult<Long>) -> Unit,
    haptics: () -> Unit,
) {
    val count =
        if (item.isFolder) {
            val n = wallet.cardsIn(item.id).size
            pluralStringResource(R.plurals.card_count, n, n)
        } else {
            null
        }
    val isTarget = dd.targetId == item.id && dd.draggingId != item.id
    val isDragged = dd.draggingId == item.id
    CardTile(
        card = item,
        cover = if (item.isFolder) null else wallet.coverOf(item.id),
        folderCovers = if (item.isFolder) folderCovers(wallet, item) else emptyList(),
        photoFiles = photoFiles,
        countText = count,
        highlighted = isTarget,
        dimmed = isDragged,
        showName = showCardNames,
        onClick = { if (item.isFolder) onOpenFolder(item.id) else onOpenCard(item.id) },
        modifier =
            Modifier
                .fillMaxWidth()
                .dragDropItem(dd, item.id, onDragStarted = haptics, onDrop = onDrop)
                .graphicsLayer { alpha = if (isDragged) 0.35f else 1f },
    )
}

/** Reports only the top band of the card so the next one overlaps it, like a stack of cards. */
@Composable
private fun StackLayer(content: @Composable () -> Unit) {
    Layout(content = { content() }, modifier = Modifier.fillMaxWidth()) { measurable, constraints ->
        val placeable = measurable.first().measure(constraints.copy(minHeight = 0, maxHeight = Constraints.Infinity))
        val band = 58.dp.roundToPx()
        layout(placeable.width, minOf(placeable.height, band)) { placeable.place(0, 0) }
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
