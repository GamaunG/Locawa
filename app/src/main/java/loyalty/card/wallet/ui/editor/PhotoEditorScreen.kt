package loyalty.card.wallet.ui.editor

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.EditorSource
import loyalty.card.wallet.R
import loyalty.card.wallet.barcode.BarcodeScanner
import loyalty.card.wallet.barcode.ScannedCode
import loyalty.card.wallet.data.BackgroundType
import loyalty.card.wallet.data.BlurMethod
import loyalty.card.wallet.data.DEFAULT_CARD_COLOR
import loyalty.card.wallet.data.PhotoEdit
import loyalty.card.wallet.imaging.BitmapIo
import loyalty.card.wallet.imaging.CardComposer
import loyalty.card.wallet.ui.components.AppButtonGroup
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.AppSelectField
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.ColorSwatchPicker
import loyalty.card.wallet.ui.components.DialogButton
import loyalty.card.wallet.ui.components.SettingSliderRow
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.home.barcodeFormatName
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.blur_on
import loyalty.card.wallet.ui.icons.filter_center_focus
import loyalty.card.wallet.ui.icons.format_paint
import loyalty.card.wallet.ui.icons.image
import loyalty.card.wallet.ui.icons.refresh
import loyalty.card.wallet.ui.icons.rotate_right
import loyalty.card.wallet.ui.icons.transform

private const val PREVIEW_W = 480
private val PREVIEW_H = (PREVIEW_W / loyalty.card.wallet.data.CARD_RATIO).toInt()

