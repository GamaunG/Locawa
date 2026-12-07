package loyalty.card.wallet.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.data.Backup
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.CardNamesMode
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.data.WalletData
import loyalty.card.wallet.imaging.BitmapIo
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.DialogButton
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.home.CardTile
import loyalty.card.wallet.ui.home.FolderCardPreview
import loyalty.card.wallet.ui.icons.arrow_back
import java.io.File
import loyalty.card.wallet.ui.icons.settings as settings_icon

/** Export dialog: settings toggle card and a responsive 1..4-column visual grid with folder drill-down. */
@Composable
fun ExportDialog(
    container: AppContainer,
    data: WalletData,
    onDismiss: () -> Unit,
    onExported: () -> Unit,
    onError: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allLeafIds =
        remember(data.cards) {
            data.cards
                .filter { !it.isFolder }
                .map { it.id }
                .toSet()
        }
    val coversByCard =
        remember(data.photos) {
            data.photos
                .groupBy { it.cardId }
                .mapValues { (_, list) -> list.minByOrNull { it.sortIndex } }
        }

    var includeSettings by remember { mutableStateOf(true) }
    var selected by remember(allLeafIds) { mutableStateOf(allLeafIds) }
    var busy by remember { mutableStateOf(false) }

    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            busy = true
            scope.launch {
                val ok =
                    withContext(Dispatchers.IO) {
                        val tmp = File(context.cacheDir, "export.zip")
                        try {
                            runCatching {
                                val settings = container.settings.current()
                                Backup.export(
                                    appVersion = container.versionName,
                                    out = tmp,
                                    scope = Backup.ExportScope(includeSettings, selected),
                                    settings =
                                        loyalty.card.wallet.data.SettingsJson(
                                            settings.themeMode,
                                            settings.useSystemColors,
                                            settings.seedColor,
                                            settings.paletteStyle,
                                            settings.specVersion,
                                            settings.brightnessEnabled,
                                            settings.brightnessLevel,
                                            settings.shortcutTarget,
                                            settings.gridColumnsPortrait,
                                            settings.gridColumnsLandscape,
                                            settings.displayMode,
                                            settings.cardNamesMode,
                                            settings.keepPhotoOriginals,
                                        ),
                                    data = container.wallet.awaitLoaded(),
                                    photoFiles = container.wallet.photos,
                                )
                                context.contentResolver.openOutputStream(uri)?.use { out ->
                                    tmp.inputStream().use { it.copyTo(out) }
                                } != null
                            }.getOrDefault(false)
                        } finally {
                            // The archive is a bridge to the chosen document only.
                            tmp.delete()
                        }
                    }
                busy = false
                if (ok) onExported() else onError()
            }
        }

    CardGridPickerDialog(
        title = stringResource(R.string.backup_export_title),
        confirmText = stringResource(R.string.backup_export_button),
        showSettingsOption = true,
        includeSettings = includeSettings,
        onIncludeSettingsChange = { includeSettings = it },
        allCards = data.cards,
        selectedCardIds = selected,
        onSelectedCardIdsChange = { selected = it },
        coversByCard = coversByCard,
        photoFiles = container.wallet.photos,
        busy = busy,
        canConfirm = includeSettings || selected.isNotEmpty(),
        onDismiss = onDismiss,
        onConfirm = { launcher.launch("locawa-export.zip") },
    )
}

