package loyalty.card.wallet.ui.card

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.barcode.BarcodeFormat
import loyalty.card.wallet.barcode.BarcodeGenerator
import loyalty.card.wallet.data.Code
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.AppDropdownMenu
import loyalty.card.wallet.ui.components.AppDropdownMenuItem
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.AppTextFieldDone
import loyalty.card.wallet.ui.components.ColorSwatchPicker
import loyalty.card.wallet.ui.components.ConfirmDestructiveDialog
import loyalty.card.wallet.ui.components.DialogButton
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.dnd.DragDropState
import loyalty.card.wallet.ui.dnd.DragResult
import loyalty.card.wallet.ui.dnd.dragDropItem
import loyalty.card.wallet.ui.dnd.dragDropRoot
import loyalty.card.wallet.ui.dnd.rememberDragDropState
import loyalty.card.wallet.ui.home.AddFabMenu
import loyalty.card.wallet.ui.home.GenerateCodeDialog
import loyalty.card.wallet.ui.home.GeneratedPreview
import loyalty.card.wallet.ui.home.MiniTile
import loyalty.card.wallet.ui.home.rememberPhotoActions
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.check
import loyalty.card.wallet.ui.icons.more_vert
import loyalty.card.wallet.ui.icons.qr_code_2
import java.io.File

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

    val pagerState = rememberPagerState(pageCount = { codes.size })
    val currentIndex = pagerState.currentPage.coerceIn(0, (codes.size - 1).coerceAtLeast(0))
    val currentCode = codes.getOrNull(currentIndex)

    var editingTitle by remember(cardId) { mutableStateOf(false) }
    // Title edits stay in a draft; the wallet is written only when editing is confirmed.
    var titleDraft by remember(cardId) { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDeleteCard by remember { mutableStateOf(false) }
    var editingCode by remember { mutableStateOf<Code?>(null) }
    var confirmDeleteCode by remember { mutableStateOf<Code?>(null) }
    var photoMenu by remember { mutableStateOf<Photo?>(null) }
    var confirmDeletePhoto by remember { mutableStateOf<Photo?>(null) }
    var showGenerate by remember { mutableStateOf(false) }
    var codeMenuOpen by remember { mutableStateOf(false) }
    var codeMenuFor by remember { mutableStateOf<Code?>(null) }
    var showCardColor by remember { mutableStateOf(false) }
    var closing by remember(cardId) { mutableStateOf(false) }

    fun closeOnce() {
        if (!closing) {
            closing = true
            onBack()
        }
    }

    fun startTitleEdit() {
        titleDraft = card?.name.orEmpty()
        editingTitle = true
    }

    fun commitTitle() {
        editingTitle = false
        val target = card ?: return
        if (titleDraft != target.name) container.applicationScope.launch { container.wallet.renameCard(target.id, titleDraft) }
    }

    BackHandler(enabled = editingTitle) { editingTitle = false }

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

    // Keep the pager on a valid page when codes change.
    LaunchedEffect(codes.size) {
        if (pagerState.currentPage >= codes.size && codes.isNotEmpty()) pagerState.scrollToPage(codes.size - 1)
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
        val curPreview = codePreviewIndex ?: codes.indexOfFirst { it.id == draggedId }.takeIf { it >= 0 } ?: return
        val hitSlot = codeDd.slotAt(codeDd.dragCenter, curPreview) ?: return
        if (hitSlot in displayedCodes.indices && hitSlot != curPreview) {
            codePreviewIndex = hitSlot
        }
    }

    fun evaluatePhotoTarget() {
        val draggedId = photoDd.draggingId ?: return
        val curPreview = photoPreviewIndex ?: photos.indexOfFirst { it.id == draggedId }.takeIf { it >= 0 } ?: return
        val hitSlot = photoDd.slotAt(photoDd.dragCenter, curPreview) ?: return
        if (hitSlot in displayedPhotos.indices && hitSlot != curPreview) {
            photoPreviewIndex = hitSlot
        }
    }

    LaunchedEffect(codeDd.draggingId, codeDd.dragCenter, codeDd.slotRects.size) {
        if (codeDd.draggingId != null) evaluateCodeTarget()
    }
    LaunchedEffect(photoDd.draggingId, photoDd.dragCenter, photoDd.slotRects.size) {
        if (photoDd.draggingId != null) evaluatePhotoTarget()
    }

    HorizontalAutoScroll(codeDd, codeRowBounds, codeRowState, density, ::evaluateCodeTarget)
    HorizontalAutoScroll(photoDd, photoRowBounds, photoRowState, density, ::evaluatePhotoTarget)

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

    fun handleAdd(action: loyalty.card.wallet.ui.home.AddAction) {
        when (action) {
            loyalty.card.wallet.ui.home.AddAction.TAKE_PHOTO -> photoActions.takePhoto()
            loyalty.card.wallet.ui.home.AddAction.PICK_FILE -> photoActions.pickFile()
            loyalty.card.wallet.ui.home.AddAction.GENERATE -> showGenerate = true
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    TooltipIconButton(onClick = onBack, tooltip = stringResource(R.string.tooltip_back)) {
                        Icon(arrow_back, contentDescription = stringResource(R.string.back))
                    }
                },
                title = {
                    if (editingTitle && card != null) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AppTextFieldDone(
                                value = titleDraft,
                                onValueChange = { titleDraft = it },
                                onDone = { commitTitle() },
                                placeholder = stringResource(R.string.card_name_hint),
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = { commitTitle() },
                            ) { Icon(check, contentDescription = stringResource(R.string.done)) }
                        }
                    } else {
                        Text(
                            text = card?.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.card_title),
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { startTitleEdit() },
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
                                val coverFile = photos.firstOrNull()?.let { container.wallet.photos.file(it.file) }
                                val label = card?.name?.takeIf { it.isNotBlank() } ?: context.getString(R.string.card_title)
                                scope.launch {
                                    val ok = container.shortcuts.requestPin(cardId, label, coverFile)
                                    snackbar.showSnackbar(
                                        context.getString(if (ok) R.string.shortcut_created else R.string.shortcut_failed),
                                    )
                                }
                            },
                        )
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
        floatingActionButton = { AddFabMenu(tooltip = stringResource(R.string.tooltip_add_card), onAction = ::handleAdd) },
        snackbarHost = { AppSnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        if (wallet != null && card == null) {
            // Deleted elsewhere (e.g. from a shortcut while open).
            LaunchedEffect(Unit) { closeOnce() }
            return@Scaffold
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .dragDropRoot(codeDd)
                    .dragDropRoot(photoDd),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    if (currentCode == null) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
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
                        }
                    } else {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize(),
                            beyondViewportPageCount = 1,
                        ) { page ->
                            codes.getOrNull(page)?.let { code ->
                                CodeBlock(
                                    code = code,
                                    selected = page == currentIndex,
                                    onOpen = { onShow(page) },
                                )
                            }
                        }
                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp)) {
                            TooltipIconButton(onClick = { codeMenuOpen = true }, tooltip = stringResource(R.string.tooltip_more)) {
                                Icon(
                                    more_vert,
                                    contentDescription = stringResource(R.string.tooltip_more),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AppDropdownMenu(
                                expanded = codeMenuOpen,
                                onDismissRequest = { codeMenuOpen = false },
                            ) {
                                currentCode.let { code ->
                                    CodeMenuItems(
                                        code = code,
                                        isFirst = codes.firstOrNull()?.id == code.id,
                                        onMakeMain = {
                                            codeMenuOpen = false
                                            container.applicationScope.launch {
                                                container.wallet.reorderCodes(
                                                    cardId,
                                                    listOf(code.id) + codes.filter { it.id != code.id }.map { it.id },
                                                )
                                            }
                                        },
                                        onEdit = {
                                            codeMenuOpen = false
                                            editingCode = code
                                        },
                                        onDelete = {
                                            codeMenuOpen = false
                                            confirmDeleteCode = code
                                        },
                                    )
                                }
                            }
                        }
                        if (codes.size > 1) {
                            Row(
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                repeat(codes.size) { i ->
                                    Box(
                                        modifier =
                                            Modifier
                                                .size(if (i == currentIndex) 8.dp else 6.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (i == currentIndex) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                                                    },
                                                ),
                                    )
                                }
                            }
                        }
                    }
                }

                // Code thumbnails: tap opens menu, long press reorders live.
                if (codes.isNotEmpty()) {
                    LazyRow(
                        state = codeRowState,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .height(68.dp)
                                .onGloballyPositioned { codeRowBounds = it.boundsInWindow() },
                    ) {
                        itemsIndexed(displayedCodes, key = { _, code -> code.id }) { i, code ->
                            Box(modifier = Modifier.animateItem()) {
                                MiniTile(
                                    selected = code.id == currentCode?.id,
                                    onClick = { codeMenuFor = code },
                                    modifier =
                                        Modifier
                                            .width(104.dp)
                                            .dragDropItem(
                                                state = codeDd,
                                                id = code.id,
                                                slotIndex = i,
                                                freezeSlotsWhileActive = true,
                                                onDragStarted = {
                                                    codePreviewIndex = codes.indexOfFirst { it.id == code.id }.takeIf { it >= 0 }
                                                    hapticTick()
                                                },
                                                onDrop = ::handleCodeDrop,
                                                onCancel = { codePreviewIndex = null },
                                            ).graphicsLayer { alpha = if (codeDd.draggingId == code.id) 0.3f else 1f },
                                ) {
                                    CodeThumbnail(code)
                                }
                                AppDropdownMenu(expanded = codeMenuFor == code, onDismissRequest = { codeMenuFor = null }) {
                                    CodeMenuItems(
                                        code = code,
                                        isFirst = i == 0,
                                        onMakeMain = {
                                            codeMenuFor = null
                                            container.applicationScope.launch {
                                                container.wallet.reorderCodes(
                                                    cardId,
                                                    listOf(code.id) + codes.filter { it.id != code.id }.map { it.id },
                                                )
                                            }
                                        },
                                        onEdit = {
                                            codeMenuFor = null
                                            editingCode = code
                                        },
                                        onDelete = {
                                            codeMenuFor = null
                                            confirmDeleteCode = code
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Photos: cover first; tap opens the context menu, long press reorders live.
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
                        contentPadding = PaddingValues(start = 16.dp, end = 88.dp, top = 6.dp, bottom = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .onGloballyPositioned { photoRowBounds = it.boundsInWindow() },
                    ) {
                        itemsIndexed(displayedPhotos, key = { _, photo -> photo.id }) { i, photo ->
                            Box(modifier = Modifier.animateItem()) {
                                MiniTile(
                                    selected = photoMenu == photo,
                                    onClick = { photoMenu = photo },
                                    modifier =
                                        Modifier
                                            .width(152.dp)
                                            .dragDropItem(
                                                state = photoDd,
                                                id = photo.id,
                                                slotIndex = i,
                                                freezeSlotsWhileActive = true,
                                                onDragStarted = {
                                                    photoPreviewIndex = photos.indexOfFirst { it.id == photo.id }.takeIf { it >= 0 }
                                                    hapticTick()
                                                },
                                                onDrop = ::handlePhotoDrop,
                                                onCancel = { photoPreviewIndex = null },
                                            ).graphicsLayer { alpha = if (photoDd.draggingId == photo.id) 0.3f else 1f },
                                ) {
                                    AsyncImage(
                                        model = container.wallet.photos.file(photo.file),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                                AppDropdownMenu(expanded = photoMenu == photo, onDismissRequest = { photoMenu = null }) {
                                    if (i > 0) {
                                        AppDropdownMenuItem(
                                            text = stringResource(R.string.photo_make_cover),
                                            leadingIcon = loyalty.card.wallet.ui.icons.flip_to_front,
                                            onClick = {
                                                photoMenu = null
                                                container.applicationScope.launch {
                                                    container.wallet.reorderPhotos(
                                                        cardId,
                                                        listOf(photo.id) + photos.filter { it.id != photo.id }.map { it.id },
                                                    )
                                                }
                                            },
                                        )
                                    }
                                    AppDropdownMenuItem(
                                        text = stringResource(R.string.photo_edit),
                                        leadingIcon = loyalty.card.wallet.ui.icons.edit,
                                        onClick = {
                                            photoMenu = null
                                            onEditPhoto(photo.id)
                                        },
                                    )
                                    AppDropdownMenuItem(
                                        text = stringResource(R.string.photo_delete),
                                        leadingIcon = loyalty.card.wallet.ui.icons.delete,
                                        onClick = {
                                            photoMenu = null
                                            confirmDeletePhoto = photo
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                // Card face for photo-less cards: the generated preview shown on
                // the main screen; tap to recolor it.
                if (photos.isEmpty() && card != null) {
                    Text(
                        text = stringResource(R.string.card_view),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 20.dp, top = 4.dp),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 88.dp, top = 6.dp, bottom = 12.dp),
                    ) {
                        MiniTile(
                            selected = showCardColor,
                            onClick = { showCardColor = true },
                            modifier = Modifier.width(152.dp),
                        ) {
                            GeneratedPreview(card.name, card.color)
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
            scope.launch {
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
    editingCode?.let { code ->
        GenerateCodeDialog(
            onDismiss = { editingCode = null },
            showNameAndColor = false,
            initialColor = 0,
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
            initialColor = 0,
            onCreate = { _, content, format, _ ->
                showGenerate = false
                container.applicationScope.launch { container.wallet.addCode(cardId, content, format.name) }
            },
        )
    }
    if (showCardColor && card != null) {
        // The choice is applied only by OK; Cancel keeps the stored color.
        var pickedColor by remember(card.id) { mutableStateOf(card.color) }
        AppDialog(
            onDismiss = { showCardColor = false },
            title = stringResource(R.string.card_color_title),
            confirm =
                DialogButton(
                    text = stringResource(R.string.ok),
                    onClick = {
                        val target = card
                        if (pickedColor != target.color) {
                            container.applicationScope.launch {
                                container.wallet.setCardColor(
                                    target.id,
                                    pickedColor,
                                )
                            }
                        }
                    },
                ),
            dismiss = DialogButton(text = stringResource(R.string.cancel)),
        ) {
            ColorSwatchPicker(
                selected = pickedColor,
                onSelect = { pickedColor = it },
                customTitle = stringResource(R.string.card_color_title),
                confirmText = stringResource(R.string.ok),
                cancelText = stringResource(R.string.cancel),
            )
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
    LaunchedEffect(dd.draggingId, bounds) {
        val threshold = with(density) { 48.dp.toPx() }
        val step = with(density) { 12.dp.toPx() }
        while (dd.isActive) {
            val b = bounds
            if (b != null) {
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
                        onScrolled()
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

/** Context actions of a single code, shared by the tile menu and the pager menu. */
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

/** Main code presentation: barcode over its text, tap to open full screen. */
@Composable
private fun CodeBlock(
    code: Code,
    selected: Boolean,
    onOpen: () -> Unit,
) {
    val format = BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier =
            Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .clickable(onClick = onOpen),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                CodeBitmap(code.content, format)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = code.content,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CodeBitmap(
    content: String,
    format: BarcodeFormat,
) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, content, format) {
        value = runCatching { BarcodeGenerator.renderAsync(content, format, 1024) }.getOrNull()
    }
    Box(modifier = Modifier.fillMaxSize().padding(10.dp), contentAlignment = Alignment.Center) {
        bitmap?.let {
            Image(bitmap = it, contentDescription = content, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
        }
    }
}

@Composable
private fun CodeThumbnail(code: Code) {
    val format = BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE
    val bitmap by produceState<ImageBitmap?>(initialValue = null, code.content, format) {
        value = runCatching { BarcodeGenerator.renderAsync(code.content, format, 200) }.getOrNull()
    }
    Box(modifier = Modifier.fillMaxSize().background(Color.White).padding(5.dp), contentAlignment = Alignment.Center) {
        bitmap?.let {
            Image(
                bitmap = it,
                contentDescription = code.content,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
