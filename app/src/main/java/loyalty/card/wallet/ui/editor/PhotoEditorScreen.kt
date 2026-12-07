package loyalty.card.wallet.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.EditorSource
import loyalty.card.wallet.R
import loyalty.card.wallet.barcode.BarcodeScanner
import loyalty.card.wallet.barcode.ScannedCode
import loyalty.card.wallet.data.Background
import loyalty.card.wallet.data.BackgroundType
import loyalty.card.wallet.data.BlurMethod
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.DEFAULT_CARD_COLOR
import loyalty.card.wallet.data.PhotoEdit
import loyalty.card.wallet.imaging.BitmapIo
import loyalty.card.wallet.imaging.CardComposer
import loyalty.card.wallet.imaging.CardDetector
import loyalty.card.wallet.ui.components.AppButtonGroup
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.ColorSwatchPicker
import loyalty.card.wallet.ui.components.DialogButton
import loyalty.card.wallet.ui.components.SettingSliderRow
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.home.CardShape
import loyalty.card.wallet.ui.home.barcodeFormatName
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.arrow_drop_down
import loyalty.card.wallet.ui.icons.blur_on
import loyalty.card.wallet.ui.icons.filter_center_focus
import loyalty.card.wallet.ui.icons.image
import loyalty.card.wallet.ui.icons.refresh
import loyalty.card.wallet.ui.icons.rotate_left
import loyalty.card.wallet.ui.icons.rotate_right

private const val PREVIEW_W = CardComposer.PREVIEW_MAX_EDGE
private val PREVIEW_H = (PREVIEW_W / CARD_RATIO).toInt()

private enum class EditorTab {
    PERSPECTIVE,
    BACKGROUND,
}

private data class ScanCacheKey(
    val source: Bitmap,
    val quad: List<Float>,
)

private data class LoadedEditorPhoto(
    val bitmap: Bitmap,
    val edit: PhotoEdit,
    val detectedQuad: FloatArray?,
    val photoId: Long?,
    val existingOriginalName: String?,
    val existingOriginalBytes: Long,
)