/** Import dialog shown after an archive was inspected, matching the export picker UI. */
@Composable
fun ImportDialog(
    container: AppContainer,
    archive: File,
    info: Backup.ArchiveInfo,
    onDismiss: () -> Unit,
    onImported: (Int) -> Unit,
    onError: () -> Unit,
    onNewerSchema: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allLeafIds =
        remember(info.cards) {
            info.cards
                .filter { !it.isFolder }
                .map { it.id }
                .toSet()
        }
    val coversByCard = remember(info.coverPhotos) { info.coverPhotos.associateBy { it.cardId } }
    val previewPhotos =
        remember(info.previewDir, context) {
            PhotoFiles(info.previewDir ?: File(context.cacheDir, "import-empty"), create = false)
        }

    var includeSettings by remember(info) { mutableStateOf(info.hasSettings) }
    var selected by remember(allLeafIds) { mutableStateOf(allLeafIds) }
    var busy by remember { mutableStateOf(false) }

    fun cleanup() {
        archive.delete()
        info.previewDir?.deleteRecursively()
    }

    DisposableEffect(archive, info) {
        onDispose { cleanup() }
    }

    CardGridPickerDialog(
        title = stringResource(R.string.backup_import_title),
        confirmText = stringResource(R.string.backup_import_button),
        showSettingsOption = info.hasSettings && !info.unsupportedSchema,
        includeSettings = includeSettings,
        onIncludeSettingsChange = { includeSettings = it },
        allCards = if (info.unsupportedSchema) emptyList() else info.cards,
        selectedCardIds = selected,
        onSelectedCardIdsChange = { selected = it },
        coversByCard = coversByCard,
        photoFiles = previewPhotos,
        busy = busy,
        canConfirm = !info.unsupportedSchema && (includeSettings || selected.isNotEmpty()),
        errorMessage = if (info.unsupportedSchema) stringResource(R.string.backup_newer_schema) else null,
        onDismiss = {
            cleanup()
            onDismiss()
        },
        onConfirm = {
            if (info.unsupportedSchema) {
                onNewerSchema()
                return@CardGridPickerDialog
            }
            // Keep a folder only when at least two of its cards are imported;
            // a single selected card becomes a standalone root card.
            val folderCounts =
                info.cards
                    .filter { it.id in selected && !it.isFolder && it.folderId != null }
                    .groupingBy { it.folderId!! }
                    .eachCount()
            val idsToImport = selected + folderCounts.filterValues { it >= 2 }.keys
            busy = true
            scope.launch {
                val result =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            val payload = Backup.read(context, archive, includeSettings, idsToImport)
                            try {
                                val staged = Backup.stagePhotos(payload, container.wallet.photos)
                                container.wallet.insertImported(payload.cards, payload.codes, staged)
                                payload.settings?.let { container.settings.applyValues(it) }
                                // Folders are containers, not cards.
                                payload.cards.count { !it.isFolder }
                            } finally {
                                // Extracted files are never needed once the import is over.
                                payload.cleanup()
                            }
                        }
                    }
                cleanup()
                busy = false
                result.fold(onSuccess = { onImported(it) }, onFailure = { onError() })
            }
        },
    )
}

