package loyalty.card.wallet.ui.card

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.barcode.BarcodeFormat
import loyalty.card.wallet.barcode.BarcodeGenerator
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.Code
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.imaging.AdaptiveIcon
import loyalty.card.wallet.imaging.BitmapIo
import loyalty.card.wallet.imaging.IconCrop
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.AppDropdownMenu
import loyalty.card.wallet.ui.components.AppDropdownMenuItem
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.CardAppearancePicker
import loyalty.card.wallet.ui.components.ConfirmDestructiveDialog
import loyalty.card.wallet.ui.components.DialogButton
import loyalty.card.wallet.ui.components.EditableAppBarTitle
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.components.rememberEditableTitleState
import loyalty.card.wallet.ui.dnd.DragDropState
import loyalty.card.wallet.ui.dnd.DragResult
import loyalty.card.wallet.ui.dnd.dragDropItem
import loyalty.card.wallet.ui.dnd.dragDropRoot
import loyalty.card.wallet.ui.dnd.rememberDragDropState
import loyalty.card.wallet.ui.home.AddAction
import loyalty.card.wallet.ui.home.AddFabMenu
import loyalty.card.wallet.ui.home.GenerateCodeDialog
import loyalty.card.wallet.ui.home.GeneratedPreview
import loyalty.card.wallet.ui.home.MiniTile
import loyalty.card.wallet.ui.home.rememberPhotoActions
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.image
import loyalty.card.wallet.ui.icons.more_vert
import loyalty.card.wallet.ui.icons.photo_camera
import loyalty.card.wallet.ui.icons.qr_code_2
import java.io.File
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CardScreen(
    container: AppContainer,
    cardId: Long,
    onBack: () -> Unit,
    onShow: (Int) -> Unit,
    onEditPhoto: (Long) -> Unit,
    onPhotoReady: (File) -> Unit,
) {
    val wallet by container.wallet.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val photoActions = rememberPhotoActions(onReady = onPhotoReady)

    // Optimistic orders prevent a flash back to the previous order while disk writes finish.
    var pendingCodeOrder by remember(cardId) { mutableStateOf<List<Long>?>(null) }
    var pendingPhotoOrder by remember(cardId) { mutableStateOf<List<Long>?>(null) }

    val card = wallet?.card(cardId)
    val rawCodes = wallet?.codesOf(cardId).orEmpty()
    val rawPhotos = wallet?.photosOf(cardId).orEmpty()
    val codes =
        remember(rawCodes, pendingCodeOrder) {
            val order = pendingCodeOrder ?: return@remember rawCodes
            val rank = order.withIndex().associate { it.value to it.index }
            rawCodes.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
        }
    val photos =
        remember(rawPhotos, pendingPhotoOrder) {
            val order = pendingPhotoOrder ?: return@remember rawPhotos
            val rank = order.withIndex().associate { it.value to it.index }
            rawPhotos.sortedBy { rank[it.id] ?: Int.MAX_VALUE }
        }
    val currentCodesState = rememberUpdatedState(codes)
    val currentPhotosState = rememberUpdatedState(photos)

    val pagerState = rememberPagerState(pageCount = { codes.size })
    val currentIndex = pagerState.currentPage.coerceIn(0, (codes.size - 1).coerceAtLeast(0))
    val currentCode = codes.getOrNull(currentIndex)
    val singleCode = codes.singleOrNull()

    var menuOpen by remember { mutableStateOf(false) }
    var confirmDeleteCard by remember { mutableStateOf(false) }
    var editingCode by remember { mutableStateOf<Code?>(null) }
    var confirmDeleteCode by remember { mutableStateOf<Code?>(null) }
    var photoMenu by remember { mutableStateOf<Photo?>(null) }
    var confirmDeletePhoto by remember { mutableStateOf<Photo?>(null) }
    var showGenerate by remember { mutableStateOf(false) }
    var codeMenuFor by remember { mutableStateOf<Code?>(null) }
    var showCardColor by remember { mutableStateOf(false) }
    var showShortcutCrop by remember { mutableStateOf(false) }
    var isUpdatingShortcut by remember { mutableStateOf(false) }
    var showAlreadyPinnedDialog by remember { mutableStateOf(false) }
    var closing by remember(cardId) { mutableStateOf(false) }

    fun closeOnce() {
        if (!closing) {
            closing = true
            onBack()
        }
    }

    fun pinShortcut(
        crop: IconCrop,
        isUpdate: Boolean,
    ) {
        val coverFile = photos.firstOrNull()?.let { container.wallet.photos.file(it.file) }
        val label = card?.name?.takeIf { it.isNotBlank() } ?: context.getString(R.string.card_title)
        scope.launch {
            if (isUpdate) {
                val ok = container.shortcuts.updatePin(cardId, label, coverFile, crop)
                if (ok) {
                    snackbar.showSnackbar(context.getString(R.string.shortcut_updated))
                } else {
                    snackbar.showSnackbar(context.getString(R.string.shortcut_failed))
                }
            } else {
                val ok = container.shortcuts.requestPin(cardId, label, coverFile, crop)
                if (!ok) snackbar.showSnackbar(context.getString(R.string.shortcut_failed))
            }
        }
    }

    val titleEdit =
        rememberEditableTitleState(cardId) { newName ->
            val target = card ?: return@rememberEditableTitleState
            if (newName != target.name) {
                container.applicationScope.launch { container.wallet.renameCard(target.id, newName) }
            }
        }

    val codeDd = rememberDragDropState<Long>()
    val photoDd = rememberDragDropState<Long>()
    val codeRowState = rememberLazyListState()
    val photoRowState = rememberLazyListState()
    var codeRowBounds by remember { mutableStateOf<Rect?>(null) }
    var photoRowBounds by remember { mutableStateOf<Rect?>(null) }

    var codePreviewIndex by remember { mutableStateOf<Int?>(null) }
    var photoPreviewIndex by remember { mutableStateOf<Int?>(null) }
    val displayedCodes =
        remember(codes, codeDd.draggingId, codePreviewIndex) {
            moveToIndex(codes, codeDd.draggingId, codePreviewIndex) { it.id }
        }
    val displayedPhotos =
        remember(photos, photoDd.draggingId, photoPreviewIndex) {
            moveToIndex(photos, photoDd.draggingId, photoPreviewIndex) { it.id }
        }
    val currentDisplayedCodesState = rememberUpdatedState(displayedCodes)
    val currentDisplayedPhotosState = rememberUpdatedState(displayedPhotos)

    // Keep horizontal strips anchored by index during drag/drop so reordering the first
    // visible item does not make LazyRow jump the scroll after its key.
    val displayedCodeIds = remember(displayedCodes) { displayedCodes.map { it.id } }
    var lastCodeOrder by remember(cardId) { mutableStateOf(displayedCodeIds) }
    SideEffect {
        if (displayedCodeIds != lastCodeOrder) {
            if (codeDd.isActive || pendingCodeOrder != null) {
                val maxIdx = (displayedCodeIds.size - 1).coerceAtLeast(0)
                codeRowState.requestScrollToItem(
                    codeRowState.firstVisibleItemIndex.coerceAtMost(maxIdx),
                    codeRowState.firstVisibleItemScrollOffset,
                )
            }
            lastCodeOrder = displayedCodeIds
        }
    }
    val displayedPhotoIds = remember(displayedPhotos) { displayedPhotos.map { it.id } }
    var lastPhotoOrder by remember(cardId) { mutableStateOf(displayedPhotoIds) }
    SideEffect {
        if (displayedPhotoIds != lastPhotoOrder) {
            if (photoDd.isActive || pendingPhotoOrder != null) {
                val maxIdx = (displayedPhotoIds.size - 1).coerceAtLeast(0)
                photoRowState.requestScrollToItem(
                    photoRowState.firstVisibleItemIndex.coerceAtMost(maxIdx),
                    photoRowState.firstVisibleItemScrollOffset,
                )
            }
            lastPhotoOrder = displayedPhotoIds
        }
    }

    // Keep the pager on a valid page when codes change.
    LaunchedEffect(codes.size) {
        if (pagerState.currentPage >= codes.size && codes.isNotEmpty()) pagerState.scrollToPage(codes.size - 1)
    }

    // Keep the active code thumbnail visible in the horizontal strip when swiping the pager.
    LaunchedEffect(currentIndex, codes.size, codeDd.isActive) {
        if (codeDd.isActive || codes.size <= 1 || currentIndex !in codes.indices) return@LaunchedEffect
        val visible = codeRowState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == currentIndex }
        val viewportEnd = codeRowState.layoutInfo.viewportEndOffset
        if (visible == null || visible.offset < 0 || visible.offset + visible.size > viewportEnd) {
            codeRowState.animateScrollToItem(currentIndex)
        }
    }

    LaunchedEffect(codeDd.isActive, codes.size) {
        if (!codeDd.isActive) {
            codeDd.slotRects.keys.removeAll { it >= codes.size }
            codePreviewIndex = null
        }
    }
    LaunchedEffect(photoDd.isActive, photos.size) {
        if (!photoDd.isActive) {
            photoDd.slotRects.keys.removeAll { it >= photos.size }
            photoPreviewIndex = null
        }
    }

    fun evaluateCodeTarget() {
        val draggedId = codeDd.draggingId ?: return
        if (!codeDd.hasMoved) return
        val curPreview =
            codePreviewIndex ?: currentCodesState.value.indexOfFirst { it.id == draggedId }.takeIf { it >= 0 } ?: return
        val hitSlot = codeDd.slotAt(codeDd.dragCenter, curPreview) ?: return
        if (hitSlot in currentDisplayedCodesState.value.indices && hitSlot != curPreview) {
            codePreviewIndex = hitSlot
        }
    }

    fun evaluatePhotoTarget() {
        val draggedId = photoDd.draggingId ?: return
        if (!photoDd.hasMoved) return
        val curPreview =
            photoPreviewIndex ?: currentPhotosState.value.indexOfFirst { it.id == draggedId }.takeIf { it >= 0 } ?: return
        val hitSlot = photoDd.slotAt(photoDd.dragCenter, curPreview) ?: return
        if (hitSlot in currentDisplayedPhotosState.value.indices && hitSlot != curPreview) {
            photoPreviewIndex = hitSlot
        }
    }

    val currentEvaluateCodeTarget by rememberUpdatedState { evaluateCodeTarget() }
    val currentEvaluatePhotoTarget by rememberUpdatedState { evaluatePhotoTarget() }

    LaunchedEffect(codeDd.draggingId) {
        if (codeDd.draggingId == null) return@LaunchedEffect
        snapshotFlow { Triple(codeDd.dragCenter, codeDd.hasMoved, codeDd.slotRects.size) }
            .collect { currentEvaluateCodeTarget() }
    }
    LaunchedEffect(photoDd.draggingId) {
        if (photoDd.draggingId == null) return@LaunchedEffect
        snapshotFlow { Triple(photoDd.dragCenter, photoDd.hasMoved, photoDd.slotRects.size) }
            .collect { currentEvaluatePhotoTarget() }
    }

    HorizontalAutoScroll(codeDd, codeRowBounds, codeRowState, density) { currentEvaluateCodeTarget() }
    HorizontalAutoScroll(photoDd, photoRowBounds, photoRowState, density) { currentEvaluatePhotoTarget() }

    fun hapticTick() = haptics.performHapticFeedback(HapticFeedbackType.LongPress)

    fun handleCodeDrop(result: DragResult<Long>) {
        // Drops apply to the live persisted order; a list captured by an earlier
        // recomposition can lag behind and swallow the change.
        val dropSlot = codePreviewIndex
        codePreviewIndex = null
        val current =
            container.wallet.state.value
                ?.codesOf(cardId)
                .orEmpty()
        if (!result.moved) {
            codeMenuFor = current.firstOrNull { it.id == result.draggedId }
            return
        }
        val order = moveToIndex(current, result.draggedId, dropSlot) { it.id }.map { it.id }
        if (order != current.map { it.id }) {
            pendingCodeOrder = order
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                try {
                    container.wallet.reorderCodes(cardId, order)
                } finally {
                    if (pendingCodeOrder == order) pendingCodeOrder = null
                }
            }
        }
    }

    fun handlePhotoDrop(result: DragResult<Long>) {
        val dropSlot = photoPreviewIndex
        photoPreviewIndex = null
        if (!result.moved) return
        val current =
            container.wallet.state.value
                ?.photosOf(cardId)
                .orEmpty()
        val order = moveToIndex(current, result.draggedId, dropSlot) { it.id }.map { it.id }
        if (order != current.map { it.id }) {
            pendingPhotoOrder = order
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                try {
                    container.wallet.reorderPhotos(cardId, order)
                } finally {
                    if (pendingPhotoOrder == order) pendingPhotoOrder = null
                }
            }
        }
    }

    fun makeCodeMain(code: Code) {
        container.applicationScope.launch {
            container.wallet.reorderCodes(
                cardId,
                listOf(code.id) + currentCodesState.value.filter { it.id != code.id }.map { it.id },
            )
        }
    }

    fun handleAdd(action: AddAction) {
        when (action) {
            AddAction.TAKE_PHOTO -> photoActions.takePhoto()
            AddAction.PICK_FILE -> photoActions.pickFile()
            AddAction.GENERATE -> showGenerate = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    TooltipIconButton(
                        onClick = { if (titleEdit.editing) titleEdit.cancel() else closeOnce() },
                        tooltip = stringResource(R.string.tooltip_back),
                    ) {
                        Icon(arrow_back, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {
                    if (card != null) {
                        EditableAppBarTitle(
                            state = titleEdit,
                            rawTitle = card.name,
                            displayTitle = card.name.ifBlank { stringResource(R.string.card_title) },
                            placeholder = stringResource(R.string.card_name_hint),
                        )
                    }
                },
                actions = {
                    TooltipIconButton(onClick = { menuOpen = true }, tooltip = stringResource(R.string.tooltip_more)) {
                        Icon(more_vert, contentDescription = stringResource(R.string.tooltip_more))
                    }
                    AppDropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        AppDropdownMenuItem(
                            text = stringResource(R.string.card_add_shortcut),
                            leadingIcon = loyalty.card.wallet.ui.icons.add_to_home_screen,
                            onClick = {
                                menuOpen = false
                                scope.launch {
                                    val alreadyPinned = withContext(Dispatchers.IO) { container.shortcuts.isPinned(cardId) }
                                    if (alreadyPinned) {
                                        showAlreadyPinnedDialog = true
                                    } else {
                                        isUpdatingShortcut = false
                                        if (photos.isNotEmpty()) {
                                            showShortcutCrop = true
                                        } else {
                                            pinShortcut(IconCrop(), isUpdate = false)
                                        }
                                    }
                                }
                            },
                        )
                        // When there is only one code the thumbnail strip is hidden, so expose its actions here as well.
                        if (singleCode != null) {
                            AppDropdownMenuItem(
                                text = stringResource(R.string.code_edit),
                                leadingIcon = loyalty.card.wallet.ui.icons.edit,
                                onClick = {
                                    menuOpen = false
                                    editingCode = singleCode
                                },
                            )
                            AppDropdownMenuItem(
                                text = stringResource(R.string.code_delete),
                                leadingIcon = loyalty.card.wallet.ui.icons.delete,
                                onClick = {
                                    menuOpen = false
                                    confirmDeleteCode = singleCode
                                },
                            )
                        }
                        AppDropdownMenuItem(
                            text = stringResource(R.string.card_delete),
                            leadingIcon = loyalty.card.wallet.ui.icons.delete,
                            enabled = true,
                            onClick = {
                                menuOpen = false
                                confirmDeleteCard = true
                            },
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (codes.isNotEmpty()) {
                AddFabMenu(tooltip = stringResource(R.string.tooltip_add_card), onAction = { handleAdd(it) })
            }
        },
        snackbarHost = { AppSnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        if (wallet != null && card == null) {
            // Deleted elsewhere (e.g. from a shortcut while open).
            LaunchedEffect(Unit) { closeOnce() }
            return@Scaffold
        }
        BoxWithConstraints(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .dragDropRoot(codeDd)
                    .dragDropRoot(photoDd),
        ) {
            val screenWidth = maxWidth
            val screenHeight = maxHeight
            val useWideLayout = screenWidth > screenHeight && screenWidth >= 520.dp
            val rightPaneWidth = if (useWideLayout) screenWidth * (1f / 2.15f) else screenWidth
            val maxPhotoByHeight =
                (screenHeight * (if (useWideLayout) 0.30f else 0.22f) * CARD_RATIO).coerceAtLeast(108.dp)
            val photoTileWidth =
                minOf(
                    ((rightPaneWidth - 40.dp) / 2f).coerceIn(if (useWideLayout) 132.dp else 152.dp, 200.dp),
                    maxPhotoByHeight,
                )
            val codeTileWidth = ((rightPaneWidth - 48.dp) / 3f).coerceIn(if (useWideLayout) 104.dp else 116.dp, 140.dp)
            val showStrip = codes.size > 1

            if (useWideLayout) {
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left pane: full-height main code card so landscape screens keep it large and readable.
                    BoxWithConstraints(
                        modifier = Modifier.weight(1.15f).fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val availWidth = maxWidth
                        val availHeight = maxHeight
                        if (currentCode == null) {
                            if (wallet != null) EmptyCodesPlaceholder(onAction = { handleAdd(it) })
                        } else {
                            CodePagerCard(
                                codes = codes,
                                pagerState = pagerState,
                                currentIndex = currentIndex,
                                availableWidth = availWidth,
                                maxCardHeight = (availHeight - 16.dp).coerceAtLeast(100.dp),
                                onOpenCode = onShow,
                                onMakeMain = { makeCodeMain(it) },
                                onEditCode = { editingCode = it },
                                onDeleteCode = { confirmDeleteCode = it },
                            )
                        }
                    }

                    // Right pane: photos and optional code switcher, vertically centered above the FAB lane.
                    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        val paneHeight = maxHeight
                        Column(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState())
                                    .heightIn(min = paneHeight)
                                    .padding(top = 4.dp, bottom = if (codes.isEmpty()) 16.dp else 76.dp),
                            verticalArrangement = Arrangement.Center,
                        ) {
                            PhotosSection(
                                card = card,
                                photos = photos,
                                displayedPhotos = displayedPhotos,
                                photoFiles = container.wallet.photos,
                                photoTileWidth = photoTileWidth,
                                photoRowState = photoRowState,
                                photoDd = photoDd,
                                photoMenu = photoMenu,
                                showCardColor = showCardColor,
                                onPhotoMenuChange = { photoMenu = it },
                                onShowCardColor = { showCardColor = true },
                                onPhotoBounds = { photoRowBounds = it },
                                onPhotoDragStart = { photo ->
                                    photoPreviewIndex =
                                        currentPhotosState.value
                                            .indexOfFirst { it.id == photo.id }
                                            .takeIf { it >= 0 }
                                    hapticTick()
                                },
                                onPhotoDrop = { handlePhotoDrop(it) },
                                onPhotoCancel = { photoPreviewIndex = null },
                                onMakeCover = { photo ->
                                    container.applicationScope.launch {
                                        container.wallet.reorderPhotos(
                                            cardId,
                                            listOf(photo.id) + currentPhotosState.value.filter { it.id != photo.id }.map { it.id },
                                        )
                                    }
                                },
                                onEditPhoto = onEditPhoto,
                                onDeletePhoto = { confirmDeletePhoto = it },
                            )
                            if (showStrip && currentCode != null) {
                                Spacer(Modifier.height(8.dp))
                                CodeStripSection(
                                    codes = codes,
                                    displayedCodes = displayedCodes,
                                    currentCode = currentCode,
                                    codeTileWidth = codeTileWidth,
                                    codeRowState = codeRowState,
                                    codeDd = codeDd,
                                    codeMenuFor = codeMenuFor,
                                    onCodeMenuChange = { codeMenuFor = it },
                                    onSelectCode = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                                    onCodeBounds = { codeRowBounds = it },
                                    onCodeDragStart = { code ->
                                        codePreviewIndex =
                                            currentCodesState.value
                                                .indexOfFirst { it.id == code.id }
                                                .takeIf { it >= 0 }
                                        hapticTick()
                                    },
                                    onCodeDrop = { handleCodeDrop(it) },
                                    onCodeCancel = { codePreviewIndex = null },
                                    onMakeMain = { makeCodeMain(it) },
                                    onEditCode = { editingCode = it },
                                    onDeleteCode = { confirmDeleteCode = it },
                                )
                            }
                        }
                    }
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Photos stay at the top so the bottom-right FAB never overlaps them on narrow screens.
                    PhotosSection(
                        card = card,
                        photos = photos,
                        displayedPhotos = displayedPhotos,
                        photoFiles = container.wallet.photos,
                        photoTileWidth = photoTileWidth,
                        photoRowState = photoRowState,
                        photoDd = photoDd,
                        photoMenu = photoMenu,
                        showCardColor = showCardColor,
                        onPhotoMenuChange = { photoMenu = it },
                        onShowCardColor = { showCardColor = true },
                        onPhotoBounds = { photoRowBounds = it },
                        onPhotoDragStart = { photo ->
                            photoPreviewIndex =
                                currentPhotosState.value
                                    .indexOfFirst { it.id == photo.id }
                                    .takeIf { it >= 0 }
                            hapticTick()
                        },
                        onPhotoDrop = { handlePhotoDrop(it) },
                        onPhotoCancel = { photoPreviewIndex = null },
                        onMakeCover = { photo ->
                            container.applicationScope.launch {
                                container.wallet.reorderPhotos(
                                    cardId,
                                    listOf(photo.id) + currentPhotosState.value.filter { it.id != photo.id }.map { it.id },
                                )
                            }
                        },
                        onEditPhoto = onEditPhoto,
                        onDeletePhoto = { confirmDeletePhoto = it },
                    )

                    BoxWithConstraints(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                    ) {
                        val availWidth = maxWidth
                        val availHeight = maxHeight
                        val fabClearance = if (currentCode != null && availHeight > 320.dp) 76.dp else 0.dp
                        Box(
                            modifier = Modifier.fillMaxSize().padding(bottom = fabClearance),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (currentCode == null) {
                                if (wallet != null) EmptyCodesPlaceholder(onAction = { handleAdd(it) })
                            } else {
                                // Always reserve the thumbnail strip height so CodePagerCard never shifts when switching between 1 and 2+ codes.
                                val stripHeight = codeTileWidth / CARD_RATIO + 24.dp
                                val maxCardHeight = (availHeight - fabClearance - stripHeight - 16.dp).coerceAtLeast(100.dp)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    CodePagerCard(
                                        codes = codes,
                                        pagerState = pagerState,
                                        currentIndex = currentIndex,
                                        availableWidth = availWidth,
                                        maxCardHeight = maxCardHeight,
                                        onOpenCode = onShow,
                                        onMakeMain = { makeCodeMain(it) },
                                        onEditCode = { editingCode = it },
                                        onDeleteCode = { confirmDeleteCode = it },
                                    )
                                    Box(
                                        modifier = Modifier.fillMaxWidth().height(stripHeight),
                                        contentAlignment = Alignment.BottomStart,
                                    ) {
                                        if (showStrip) {
                                            CodeStripSection(
                                                codes = codes,
                                                displayedCodes = displayedCodes,
                                                currentCode = currentCode,
                                                codeTileWidth = codeTileWidth,
                                                codeRowState = codeRowState,
                                                codeDd = codeDd,
                                                codeMenuFor = codeMenuFor,
                                                onCodeMenuChange = { codeMenuFor = it },
                                                onSelectCode = { page -> scope.launch { pagerState.animateScrollToPage(page) } },
                                                onCodeBounds = { codeRowBounds = it },
                                                onCodeDragStart = { code ->
                                                    codePreviewIndex =
                                                        currentCodesState.value
                                                            .indexOfFirst { it.id == code.id }
                                                            .takeIf { it >= 0 }
                                                    hapticTick()
                                                },
                                                onCodeDrop = { handleCodeDrop(it) },
                                                onCodeCancel = { codePreviewIndex = null },
                                                onMakeMain = { makeCodeMain(it) },
                                                onEditCode = { editingCode = it },
                                                onDeleteCode = { confirmDeleteCode = it },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Drag ghosts
            codeDd.draggedBounds?.let { b ->
                val code = codes.firstOrNull { it.id == codeDd.draggingId }
                if (code != null) {
                    val root = codeDd.rootPositionInWindow
                    MiniTile(
                        modifier =
                            Modifier
                                .zIndex(10f)
                                .graphicsLayer {
                                    translationX = codeDd.dragCenter.x - codeDd.grabOffset.x - root.x
                                    translationY = codeDd.dragCenter.y - codeDd.grabOffset.y - root.y
                                }.size(with(density) { b.width.toDp() }, with(density) { b.height.toDp() }),
                    ) { CodeThumbnail(code) }
                }
            }
            photoDd.draggedBounds?.let { b ->
                val photo = photos.firstOrNull { it.id == photoDd.draggingId }
                if (photo != null) {
                    val root = photoDd.rootPositionInWindow
                    MiniTile(
                        modifier =
                            Modifier
                                .zIndex(10f)
                                .graphicsLayer {
                                    translationX = photoDd.dragCenter.x - photoDd.grabOffset.x - root.x
                                    translationY = photoDd.dragCenter.y - photoDd.grabOffset.y - root.y
                                }.size(with(density) { b.width.toDp() }, with(density) { b.height.toDp() }),
                    ) {
                        AsyncImage(
                            model = container.wallet.photos.file(photo.file),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    ConfirmDestructiveDialog(
        visible = confirmDeleteCard,
        title = stringResource(R.string.card_delete),
        message = stringResource(R.string.card_delete_message),
        confirmText = stringResource(R.string.delete),
        dismissText = stringResource(R.string.cancel),
        onConfirm = {
            confirmDeleteCard = false
            // Runs in the application scope so the write is not cancelled by the
            // screen leaving right after the confirmation.
            container.applicationScope.launch(Dispatchers.Main.immediate) {
                container.wallet.deleteCard(cardId)
                closeOnce()
            }
        },
        onDismiss = { confirmDeleteCard = false },
    )
    ConfirmDestructiveDialog(
        visible = confirmDeleteCode != null,
        title = stringResource(R.string.code_delete),
        message = stringResource(R.string.code_delete_message),
        confirmText = stringResource(R.string.delete),
        dismissText = stringResource(R.string.cancel),
        onConfirm = {
            confirmDeleteCode?.let { code -> container.applicationScope.launch { container.wallet.deleteCode(code.id) } }
            confirmDeleteCode = null
        },
        onDismiss = { confirmDeleteCode = null },
    )
    ConfirmDestructiveDialog(
        visible = confirmDeletePhoto != null,
        title = stringResource(R.string.photo_delete),
        message = stringResource(R.string.photo_delete_message),
        confirmText = stringResource(R.string.delete),
        dismissText = stringResource(R.string.cancel),
        onConfirm = {
            confirmDeletePhoto?.let { photo -> container.applicationScope.launch { container.wallet.deletePhoto(photo.id) } }
            confirmDeletePhoto = null
        },
        onDismiss = { confirmDeletePhoto = null },
    )
    if (showAlreadyPinnedDialog) {
        AppDialog(
            onDismiss = { showAlreadyPinnedDialog = false },
            title = stringResource(R.string.shortcut_already_pinned_title),
            message = stringResource(R.string.shortcut_already_pinned_message),
            confirm =
                DialogButton(
                    text = stringResource(R.string.shortcut_update_action),
                    onClick = {
                        showAlreadyPinnedDialog = false
                        isUpdatingShortcut = true
                        if (photos.isNotEmpty()) {
                            showShortcutCrop = true
                        } else {
                            pinShortcut(IconCrop(), isUpdate = true)
                        }
                    },
                ),
            dismiss = DialogButton(text = stringResource(R.string.cancel)),
        )
    }
    editingCode?.let { code ->
        GenerateCodeDialog(
            onDismiss = { editingCode = null },
            showNameAndColor = false,
            initialContent = code.content,
            initialFormat = BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE,
            title = stringResource(R.string.code_edit),
            confirmText = stringResource(R.string.save),
            onCreate = { _, content, format, _ ->
                container.applicationScope.launch { container.wallet.updateCode(code.id, content, format.name) }
                editingCode = null
            },
        )
    }
    if (showGenerate) {
        GenerateCodeDialog(
            onDismiss = { showGenerate = false },
            showNameAndColor = false,
            onCreate = { _, content, format, _ ->
                showGenerate = false
                container.applicationScope.launch { container.wallet.addCode(cardId, content, format.name) }
            },
        )
    }
    if (showCardColor && card != null) {
        // The choice is applied only by OK; Cancel keeps the stored appearance.
        var pickedAppearance by remember(card.id) { mutableStateOf(card.appearance) }
        AppDialog(
            onDismiss = { showCardColor = false },
            title = stringResource(R.string.card_appearance_title),
            confirm =
                DialogButton(
                    text = stringResource(R.string.ok),
                    onClick = {
                        val target = card
                        if (pickedAppearance != target.appearance) {
                            container.applicationScope.launch {
                                container.wallet.setCardAppearance(
                                    target.id,
                                    pickedAppearance,
                                )
                            }
                        }
                    },
                ),
            dismiss = DialogButton(text = stringResource(R.string.cancel)),
        ) {
            CardAppearancePicker(
                appearance = pickedAppearance,
                onChange = { pickedAppearance = it },
                previewName = card.name,
                customColorTitle = stringResource(R.string.card_color_title),
                confirmText = stringResource(R.string.ok),
                cancelText = stringResource(R.string.cancel),
                showLargePreview = true,
            )
        }
    }
    val shortcutCover = photos.firstOrNull()?.let { container.wallet.photos.file(it.file) }
    if (showShortcutCrop && shortcutCover != null) {
        ShortcutIconDialog(
            photoFile = shortcutCover,
            isUpdate = isUpdatingShortcut,
            onDismiss = { showShortcutCrop = false },
            onConfirm = { crop ->
                showShortcutCrop = false
                pinShortcut(crop, isUpdate = isUpdatingShortcut)
            },
        )
    }
}

/**
 * Interactive crop/zoom dialog for a shortcut icon. The bright rounded-square
 * frame matches the 72dp visible center of a 108dp adaptive icon; the dimmed
 * outer band serves as the adaptive bleed.
 */
@Composable
private fun ShortcutIconDialog(
    photoFile: File,
    isUpdate: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (IconCrop) -> Unit,
) {
    val image by produceState<ImageBitmap?>(initialValue = null, photoFile) {
        value =
            withContext(Dispatchers.IO) {
                BitmapIo.decodeScaled(photoFile, 1024)?.asImageBitmap()
            }
    }
    var zoom by remember(photoFile) { mutableFloatStateOf(1f) }
    var offsetX by remember(photoFile) { mutableFloatStateOf(0f) }
    var offsetY by remember(photoFile) { mutableFloatStateOf(0f) }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val framePath = remember { Path() }
    val fullRectPath = remember { Path() }
    val outsidePath = remember { Path() }

    fun currentCrop(): IconCrop {
        val side = minOf(boxSize.width, boxSize.height).toFloat()
        if (side <= 0f) return IconCrop()
        val frameSize = side * AdaptiveIcon.SAFE_FRAME_FRACTION
        return IconCrop(zoom = zoom, offsetX = offsetX / frameSize, offsetY = offsetY / frameSize)
    }

    AppDialog(
        onDismiss = onDismiss,
        title = stringResource(if (isUpdate) R.string.shortcut_icon_update_title else R.string.shortcut_icon_title),
        confirm =
            DialogButton(
                text = stringResource(if (isUpdate) R.string.shortcut_update_action else R.string.shortcut_icon_confirm),
                enabled = image != null,
                onClick = { onConfirm(currentCrop()) },
            ),
        dismiss = DialogButton(text = stringResource(R.string.cancel)),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .widthIn(max = 260.dp)
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .onSizeChanged { boxSize = it }
                        .pointerInput(image, boxSize) {
                            val bmp = image ?: return@pointerInput
                            val side = minOf(size.width, size.height).toFloat()
                            if (side <= 0f) return@pointerInput
                            val frameSize = side * AdaptiveIcon.SAFE_FRAME_FRACTION
                            val baseScale = maxOf(frameSize / bmp.width, frameSize / bmp.height)
                            val center = Offset(size.width / 2f, size.height / 2f)
                            detectTransformGestures { centroid, pan, gestureZoom, _ ->
                                val oldZoom = zoom
                                val newZoom = (oldZoom * gestureZoom).coerceIn(1f, AdaptiveIcon.MAX_ZOOM)
                                val factor = newZoom / oldZoom
                                val dispScale = baseScale * newZoom
                                val maxX = ((bmp.width * dispScale - frameSize) / 2f).coerceAtLeast(0f)
                                val maxY = ((bmp.height * dispScale - frameSize) / 2f).coerceAtLeast(0f)
                                val nextX = offsetX * factor + (centroid.x - center.x) * (1f - factor) + pan.x
                                val nextY = offsetY * factor + (centroid.y - center.y) * (1f - factor) + pan.y
                                zoom = newZoom
                                offsetX = nextX.coerceIn(-maxX, maxX)
                                offsetY = nextY.coerceIn(-maxY, maxY)
                            }
                        },
            ) {
                val bmp = image
                if (bmp != null) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val side = minOf(size.width, size.height)
                        val frameSize = side * AdaptiveIcon.SAFE_FRAME_FRACTION
                        val baseScale = maxOf(frameSize / bmp.width, frameSize / bmp.height)
                        val dispScale = baseScale * zoom
                        val drawW = bmp.width * dispScale
                        val drawH = bmp.height * dispScale
                        val left = (size.width - drawW) / 2f + offsetX
                        val top = (size.height - drawH) / 2f + offsetY
                        drawImage(
                            image = bmp,
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(drawW.roundToInt(), drawH.roundToInt()),
                        )

                        val frameLeft = (size.width - frameSize) / 2f
                        val frameTop = (size.height - frameSize) / 2f
                        val corner = frameSize * 0.22f
                        framePath.reset()
                        framePath.addRoundRect(
                            RoundRect(
                                left = frameLeft,
                                top = frameTop,
                                right = frameLeft + frameSize,
                                bottom = frameTop + frameSize,
                                cornerRadius = CornerRadius(corner, corner),
                            ),
                        )
                        fullRectPath.reset()
                        fullRectPath.addRect(Rect(Offset.Zero, size))
                        outsidePath.reset()
                        outsidePath.op(fullRectPath, framePath, PathOperation.Difference)
                        clipPath(outsidePath) {
                            drawRect(Color.Black.copy(alpha = 0.55f))
                        }
                        drawPath(
                            path = framePath,
                            color = Color.White.copy(alpha = 0.85f),
                            style = Stroke(width = 1.5.dp.toPx()),
                        )
                    }
                }
            }
            Text(
                text = stringResource(R.string.shortcut_icon_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PhotosSection(
    card: Card?,
    photos: List<Photo>,
    displayedPhotos: List<Photo>,
    photoFiles: PhotoFiles,
    photoTileWidth: Dp,
    photoRowState: LazyListState,
    photoDd: DragDropState<Long>,
    photoMenu: Photo?,
    showCardColor: Boolean,
    onPhotoMenuChange: (Photo?) -> Unit,
    onShowCardColor: () -> Unit,
    onPhotoBounds: (Rect) -> Unit,
    onPhotoDragStart: (Photo) -> Unit,
    onPhotoDrop: (DragResult<Long>) -> Unit,
    onPhotoCancel: () -> Unit,
    onMakeCover: (Photo) -> Unit,
    onEditPhoto: (Long) -> Unit,
    onDeletePhoto: (Photo) -> Unit,
) {
    if (photos.isNotEmpty()) {
        Text(
            text = stringResource(R.string.card_photos),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, top = 4.dp),
        )
        LazyRow(
            state = photoRowState,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { onPhotoBounds(it.boundsInWindow()) },
        ) {
            itemsIndexed(displayedPhotos, key = { _, photo -> photo.id }) { i, photo ->
                Box(modifier = Modifier.animateItem()) {
                    MiniTile(
                        selected = photoMenu == photo,
                        onClick = { onPhotoMenuChange(photo) },
                        modifier =
                            Modifier
                                .width(photoTileWidth)
                                .dragDropItem(
                                    state = photoDd,
                                    id = photo.id,
                                    slotIndex = i,
                                    freezeSlotsWhileActive = true,
                                    onDragStarted = { onPhotoDragStart(photo) },
                                    onDrop = onPhotoDrop,
                                    onCancel = onPhotoCancel,
                                ).graphicsLayer { alpha = if (photoDd.draggingId == photo.id) 0.3f else 1f },
                    ) {
                        AsyncImage(
                            model = photoFiles.file(photo.file),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    AppDropdownMenu(expanded = photoMenu == photo, onDismissRequest = { onPhotoMenuChange(null) }) {
                        if (i > 0) {
                            AppDropdownMenuItem(
                                text = stringResource(R.string.photo_make_cover),
                                leadingIcon = loyalty.card.wallet.ui.icons.flip_to_front,
                                onClick = {
                                    onPhotoMenuChange(null)
                                    onMakeCover(photo)
                                },
                            )
                        }
                        AppDropdownMenuItem(
                            text = stringResource(R.string.photo_edit),
                            leadingIcon = loyalty.card.wallet.ui.icons.edit,
                            onClick = {
                                onPhotoMenuChange(null)
                                onEditPhoto(photo.id)
                            },
                        )
                        AppDropdownMenuItem(
                            text = stringResource(R.string.photo_delete),
                            leadingIcon = loyalty.card.wallet.ui.icons.delete,
                            onClick = {
                                onPhotoMenuChange(null)
                                onDeletePhoto(photo)
                            },
                        )
                    }
                }
            }
        }
    } else if (card != null) {
        // Card face for photo-less cards: the generated preview shown on
        // the main screen; tap to recolor it.
        Text(
            text = stringResource(R.string.card_view),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 20.dp, top = 4.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        ) {
            MiniTile(
                selected = showCardColor,
                onClick = onShowCardColor,
                modifier = Modifier.width(photoTileWidth),
            ) {
                GeneratedPreview(card.name, card.appearance)
            }
        }
    }
}

/** Code thumbnails: tap activates or opens menu if already active; long press without moving opens menu, dragging reorders live. */
@Composable
private fun CodeStripSection(
    codes: List<Code>,
    displayedCodes: List<Code>,
    currentCode: Code,
    codeTileWidth: Dp,
    codeRowState: LazyListState,
    codeDd: DragDropState<Long>,
    codeMenuFor: Code?,
    onCodeMenuChange: (Code?) -> Unit,
    onSelectCode: (Int) -> Unit,
    onCodeBounds: (Rect) -> Unit,
    onCodeDragStart: (Code) -> Unit,
    onCodeDrop: (DragResult<Long>) -> Unit,
    onCodeCancel: () -> Unit,
    onMakeMain: (Code) -> Unit,
    onEditCode: (Code) -> Unit,
    onDeleteCode: (Code) -> Unit,
) {
    LazyRow(
        state = codeRowState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .onGloballyPositioned { onCodeBounds(it.boundsInWindow()) },
    ) {
        itemsIndexed(displayedCodes, key = { _, code -> code.id }) { i, code ->
            val isActive = code.id == currentCode.id
            Box(modifier = Modifier.animateItem()) {
                MiniTile(
                    selected = isActive || codeMenuFor == code,
                    onClick = {
                        if (isActive) {
                            onCodeMenuChange(code)
                        } else {
                            val targetPage = codes.indexOfFirst { it.id == code.id }
                            if (targetPage >= 0) onSelectCode(targetPage)
                        }
                    },
                    modifier =
                        Modifier
                            .width(codeTileWidth)
                            .dragDropItem(
                                state = codeDd,
                                id = code.id,
                                slotIndex = i,
                                freezeSlotsWhileActive = true,
                                onDragStarted = { onCodeDragStart(code) },
                                onDrop = onCodeDrop,
                                onCancel = onCodeCancel,
                            ).graphicsLayer { alpha = if (codeDd.draggingId == code.id) 0.3f else 1f },
                ) {
                    CodeThumbnail(code)
                }
                AppDropdownMenu(expanded = codeMenuFor == code, onDismissRequest = { onCodeMenuChange(null) }) {
                    CodeMenuItems(
                        code = code,
                        isFirst = i == 0,
                        onMakeMain = {
                            onCodeMenuChange(null)
                            onMakeMain(code)
                        },
                        onEdit = {
                            onCodeMenuChange(null)
                            onEditCode(code)
                        },
                        onDelete = {
                            onCodeMenuChange(null)
                            onDeleteCode(code)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyCodesPlaceholder(onAction: (AddAction) -> Unit) {
    Column(
        modifier =
            Modifier
                .widthIn(max = 400.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            qr_code_2,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(56.dp),
        )
        Spacer(Modifier.height(12.dp))
        Text(
            stringResource(R.string.card_no_codes),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.card_no_codes_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(20.dp))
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

/** Scrolls a horizontal row while a dragged item is near its edges. */
@Composable
private fun HorizontalAutoScroll(
    dd: DragDropState<Long>,
    bounds: Rect?,
    state: LazyListState,
    density: androidx.compose.ui.unit.Density,
    onScrolled: () -> Unit,
) {
    val currentOnScrolled by rememberUpdatedState(onScrolled)
    LaunchedEffect(dd.draggingId, bounds) {
        val threshold = with(density) { 48.dp.toPx() }
        val step = with(density) { 12.dp.toPx() }
        while (dd.isActive) {
            val b = bounds
            if (b != null && dd.hasMoved) {
                val x = dd.dragCenter.x
                val delta =
                    when {
                        x < b.left + threshold -> -step * ((b.left + threshold - x) / threshold).coerceIn(0.2f, 1f)
                        x > b.right - threshold -> step * ((x - (b.right - threshold)) / threshold).coerceIn(0.2f, 1f)
                        else -> 0f
                    }
                if (delta != 0f) {
                    val scrolled = state.scrollBy(delta)
                    if (scrolled != 0f) {
                        dd.shiftSlots(Offset(-scrolled, 0f))
                        currentOnScrolled()
                    }
                }
            }
            delay(16)
        }
    }
}

private fun <T> moveToIndex(
    items: List<T>,
    draggingId: Long?,
    targetIndex: Int?,
    id: (T) -> Long,
): List<T> {
    if (draggingId == null || targetIndex == null) return items
    val dragged = items.firstOrNull { id(it) == draggingId } ?: return items
    val currentIndex = items.indexOfFirst { id(it) == draggingId }
    if (currentIndex < 0 || currentIndex == targetIndex) return items
    val base = items.filter { id(it) != draggingId }.toMutableList()
    base.add(targetIndex.coerceIn(0, base.size), dragged)
    return base
}

/** Context actions of a single code, shared by the card and tile menus. */
@Composable
private fun CodeMenuItems(
    code: Code,
    isFirst: Boolean,
    onMakeMain: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    if (!isFirst) {
        AppDropdownMenuItem(
            text = stringResource(R.string.code_make_main),
            leadingIcon = loyalty.card.wallet.ui.icons.flip_to_front,
            onClick = onMakeMain,
        )
    }
    AppDropdownMenuItem(
        text = stringResource(R.string.code_edit),
        leadingIcon = loyalty.card.wallet.ui.icons.edit,
        onClick = onEdit,
    )
    AppDropdownMenuItem(
        text = stringResource(R.string.code_delete),
        leadingIcon = loyalty.card.wallet.ui.icons.delete,
        onClick = onDelete,
    )
}

/** Main code presentation: pager of card-proportioned barcodes. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CodePagerCard(
    codes: List<Code>,
    pagerState: PagerState,
    currentIndex: Int,
    availableWidth: Dp,
    maxCardHeight: Dp,
    onOpenCode: (Int) -> Unit,
    onMakeMain: (Code) -> Unit,
    onEditCode: (Code) -> Unit,
    onDeleteCode: (Code) -> Unit,
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    var cardMenuOpen by remember { mutableStateOf(false) }
    val textStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
    // Fixed one-line slot keeps the card height stable across codes of varying length.
    val oneLineHeight = with(density) { textStyle.lineHeight.toDp() + 2.dp }
    val chromeHeight = 24.dp + 10.dp + oneLineHeight
    val maxBarcodeHeight = (maxCardHeight - chromeHeight).coerceAtLeast(48.dp)
    val innerMaxWidth = (minOf(availableWidth - 32.dp, 480.dp) - 24.dp).coerceAtLeast(80.dp)
    val whiteWidth = minOf(innerMaxWidth, maxBarcodeHeight * CARD_RATIO)
    val whiteHeight = whiteWidth / CARD_RATIO

    Box {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier =
                Modifier
                    .width(whiteWidth + 24.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .combinedClickable(
                        onClick = { onOpenCode(currentIndex) },
                        onLongClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            cardMenuOpen = true
                        },
                    ),
        ) {
            Column(
                modifier = Modifier.padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    beyondViewportPageCount = 1,
                ) { page ->
                    codes.getOrNull(page)?.let { code ->
                        val format = BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier =
                                    Modifier
                                        .size(width = whiteWidth, height = whiteHeight)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                CodeBitmap(code.content, format, eager = page == currentIndex)
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(
                                modifier = Modifier.fillMaxWidth().height(oneLineHeight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = code.content,
                                    style = textStyle,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
        codes.getOrNull(currentIndex)?.let { activeCode ->
            AppDropdownMenu(expanded = cardMenuOpen, onDismissRequest = { cardMenuOpen = false }) {
                CodeMenuItems(
                    code = activeCode,
                    isFirst = currentIndex == 0,
                    onMakeMain = {
                        cardMenuOpen = false
                        onMakeMain(activeCode)
                    },
                    onEdit = {
                        cardMenuOpen = false
                        onEditCode(activeCode)
                    },
                    onDelete = {
                        cardMenuOpen = false
                        onDeleteCode(activeCode)
                    },
                )
            }
        }
    }
}

@Composable
private fun CodeBitmap(
    content: String,
    format: BarcodeFormat,
    eager: Boolean,
) {
    val bitmapState =
        remember(content, format) {
            val cached = BarcodeGenerator.cached(content, format, BarcodeGenerator.CARD_SIZE_PX)
            val initial =
                cached
                    ?: if (eager) {
                        runCatching { BarcodeGenerator.render(content, format, BarcodeGenerator.CARD_SIZE_PX) }.getOrNull()
                    } else {
                        null
                    }
            mutableStateOf(initial)
        }
    LaunchedEffect(bitmapState) {
        if (bitmapState.value == null) {
            bitmapState.value = runCatching { BarcodeGenerator.renderAsync(content, format, BarcodeGenerator.CARD_SIZE_PX) }.getOrNull()
        }
    }
    Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
        bitmapState.value?.let {
            Image(
                bitmap = it,
                contentDescription = content,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
private fun CodeThumbnail(code: Code) {
    val format = BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE
    val bitmapState =
        remember(code.content, format) {
            mutableStateOf(BarcodeGenerator.cached(code.content, format, 200))
        }
    LaunchedEffect(bitmapState) {
        if (bitmapState.value == null) {
            bitmapState.value = runCatching { BarcodeGenerator.renderAsync(code.content, format, 200) }.getOrNull()
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.White).padding(5.dp), contentAlignment = Alignment.Center) {
        bitmapState.value?.let {
            Image(
                bitmap = it,
                contentDescription = code.content,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