/**
 * Non-scrolling photo editor: full-height perspective framing and rotation on
 * the main tab, live card preview and background styling on the second tab, and
 * preview + barcode selection + collapsible save options in a save dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(
    container: AppContainer,
    cardId: Long,
    folderId: Long?,
    onDone: () -> Unit,
    onCardCreated: (Long) -> Unit,
) {
    val context = LocalContext.current
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    val scope = rememberCoroutineScope()

    // ---- Source loading ----
    // Bitmaps are released by garbage collection: background renders may still
    // read them after this screen is disposed, so recycling by hand would race.
    var source by remember { mutableStateOf<Bitmap?>(null) }
    var state by remember { mutableStateOf<EditorState?>(null) }
    var photoId by remember { mutableStateOf<Long?>(null) }
    var existingOriginalName by remember { mutableStateOf<String?>(null) }
    var existingOriginalBytes by remember { mutableLongStateOf(0L) }
    var initialEdit by remember { mutableStateOf(PhotoEdit()) }
    var detectedQuad by remember { mutableStateOf<FloatArray?>(null) }
    var rotationTurns by remember { mutableIntStateOf(0) }
    var redetecting by remember { mutableStateOf(false) }
    var loadFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var tab by remember { mutableStateOf(EditorTab.PERSPECTIVE) }
    var cornerDrag by remember { mutableStateOf<CornerDrag?>(null) }
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var cachedScanKey by remember { mutableStateOf<ScanCacheKey?>(null) }
    var cachedScanned by remember { mutableStateOf<List<ScannedCode>>(emptyList()) }
    var keepOriginal by remember(settings.keepPhotoOriginals) { mutableStateOf(settings.keepPhotoOriginals) }

    LaunchedEffect(Unit) {
        val src = container.pendingEditorSource
        container.pendingEditorSource = null
        val loaded: LoadedEditorPhoto? =
            withContext(Dispatchers.IO) {
                when (src) {
                    is EditorSource.NewPhoto -> {
                        // The cached copy is consumed here; it must not outlive the decode.
                        val decoded =
                            try {
                                BitmapIo.decodeScaled(src.file, CardComposer.ORIGINAL_MAX_EDGE)
                            } finally {
                                src.file.delete()
                            }
                        decoded?.let { bmp ->
                            val detected = withContext(Dispatchers.Default) { runCatching { CardDetector.detect(bmp) }.getOrNull() }
                            LoadedEditorPhoto(
                                bitmap = bmp,
                                edit = PhotoEdit(quad = detected?.toList().orEmpty()),
                                detectedQuad = detected,
                                photoId = null,
                                existingOriginalName = null,
                                existingOriginalBytes = 0L,
                            )
                        }
                    }
                    is EditorSource.EditPhoto -> {
                        val data = container.wallet.awaitLoaded()
                        val photo = data.photos.firstOrNull { it.id == src.photoId }
                        photo?.let { p ->
                            val origFile =
                                p.original
                                    ?.takeIf { it.isNotBlank() }
                                    ?.let { container.wallet.photos.file(it) }
                                    ?.takeIf { it.exists() }
                            val fileToDecode = origFile ?: container.wallet.photos.file(p.file)
                            // When no original exists, p.file already has the previous edit baked in.
                            val editToUse = if (origFile != null) p.edit else PhotoEdit()
                            BitmapIo.decodeScaled(fileToDecode, CardComposer.ORIGINAL_MAX_EDGE)?.let { bmp ->
                                LoadedEditorPhoto(
                                    bitmap = bmp,
                                    edit = editToUse,
                                    detectedQuad = null,
                                    photoId = p.id,
                                    existingOriginalName = if (origFile != null) p.original else null,
                                    existingOriginalBytes = origFile?.length() ?: 0L,
                                )
                            }
                        }
                    }
                    null -> {
                        null
                    }
                }
            }
        if (loaded == null) {
            loadFailed = true
        } else {
            source = loaded.bitmap
            detectedQuad = loaded.detectedQuad
            photoId = loaded.photoId
            existingOriginalName = loaded.existingOriginalName
            existingOriginalBytes = loaded.existingOriginalBytes
            // A stored crop was recorded against the corrected image; fold it
            // into the quad so one frame reproduces the stored look.
            val folded = foldCropIntoQuad(loaded.edit, loaded.bitmap.width, loaded.bitmap.height)
            val editorState = EditorState(folded)
            state = editorState
            initialEdit = editorState.edit()
        }
    }

    LaunchedEffect(loadFailed) {
        if (loadFailed) {
            snackbar.showSnackbar(context.getString(R.string.editor_load_failed))
            onDone()
        }
    }

    val src = source
    val st = state
    val activeQuad = remember(st, st?.quad) { st?.quad?.toList().orEmpty() }
    val dirty = st != null && (st.edit() != initialEdit || rotationTurns % 4 != 0)
    val canReset = st != null && (!st.isDefault() || rotationTurns % 4 != 0)

    fun requestClose() {
        if (saving) return
        if (dirty) confirmDiscard = true else onDone()
    }
    BackHandler { requestClose() }

    fun rotate(clockwise: Boolean) {
        val s = source ?: return
        val cur = state ?: return
        val q = cur.rotatedGeometry(clockwise)
        source = rotateBitmap(s, if (clockwise) 90f else -90f)
        cur.applyRotated(q)
        rotationTurns += if (clockwise) 1 else -1
    }

    // Two-stage reset when auto-detect is available; when nothing is left to reset,
    // re-runs card detection on the current image.
    fun onResetOrRescan() {
        val cur = state ?: return
        val s = source ?: return
        if (redetecting) return

        if (canReset) {
            val turns = ((rotationTurns % 4) + 4) % 4
            if (turns != 0) {
                source = rotateBitmap(s, -turns * 90f)
                rotationTurns = 0
            }
            val detected = detectedQuad
            val atDetected = detected != null && cur.quad.contentEquals(detected) && cur.background == Background() && turns == 0
            if (detected != null && !atDetected) {
                cur.resetTo(detected)
            } else {
                cur.reset()
            }
        } else {
            val turnsAtStart = rotationTurns
            redetecting = true
            scope.launch {
                val detected =
                    withContext(Dispatchers.Default) {
                        runCatching { CardDetector.detect(s) }.getOrNull()
                    }
                redetecting = false
                if (detected != null && rotationTurns == turnsAtStart) {
                    cur.updateQuad(detected)
                    detectedQuad = detected
                }
            }
        }
    }

    // ---- Background-tab preview: cache perspective warp across background edits ----
    val correctedPreview by produceState<Bitmap?>(
        initialValue = null,
        tab == EditorTab.BACKGROUND,
        src,
        activeQuad,
    ) {
        if (tab != EditorTab.BACKGROUND) return@produceState
        val s = src ?: return@produceState
        val e = PhotoEdit(quad = activeQuad)
        value =
            withContext(Dispatchers.Default) {
                runCatching { CardComposer.correct(s, e, CardComposer.PREVIEW_MAX_EDGE) }.getOrNull()
            }
    }

    // ---- Live card preview (computed only while the Background tab is active) ----
    val preview by produceState<ImageBitmap?>(
        initialValue = null,
        tab == EditorTab.BACKGROUND,
        correctedPreview,
        st?.background,
    ) {
        if (tab != EditorTab.BACKGROUND) return@produceState
        val corrected = correctedPreview ?: return@produceState
        val bg = st?.background ?: return@produceState
        if (value != null) delay(16)
        val bmp =
            withContext(Dispatchers.Default) {
                runCatching { CardComposer.compose(corrected, bg, PREVIEW_W, PREVIEW_H) }.getOrNull()
            }
        value = bmp?.asImageBitmap()
    }

    // ---- Pre-scan on the Background tab and share the result with SavePhotoDialog ----
    val scanKey = if (src != null && st != null) ScanCacheKey(src, activeQuad) else null
    val activeScanKey = if (tab == EditorTab.BACKGROUND || showSaveDialog) scanKey else null
    LaunchedEffect(activeScanKey) {
        val key = activeScanKey ?: return@LaunchedEffect
        if (cachedScanKey == key) return@LaunchedEffect
        if (!showSaveDialog) {
            // Let the background preview render before scanning; wake immediately if Save is tapped.
            withTimeoutOrNull(180) {
                snapshotFlow { showSaveDialog }.first { it }
            }
        }
        val codes =
            withContext(Dispatchers.Default) {
                runCatching {
                    val corrected =
                        CardComposer.correct(
                            key.source,
                            PhotoEdit(quad = key.quad),
                            CardComposer.SCAN_MAX_EDGE,
                        )
                    try {
                        BarcodeScanner.scan(corrected)
                    } finally {
                        if (corrected !== key.source) corrected.recycle()
                    }
                }.getOrDefault(emptyList())
            }
        cachedScanned = codes
        cachedScanKey = key
    }

    fun save(selectedCodes: List<ScannedCode>) {
        val s = src ?: return
        val e = st?.edit() ?: return
        val q = st.quality
        if (saving) return
        saving = true
        val rotated = rotationTurns % 4 != 0
        val redundant = CardComposer.isRedundantOriginal(s.width, s.height, e)
        val storeOriginal = keepOriginal && !redundant
        val reusedOriginal = existingOriginalName?.takeIf { storeOriginal && !rotated }
        val storedEdit = if (storeOriginal) e else PhotoEdit()
        // Starts and resumes on Main for state updates and navigation; heavy work stays on IO.
        container.applicationScope.launch(Dispatchers.Main.immediate) {
            val (ok, createdId) =
                withContext(Dispatchers.IO) {
                    var createdCardId: Long? = null
                    val files = container.wallet.photos
                    val bakedName = files.newName()
                    val newOriginalName = if (storeOriginal && reusedOriginal == null) files.newName() else null
                    val finalOriginalName = reusedOriginal ?: newOriginalName
                    var wroteBaked = false
                    var wroteNewOriginal = false
                    val result =
                        runCatching {
                            val corrected = CardComposer.correct(s, e, CardComposer.OUTPUT_WIDTH)
                            val baked =
                                try {
                                    CardComposer.compose(
                                        corrected,
                                        e.background,
                                        CardComposer.OUTPUT_WIDTH,
                                        CardComposer.OUTPUT_HEIGHT,
                                    )
                                } finally {
                                    if (corrected !== s) corrected.recycle()
                                }
                            try {
                                BitmapIo.writeJpeg(baked, q, files.file(bakedName))
                                wroteBaked = true
                            } finally {
                                if (baked !== s) baked.recycle()
                            }
                            if (newOriginalName != null) {
                                // Fixed quality avoids generation loss when the card quality slider is lowered.
                                BitmapIo.writeJpeg(s, CardComposer.ORIGINAL_QUALITY, files.file(newOriginalName))
                                wroteNewOriginal = true
                            }
                            val target =
                                if (cardId < 0) {
                                    container.wallet.addCard("", DEFAULT_CARD_COLOR, folderId).also { createdCardId = it }
                                } else {
                                    cardId
                                }
                            container.wallet.savePhoto(
                                target,
                                photoId,
                                bakedName,
                                finalOriginalName,
                                storedEdit,
                                selectedCodes.map { it.content to it.format.name },
                            )
                            true
                        }
                    if (result.isFailure) {
                        // Nothing half-made may remain; existingOriginalName is untouched on disk.
                        if (wroteBaked) files.delete(bakedName)
                        if (wroteNewOriginal && newOriginalName != null) files.delete(newOriginalName)
                        createdCardId?.let { container.wallet.deleteCard(it) }
                        false to null
                    } else {
                        true to createdCardId
                    }
                }
            saving = false
            showSaveDialog = false
            if (ok) {
                if (createdId != null) onCardCreated(createdId) else onDone()
            } else {
                snackbar.showSnackbar(context.getString(R.string.editor_save_failed))
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    TooltipIconButton(onClick = ::requestClose, tooltip = stringResource(R.string.tooltip_back)) {
                        Icon(arrow_back, contentDescription = stringResource(R.string.back))
                    }
                },
                title = { Text(stringResource(R.string.editor_title), fontWeight = FontWeight.SemiBold) },
                actions = {
                    TooltipIconButton(
                        onClick = ::onResetOrRescan,
                        tooltip = stringResource(R.string.tooltip_reset),
                        enabled = st != null && !redetecting,
                    ) {
                        Icon(refresh, contentDescription = stringResource(R.string.tooltip_reset))
                    }
                },
            )
        },
        snackbarHost = { AppSnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        val imageBitmap = remember(src) { src?.asImageBitmap() }
        if (imageBitmap == null || st == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                LinearProgressIndicator(Modifier.fillMaxWidth(0.5f))
            }
            return@Scaffold
        }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .onGloballyPositioned { rootPosition = it.positionInWindow() },
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                AppButtonGroup(
                    options =
                        listOf(
                            stringResource(R.string.editor_tool_perspective),
                            stringResource(R.string.editor_background),
                        ),
                    selected = if (tab == EditorTab.PERSPECTIVE) 0 else 1,
                    onSelect = { i ->
                        cornerDrag = null
                        tab = if (i == 0) EditorTab.PERSPECTIVE else EditorTab.BACKGROUND
                    },
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (tab) {
                        EditorTab.PERSPECTIVE -> {
                            EditorCanvas(
                                image = imageBitmap,
                                state = st,
                                modifier = Modifier.fillMaxSize(),
                                onCornerDrag = { cornerDrag = it },
                            )
                        }
                        EditorTab.BACKGROUND -> {
                            BackgroundTabContent(
                                state = st,
                                preview = preview,
                                modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                            )
                        }
                    }
                }

                // Bottom bar: rotation pair in Perspective mode on the left; Save anchored on the right.
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (tab == EditorTab.PERSPECTIVE) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            TooltipIconButton(
                                onClick = { rotate(clockwise = false) },
                                tooltip = stringResource(R.string.tooltip_rotate_left),
                            ) {
                                Icon(rotate_left, contentDescription = stringResource(R.string.tooltip_rotate_left))
                            }
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        ) {
                            TooltipIconButton(
                                onClick = { rotate(clockwise = true) },
                                tooltip = stringResource(R.string.tooltip_rotate_right),
                            ) {
                                Icon(rotate_right, contentDescription = stringResource(R.string.tooltip_rotate_right))
                            }
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = { showSaveDialog = true },
                    ) {
                        Text(
                            text = stringResource(R.string.editor_save),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 28.dp, vertical = 14.dp),
                        )
                    }
                }
            }

            // Magnifier above everything while a handle is dragged.
            cornerDrag?.let { drag ->
                Magnifier(
                    image = imageBitmap,
                    point = st.guidePoint(drag.index),
                    fingerLocal = drag.fingerInWindow - rootPosition,
                    canvasDrawWidthPx = drag.canvasDrawSize.width,
                    canvasDrawHeightPx = drag.canvasDrawSize.height,
                    screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() },
                    modifier = Modifier.zIndex(20f),
                )
            }
        }
    }

    if (showSaveDialog && scanKey != null && st != null) {
        val scanning = cachedScanKey != scanKey
        SavePhotoDialog(
            source = scanKey.source,
            edit = st.edit(),
            rotated = rotationTurns % 4 != 0,
            existingOriginalBytes = existingOriginalBytes,
            keepOriginal = keepOriginal,
            onKeepOriginalChange = { on ->
                keepOriginal = on
                container.applicationScope.launch { container.settings.setKeepPhotoOriginals(on) }
            },
            scanned = if (scanning) emptyList() else cachedScanned,
            scanning = scanning,
            quality = st.quality,
            onQualityChange = { st.quality = it },
            saving = saving,
            onDismiss = { showSaveDialog = false },
            onConfirm = { codes -> save(codes) },
        )
    }

    if (confirmDiscard) {
        AppDialog(
            onDismiss = { confirmDiscard = false },
            title = stringResource(R.string.editor_title),
            message = stringResource(R.string.editor_discard_message),
            confirm = DialogButton(text = stringResource(R.string.editor_discard), destructive = true, onClick = onDone),
            dismiss = DialogButton(text = stringResource(R.string.cancel)),
        )
    }
}

@Composable
private fun BackgroundTabContent(
    state: EditorState,
    preview: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        BoxWithConstraints(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            val w = minOf(maxWidth, maxHeight * CARD_RATIO)
            val h = w / CARD_RATIO
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shadowElevation = 2.dp,
                modifier = Modifier.size(w, h),
            ) {
                preview?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize().clip(CardShape),
                    )
                }
            }
        }

        val bgOptions =
            listOf(
                BackgroundType.AUTO to stringResource(R.string.editor_bg_auto),
                BackgroundType.COLOR to stringResource(R.string.editor_bg_color),
                BackgroundType.BLUR to stringResource(R.string.editor_bg_blur),
            )
        AppButtonGroup(
            options = bgOptions.map { it.second },
            selected = bgOptions.indexOfFirst { it.first == state.background.type }.coerceAtLeast(0),
            onSelect = { i -> state.background = state.background.copy(type = bgOptions[i].first) },
        )
        when (state.background.type) {
            BackgroundType.AUTO -> {}
            BackgroundType.COLOR -> {
                ColorSwatchPicker(
                    selected = state.background.color,
                    onSelect = { state.background = state.background.copy(color = it) },
                    onDeselect = { state.background = state.background.copy(type = BackgroundType.AUTO) },
                    customTitle = stringResource(R.string.editor_bg_color),
                    confirmText = stringResource(R.string.ok),
                    cancelText = stringResource(R.string.cancel),
                )
            }
            BackgroundType.BLUR -> {
                AppButtonGroup(
                    options = listOf(stringResource(R.string.editor_blur_scaled), stringResource(R.string.editor_blur_edges)),
                    selected = if (state.background.method == BlurMethod.SCALED) 0 else 1,
                    onSelect = { i ->
                        state.background = state.background.copy(method = if (i == 0) BlurMethod.SCALED else BlurMethod.EDGE_STRETCH)
                    },
                )
                SettingSliderRow(
                    title = stringResource(R.string.editor_blur_strength),
                    value = state.background.radius,
                    range = 2f..40f,
                    valueLabel = { it.toString() },
                    icon = blur_on,
                    onValueChange = { v -> state.background = state.background.copy(radius = v) },
                )
            }
        }
    }
}

@Composable
private fun SavePhotoDialog(
    source: Bitmap,
    edit: PhotoEdit,
    rotated: Boolean,
    existingOriginalBytes: Long,
    keepOriginal: Boolean,
    onKeepOriginalChange: (Boolean) -> Unit,
    scanned: List<ScannedCode>,
    scanning: Boolean,
    quality: Int,
    onQualityChange: (Int) -> Unit,
    saving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (List<ScannedCode>) -> Unit,
) {
    var selection by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    var optionsExpanded by remember { mutableStateOf(false) }
    val compactHeight = LocalConfiguration.current.screenHeightDp < 520

    // Render once per (source, edit) so both the preview and quality sizing stay instant.
    val previewBitmap by produceState<Bitmap?>(initialValue = null, source, edit) {
        value =
            withContext(Dispatchers.Default) {
                runCatching {
                    CardComposer.render(source, edit, PREVIEW_W, PREVIEW_H, PREVIEW_W)
                }.getOrNull()
            }
    }
    val previewImage = remember(previewBitmap) { previewBitmap?.asImageBitmap() }

    val estimatedBakedSize by produceState(0L, previewBitmap, quality) {
        val bmp = previewBitmap ?: return@produceState
        if (value != 0L) delay(80)
        value =
            withContext(Dispatchers.Default) {
                runCatching { BitmapIo.jpegSize(bmp, quality) * 4L }.getOrDefault(0L)
            }
    }

    val isRedundantOriginal =
        remember(source, edit) {
            CardComposer.isRedundantOriginal(source.width, source.height, edit)
        }
    val needsNewOriginalMeasurement = !isRedundantOriginal && (existingOriginalBytes <= 0L || rotated)
    val measuredOriginalSize by produceState(0L, source, needsNewOriginalMeasurement) {
        if (!needsNewOriginalMeasurement) {
            value = 0L
            return@produceState
        }
        value =
            withContext(Dispatchers.Default) {
                runCatching { BitmapIo.jpegSize(source, CardComposer.ORIGINAL_QUALITY) }.getOrDefault(0L)
            }
    }
    val estimatedOriginalSize =
        when {
            !keepOriginal || isRedundantOriginal -> 0L
            existingOriginalBytes > 0L && !rotated -> existingOriginalBytes
            else -> measuredOriginalSize
        }
    val totalEstimatedSize = estimatedBakedSize + estimatedOriginalSize
    val chevronRotation by animateFloatAsState(
        targetValue = if (optionsExpanded) 180f else 0f,
        label = "saveOptionsChevron",
    )

    AppDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.editor_save_title),
        dismissible = !saving,
        maxWidth = if (compactHeight) 640.dp else 560.dp,
        confirm =
            DialogButton(
                text = stringResource(if (saving) R.string.editor_saving else R.string.editor_save),
                busy = saving,
                enabled = !scanning && !saving,
                autoDismiss = false,
                onClick = { onConfirm(scanned.filter { selection[it.key] ?: true }) },
            ),
        dismiss = DialogButton(text = stringResource(R.string.cancel), enabled = !saving),
    ) {
        Column(
            modifier = Modifier.padding(top = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (compactHeight) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SavePreviewCard(
                        preview = previewImage,
                        modifier = Modifier.width(164.dp).aspectRatio(CARD_RATIO),
                    )
                    FoundCodesSection(
                        scanned = scanned,
                        scanning = scanning,
                        selection = selection,
                        saving = saving,
                        listMaxHeight = 104.dp,
                        onToggleCode = { key, on -> selection = selection + (key to on) },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    SavePreviewCard(
                        preview = previewImage,
                        modifier = Modifier.fillMaxWidth(0.75f).widthIn(max = 260.dp).aspectRatio(CARD_RATIO),
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                FoundCodesSection(
                    scanned = scanned,
                    scanning = scanning,
                    selection = selection,
                    saving = saving,
                    listMaxHeight = 148.dp,
                    onToggleCode = { key, on -> selection = selection + (key to on) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { optionsExpanded = !optionsExpanded }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = image,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.editor_save_options),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text =
                                    if (totalEstimatedSize > 0L) {
                                        "$quality% · ${BitmapIo.formatSize(totalEstimatedSize)}"
                                    } else {
                                        "$quality%"
                                    },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                        Icon(
                            imageVector = arrow_drop_down,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp).graphicsLayer { rotationZ = chevronRotation },
                        )
                    }

                    AnimatedVisibility(visible = optionsExpanded) {
                        Column {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                            SettingSliderRow(
                                title = stringResource(R.string.editor_quality),
                                value = quality,
                                range = 40f..100f,
                                valueLabel = { "$it%" },
                                onValueChange = onQualityChange,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                            )
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable(enabled = !saving) { onKeepOriginalChange(!keepOriginal) }
                                        .padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = keepOriginal,
                                    enabled = !saving,
                                    onCheckedChange = onKeepOriginalChange,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.editor_keep_original),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = stringResource(R.string.editor_keep_original_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

@Composable
private fun SavePreviewCard(
    preview: ImageBitmap?,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 2.dp,
        modifier = modifier,
    ) {
        preview?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CardShape),
            )
        }
    }
}

@Composable
private fun FoundCodesSection(
    scanned: List<ScannedCode>,
    scanning: Boolean,
    selection: Map<String, Boolean>,
    saving: Boolean,
    listMaxHeight: androidx.compose.ui.unit.Dp,
    onToggleCode: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (!scanning && scanned.isEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    filter_center_focus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.editor_no_codes),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    filter_center_focus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.editor_codes_found),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (scanning) {
                    Spacer(Modifier.width(4.dp))
                    LinearProgressIndicator(modifier = Modifier.width(48.dp).height(3.dp))
                }
            }
            if (scanned.isNotEmpty()) {
                Column(
                    modifier = Modifier.heightIn(max = listMaxHeight).verticalScroll(rememberScrollState()),
                ) {
                    scanned.forEach { code ->
                        val key = code.key
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !saving) { onToggleCode(key, !(selection[key] ?: true)) }
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = selection[key] ?: true,
                                enabled = !saving,
                                onCheckedChange = { on -> onToggleCode(key, on) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = code.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = stringResource(barcodeFormatName(code.format)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private val ScannedCode.key: String get() = "$format|$content"