/** Dialog for clearing saved photo originals from selected cards while keeping the baked cards. */
@Composable
fun ClearOriginalsDialog(
    container: AppContainer,
    data: WalletData,
    originalBytesByCard: Map<Long, Long>,
    onDismiss: () -> Unit,
    onCleared: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val filteredCards =
        remember(data.cards, originalBytesByCard) {
            val leafCards = data.cards.filter { !it.isFolder && (originalBytesByCard[it.id] ?: 0L) > 0L }
            val activeFolderIds = leafCards.mapNotNull { it.folderId }.toSet()
            val folders = data.cards.filter { it.isFolder && it.id in activeFolderIds }
            folders + leafCards
        }
    val coversByCard =
        remember(data.photos) {
            data.photos
                .groupBy { it.cardId }
                .mapValues { (_, list) -> list.minByOrNull { it.sortIndex } }
        }
    val totalBytes = remember(originalBytesByCard) { originalBytesByCard.values.sum() }
    var selected by remember(filteredCards) { mutableStateOf<Set<Long>>(emptySet()) }
    var busy by remember { mutableStateOf(false) }

    val selectedBytes =
        remember(selected, originalBytesByCard) {
            selected.sumOf { originalBytesByCard[it] ?: 0L }
        }

    CardGridPickerDialog(
        title = stringResource(R.string.clear_originals_title),
        confirmText = if (filteredCards.isEmpty()) null else stringResource(R.string.clear_originals_button),
        dismissText = stringResource(if (filteredCards.isEmpty()) R.string.ok else R.string.cancel),
        destructiveConfirm = true,
        showSettingsOption = false,
        includeSettings = false,
        onIncludeSettingsChange = {},
        allCards = filteredCards,
        selectedCardIds = selected,
        onSelectedCardIdsChange = { selected = it },
        coversByCard = coversByCard,
        photoFiles = container.wallet.photos,
        busy = busy,
        canConfirm = selected.isNotEmpty(),
        emptyMessage = if (filteredCards.isEmpty()) stringResource(R.string.clear_originals_empty_message) else null,
        headerTitle = stringResource(R.string.clear_originals_size_label),
        headerBadgeText = { _, _ ->
            "${BitmapIo.formatSize(selectedBytes)} / ${BitmapIo.formatSize(totalBytes)}"
        },
        leafBadgeText = { card ->
            originalBytesByCard[card.id]?.let(BitmapIo::formatSize)
        },
        folderBadgeText = { children, selectedIds ->
            val folderTotal = children.sumOf { originalBytesByCard[it.id] ?: 0L }
            val folderSelected = children.filter { it.id in selectedIds }.sumOf { originalBytesByCard[it.id] ?: 0L }
            val full =
                if (folderSelected in 1L until folderTotal) {
                    "${BitmapIo.formatSize(folderSelected)} / ${BitmapIo.formatSize(folderTotal)}"
                } else {
                    BitmapIo.formatSize(folderTotal)
                }
            full to BitmapIo.formatSize(folderTotal)
        },
        onDismiss = onDismiss,
        onConfirm = {
            val ids = selected
            val bytesToFree = selectedBytes
            busy = true
            scope.launch {
                container.wallet.clearOriginals(ids)
                busy = false
                onCleared(bytesToFree)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CardGridPickerDialog(
    title: String,
    confirmText: String?,
    dismissText: String? = null,
    destructiveConfirm: Boolean = false,
    showSettingsOption: Boolean,
    includeSettings: Boolean,
    onIncludeSettingsChange: (Boolean) -> Unit,
    allCards: List<Card>,
    selectedCardIds: Set<Long>,
    onSelectedCardIdsChange: (Set<Long>) -> Unit,
    coversByCard: Map<Long, Photo?>,
    photoFiles: PhotoFiles,
    busy: Boolean,
    canConfirm: Boolean,
    errorMessage: String? = null,
    emptyMessage: String? = null,
    headerTitle: String = stringResource(R.string.backup_section_cards),
    headerBadgeText: ((selectedCount: Int, totalCount: Int) -> String)? = null,
    leafBadgeText: ((Card) -> String?)? = null,
    folderBadgeText: ((children: List<Card>, selectedIds: Set<Long>) -> Pair<String, String>)? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val folderIds = remember(allCards) { allCards.filter { it.isFolder }.map { it.id }.toSet() }
    val rootItems =
        remember(allCards, folderIds) {
            allCards
                .filter { it.isFolder || it.folderId == null || it.folderId !in folderIds }
                .sortedBy { it.sortIndex }
        }
    val leafCards = remember(allCards) { allCards.filter { !it.isFolder } }
    val cardsByFolder =
        remember(leafCards, folderIds) {
            leafCards
                .filter { it.folderId != null && it.folderId in folderIds }
                .groupBy { it.folderId!! }
                .mapValues { (_, list) -> list.sortedBy { it.sortIndex } }
        }
    val folderMeta =
        remember(cardsByFolder, coversByCard) {
            cardsByFolder.mapValues { (_, list) ->
                list.size to list.take(4).map { FolderCardPreview(it, coversByCard[it.id]) }
            }
        }

    var openFolderId by remember(allCards) { mutableStateOf<Long?>(null) }
    val openFolder = openFolderId?.let { fid -> rootItems.firstOrNull { it.isFolder && it.id == fid } }
    val visibleItems = if (openFolder != null) cardsByFolder[openFolder.id].orEmpty() else rootItems

    val scopeLeafIds =
        remember(openFolder, visibleItems, leafCards) {
            if (openFolder != null) {
                visibleItems.map { it.id }.toSet()
            } else {
                leafCards.map { it.id }.toSet()
            }
        }
    val scopeSelectedCount = scopeLeafIds.count { it in selectedCardIds }
    val scopeTotalCount = scopeLeafIds.size
    val allScopeSelected = scopeTotalCount > 0 && scopeSelectedCount == scopeTotalCount
    val hasCardsSection = leafCards.isNotEmpty() || rootItems.isNotEmpty()
    val gridState = rememberLazyGridState()

    LaunchedEffect(openFolder?.id) {
        gridState.scrollToItem(0)
    }

    AppDialog(
        onDismiss = onDismiss,
        title = openFolder?.let { it.name.ifBlank { stringResource(R.string.folder_default_name) } } ?: title,
        confirm =
            confirmText?.let {
                DialogButton(
                    text = it,
                    destructive = destructiveConfirm,
                    busy = busy,
                    enabled = canConfirm && !busy,
                    autoDismiss = false,
                    onClick = onConfirm,
                )
            },
        dismiss =
            DialogButton(
                text = dismissText ?: stringResource(R.string.cancel),
                enabled = !busy,
            ),
        dismissible = !busy,
        dismissOnClickOutside = !busy && openFolder == null,
        onDismissRequest = {
            if (!busy) {
                if (openFolder != null) openFolderId = null else onDismiss()
            }
        },
        maxWidth = 680.dp,
        horizontalMargin = 16.dp,
        scrollable = false,
        bottomLeading =
            if (openFolder != null) {
                {
                    TooltipIconButton(
                        onClick = { if (!busy) openFolderId = null },
                        tooltip = stringResource(R.string.tooltip_back),
                        enabled = !busy,
                        size = 36.dp,
                        modifier =
                            Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                    ) {
                        Icon(
                            imageVector = arrow_back,
                            contentDescription = stringResource(R.string.back),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            } else {
                null
            },
    ) {
        Column(
            modifier = Modifier.padding(top = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (errorMessage != null) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (emptyMessage != null && !showSettingsOption && !hasCardsSection) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (showSettingsOption || hasCardsSection) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f, fill = false)) {
                    val columns = (maxWidth / 155.dp).toInt().coerceIn(1, 4)
                    LazyVerticalGrid(
                        state = gridState,
                        columns = GridCells.Fixed(columns),
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (showSettingsOption) {
                            item(key = "settings", span = { GridItemSpan(maxLineSpan) }) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(enabled = !busy) { onIncludeSettingsChange(!includeSettings) },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = settings_icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(22.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(R.string.backup_section_settings),
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = stringResource(R.string.backup_export_settings_desc),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = includeSettings,
                                            enabled = !busy,
                                            onCheckedChange = onIncludeSettingsChange,
                                        )
                                    }
                                }
                            }
                        }

                        if (hasCardsSection) {
                            item(key = "cards-header", span = { GridItemSpan(maxLineSpan) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(top = if (showSettingsOption) 2.dp else 0.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    FlowRow(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        itemVerticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = headerTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(100.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                        ) {
                                            Text(
                                                text =
                                                    headerBadgeText?.invoke(scopeSelectedCount, scopeTotalCount)
                                                        ?: "$scopeSelectedCount / $scopeTotalCount",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                    if (scopeTotalCount > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(100.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            onClick = {
                                                if (!busy) {
                                                    onSelectedCardIdsChange(
                                                        if (allScopeSelected) {
                                                            selectedCardIds - scopeLeafIds
                                                        } else {
                                                            selectedCardIds + scopeLeafIds
                                                        },
                                                    )
                                                }
                                            },
                                        ) {
                                            Text(
                                                text =
                                                    stringResource(
                                                        if (allScopeSelected) R.string.backup_deselect_all else R.string.backup_select_all,
                                                    ),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }

                            items(visibleItems, key = { it.id }) { card ->
                                if (card.isFolder) {
                                    val children = cardsByFolder[card.id].orEmpty()
                                    val childIds = children.map { it.id }.toSet()
                                    val selectedChildren = childIds.count { it in selectedCardIds }
                                    val totalChildren = children.size
                                    val folderSelected = totalChildren > 0 && selectedChildren == totalChildren
                                    val folderPartial = selectedChildren in 1 until totalChildren
                                    val meta = folderMeta[card.id]
                                    val customCounts = folderBadgeText?.invoke(children, selectedCardIds)
                                    val countText =
                                        customCounts?.first
                                            ?: if (folderPartial) {
                                                "$selectedChildren / $totalChildren"
                                            } else {
                                                pluralStringResource(R.plurals.card_count, totalChildren, totalChildren)
                                            }
                                    val compactCountText =
                                        customCounts?.second
                                            ?: if (folderPartial) {
                                                "$selectedChildren/$totalChildren"
                                            } else {
                                                totalChildren.toString()
                                            }
                                    CardTile(
                                        card = card,
                                        cover = null,
                                        folderCards = meta?.second.orEmpty(),
                                        photoFiles = photoFiles,
                                        countText = countText,
                                        compactCountText = compactCountText,
                                        namesMode = CardNamesMode.ALL,
                                        selectionMode = true,
                                        selected = folderSelected,
                                        indeterminate = folderPartial,
                                        onClick =
                                            if (busy) {
                                                null
                                            } else {
                                                { openFolderId = card.id }
                                            },
                                        onSelectionClick =
                                            if (busy || childIds.isEmpty()) {
                                                null
                                            } else {
                                                {
                                                    onSelectedCardIdsChange(
                                                        if (folderSelected) selectedCardIds - childIds else selectedCardIds + childIds,
                                                    )
                                                }
                                            },
                                    )
                                } else {
                                    val isSelected = card.id in selectedCardIds
                                    val badge = leafBadgeText?.invoke(card)
                                    CardTile(
                                        card = card,
                                        cover = coversByCard[card.id],
                                        folderCards = emptyList(),
                                        photoFiles = photoFiles,
                                        countText = badge,
                                        compactCountText = badge,
                                        namesMode = CardNamesMode.ALL,
                                        selectionMode = true,
                                        selected = isSelected,
                                        onClick =
                                            if (busy) {
                                                null
                                            } else {
                                                {
                                                    onSelectedCardIdsChange(
                                                        if (isSelected) selectedCardIds - card.id else selectedCardIds + card.id,
                                                    )
                                                }
                                            },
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