/**
 * Photo editor opened for every new or existing photo: perspective and crop
 * tools, background, quality, and the checklist of codes scanned from the photo.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(
    container: AppContainer,
    cardId: Long,
    onDone: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current

    // ---- Source loading ----
    var source by remember { mutableStateOf<Bitmap?>(null) }
    val retired = remember { mutableListOf<Bitmap>() }
    var state by remember { mutableStateOf<EditorState?>(null) }
    var photoId by remember { mutableStateOf<Long?>(null) }
    var initialEdit by remember { mutableStateOf(PhotoEdit()) }
    var loadFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by remember { mutableStateOf(false) }
    var tool by remember { mutableStateOf(EditorTool.PERSPECTIVE) }
    var cornerDrag by remember { mutableStateOf<CornerDrag?>(null) }
    var rootPosition by remember { mutableStateOf(Offset.Zero) }
    var canvasInfo by remember { mutableStateOf(Triple(Offset.Zero, 0f, 0f)) }

    DisposableEffect(Unit) {
        onDispose {
            retired.forEach { it.recycle() }
            source?.recycle()
        }
    }

    LaunchedEffect(Unit) {
        val src = container.pendingEditorSource
        container.pendingEditorSource = null
        val loaded: Pair<Bitmap, PhotoEdit>? =
            withContext(Dispatchers.IO) {
                when (src) {
                    is EditorSource.NewPhoto -> {
                        BitmapIo.decodeScaled(src.file, CardComposer.ORIGINAL_MAX_EDGE)?.let { it to PhotoEdit() }
                    }
                    is EditorSource.EditPhoto -> {
                        val data = container.wallet.awaitLoaded()
                        val photo = data.photos.firstOrNull { it.id == src.photoId }
                        photoId = photo?.id
                        photo?.let { p ->
                            BitmapIo
                                .decodeScaled(
                                    container.wallet.photos.file(p.original),
                                    CardComposer.ORIGINAL_MAX_EDGE,
                                )?.let { it to p.edit }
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
            source = loaded.first
            initialEdit = loaded.second
            state = EditorState(loaded.second)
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
    val dirty = st != null && (st.edit() != initialEdit)

    fun requestClose() {
        if (dirty) confirmDiscard = true else onDone()
    }
    BackHandler { requestClose() }

    // ---- Live preview (debounced) ----
    val preview by produceState<ImageBitmap?>(initialValue = null, st?.edit(), src) {
        val s = src ?: return@produceState
        val e = st?.edit() ?: return@produceState
        delay(120)
        val bmp =
            withContext(Dispatchers.Default) {
                runCatching { CardComposer.render(s, e, PREVIEW_W, PREVIEW_H, CardComposer.PREVIEW_MAX_EDGE) }.getOrNull()
            }
        value = bmp?.asImageBitmap()
    }

    // ---- Size estimate (debounced) ----
    val estimatedSize by produceState(0L, st?.edit(), st?.quality, src) {
        val s = src ?: return@produceState
        val e = st?.edit() ?: return@produceState
        val q = st.quality
        delay(450)
        value =
            withContext(Dispatchers.Default) {
                runCatching {
                    val bmp = CardComposer.render(s, e, PREVIEW_W * 2, PREVIEW_H * 2, CardComposer.PREVIEW_MAX_EDGE)
                    val bytes = BitmapIo.toJpeg(bmp, q).size.toLong() * 4
                    bytes
                }.getOrDefault(0L)
            }
    }

    // ---- Code scanning (debounced, replaces the previous result) ----
    var scanned by remember { mutableStateOf<List<ScannedCode>>(emptyList()) }
    var scanning by remember { mutableStateOf(false) }
    var selection by remember { mutableStateOf<Map<String, Boolean>>(emptyMap()) }
    LaunchedEffect(st?.edit(), src) {
        val s = src ?: return@LaunchedEffect
        val e = st?.edit() ?: return@LaunchedEffect
        delay(350)
        scanning = true
        val result =
            withContext(Dispatchers.Default) {
                runCatching {
                    val corrected = CardComposer.correct(s, e, CardComposer.SCAN_MAX_EDGE)
                    val codes = BarcodeScanner.scan(corrected)
                    if (corrected !== s) corrected.recycle()
                    codes
                }.getOrDefault(emptyList())
            }
        scanned = result
        scanning = false
    }
    val selectedCodes = scanned.filter { selection[it.key] ?: true }

    fun save() {
        val s = src ?: return
        val e = st?.edit() ?: return
        val q = st.quality
        if (saving) return
        saving = true
        scope.launch {
            val ok =
                withContext(Dispatchers.IO) {
                    runCatching {
                        val corrected = CardComposer.correct(s, e, CardComposer.OUTPUT_WIDTH)
                        val baked = CardComposer.compose(corrected, e.background, CardComposer.OUTPUT_WIDTH, CardComposer.OUTPUT_HEIGHT)
                        if (corrected !== s && corrected !== baked) corrected.recycle()
                        val files = container.wallet.photos
                        val bakedName = files.newName()
                        val originalName = files.newName()
                        BitmapIo.writeJpeg(baked, q, files.file(bakedName))
                        baked.recycle()
                        BitmapIo.writeJpeg(s, q, files.file(originalName))
                        val target =
                            if (cardId < 0) {
                                container.wallet.addCard("", DEFAULT_CARD_COLOR)
                            } else {
                                cardId
                            }
                        container.wallet.savePhoto(
                            target,
                            photoId,
                            bakedName,
                            originalName,
                            e,
                            selectedCodes.map { it.content to it.format.name },
                        )
                        true
                    }.getOrDefault(false)
                }
            saving = false
            if (ok) {
                onDone()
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
                        onClick = {
                            val s = source ?: return@TooltipIconButton
                            val cur = state ?: return@TooltipIconButton
                            val (q, c) = cur.rotatedGeometry()
                            val rotated = rotate90(s)
                            if (rotated !== s) retired.add(s)
                            source = rotated
                            cur.applyRotated(q, c)
                        },
                        tooltip = stringResource(R.string.tooltip_rotate),
                        enabled = src != null,
                    ) { Icon(rotate_right, contentDescription = stringResource(R.string.tooltip_rotate)) }
                    TooltipIconButton(
                        onClick = { state?.reset() },
                        tooltip = stringResource(R.string.tooltip_reset),
                        enabled = st != null && dirty,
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
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Card preview
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.width(220.dp).aspectRatio(loyalty.card.wallet.data.CARD_RATIO),
                    ) {
                        preview?.let {
                            Image(
                                bitmap = it,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }
                }

                // Tool toggle
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        transform,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    AppButtonGroup(
                        options = listOf(stringResource(R.string.editor_tool_perspective), stringResource(R.string.editor_tool_crop)),
                        selected = if (tool == EditorTool.PERSPECTIVE) 0 else 1,
                        onSelect = { tool = if (it == 0) EditorTool.PERSPECTIVE else EditorTool.CROP },
                        modifier = Modifier.weight(1f),
                    )
                }
                Text(
                    text = stringResource(R.string.editor_drag_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                EditorCanvas(
                    image = imageBitmap,
                    state = st,
                    tool = tool,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(280.dp)
                            .onGloballyPositioned { coords ->
                                val canvasSize = coords.size
                                val scale =
                                    minOf(canvasSize.width / imageBitmap.width.toFloat(), canvasSize.height / imageBitmap.height.toFloat())
                                canvasInfo = Triple(coords.positionInWindow(), imageBitmap.width * scale, imageBitmap.height * scale)
                            },
                    onCornerDrag = { cornerDrag = it },
                )

                // Background
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(
                        format_paint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                    AppButtonGroup(
                        options = listOf(stringResource(R.string.editor_bg_color), stringResource(R.string.editor_bg_blur)),
                        selected = if (st.background.type == BackgroundType.COLOR) 0 else 1,
                        onSelect = { i ->
                            st.background = st.background.copy(type = if (i == 0) BackgroundType.COLOR else BackgroundType.BLUR)
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (st.background.type == BackgroundType.COLOR) {
                    ColorSwatchPicker(
                        selected = st.background.color,
                        onSelect = { st.background = st.background.copy(color = it) },
                        customTitle = stringResource(R.string.editor_bg_color),
                        confirmText = stringResource(R.string.ok),
                        cancelText = stringResource(R.string.cancel),
                    )
                } else {
                    AppSelectField(
                        value =
                            stringResource(
                                if (st.background.method == BlurMethod.SCALED) R.string.editor_blur_scaled else R.string.editor_blur_edges,
                            ),
                        options = listOf(stringResource(R.string.editor_blur_scaled), stringResource(R.string.editor_blur_edges)),
                        onSelect = { i ->
                            st.background = st.background.copy(method = if (i == 0) BlurMethod.SCALED else BlurMethod.EDGE_STRETCH)
                        },
                    )
                    SettingSliderRow(
                        title = stringResource(R.string.editor_blur_strength),
                        value = st.background.radius,
                        range = 2f..40f,
                        valueLabel = { it.toString() },
                        icon = blur_on,
                        onValueChange = { v -> st.background = st.background.copy(radius = v) },
                    )
                }

                // Quality
                SettingSliderRow(
                    title = stringResource(R.string.editor_quality),
                    value = st.quality,
                    range = 40f..100f,
                    valueLabel = { "$it%" },
                    icon = image,
                    onValueChange = { st.quality = it },
                )
                Text(
                    text = stringResource(R.string.editor_estimated_size, BitmapIo.formatSize(estimatedSize)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Codes found
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    )
                    if (scanning) {
                        Spacer(Modifier.width(4.dp))
                        LinearProgressIndicator(modifier = Modifier.width(48.dp).height(3.dp))
                    }
                }
                if (scanned.isEmpty() && !scanning) {
                    Text(
                        text = stringResource(R.string.editor_no_codes),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                }
                scanned.forEach { code ->
                    val key = code.key
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selection = selection + (key to !(selection[key] ?: true)) }
                                .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = selection[key] ?: true, onCheckedChange = { on -> selection = selection + (key to on) })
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
                Spacer(Modifier.height(88.dp))
            }

            // Magnifier above everything while a corner is dragged.
            cornerDrag?.let { drag ->
                val (canvasOrigin, drawW, drawH) = canvasInfo
                Magnifier(
                    image = imageBitmap,
                    corner = st.cornerNormalized(drag.index, tool),
                    fingerLocal = drag.fingerInWindow - rootPosition,
                    canvasDrawWidthPx = drawW,
                    canvasDrawHeightPx = drawH,
                    screenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() },
                    modifier = Modifier.zIndex(20f),
                )
            }

            // Save button pinned to the bottom
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = MaterialTheme.colorScheme.primary,
                onClick = { if (!saving) save() },
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 16.dp)
                        .fillMaxWidth(0.6f)
                        .zIndex(15f),
            ) {
                Text(
                    text = stringResource(if (saving) R.string.editor_saving else R.string.editor_save),
                    color = MaterialTheme.colorScheme.onPrimary,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier = Modifier.padding(vertical = 14.dp),
                )
            }
        }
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

private val ScannedCode.key: String get() = "$format|$content"
