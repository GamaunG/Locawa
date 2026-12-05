package loyalty.card.wallet.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.data.Backup
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.ui.components.AppDialog
import loyalty.card.wallet.ui.components.DialogButton
import java.io.File

@Composable
private fun Card.label(): String =
    name.ifBlank { stringResource(if (isFolder) R.string.folder_default_name else R.string.unnamed) }

/** Export dialog: settings and individual cards, everything selected by default. */
@Composable
fun ExportDialog(
    container: AppContainer,
    cards: List<Card>,
    onDismiss: () -> Unit,
    onExported: () -> Unit,
    onError: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var includeSettings by remember { mutableStateOf(true) }
    var includeCards by remember { mutableStateOf(true) }
    var selected by remember(cards) { mutableStateOf(cards.map { it.id }.toSet()) }
    var busy by remember { mutableStateOf(false) }
    val allSelected = selected.size == cards.size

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
                                    scope = Backup.ExportScope(includeSettings, if (includeCards) selected else emptySet()),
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
                                            settings.showCardNames,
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

    AppDialog(
        onDismiss = onDismiss,
        title = stringResource(R.string.backup_export_title),
        dismissible = !busy,
        confirm =
            DialogButton(
                text = stringResource(R.string.backup_export_button),
                busy = busy,
                enabled = includeSettings || (includeCards && selected.isNotEmpty()),
                autoDismiss = false,
                onClick = { launcher.launch("locawa-export.zip") },
            ),
        dismiss = DialogButton(text = stringResource(R.string.cancel), enabled = !busy),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CheckRow(stringResource(R.string.backup_section_settings), includeSettings, !busy) { includeSettings = it }
            CheckRow(stringResource(R.string.backup_section_cards), includeCards, !busy) { includeCards = it }
            if (includeCards && cards.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = pluralStringResource(R.plurals.card_count, selected.size, selected.size),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(if (allSelected) R.string.backup_deselect_all else R.string.backup_select_all),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { selected = if (allSelected) emptySet() else cards.map { it.id }.toSet() }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(cards, key = { it.id }) { card ->
                        CheckRow(
                            card.label(),
                            card.id in selected,
                            !busy,
                        ) { on -> selected = if (on) selected + card.id else selected - card.id }
                    }
                }
            }
        }
    }
}

/** Import dialog shown after an archive was inspected. */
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
    var includeSettings by remember { mutableStateOf(info.hasSettings) }
    var selected by remember { mutableStateOf(info.cards.map { it.id }.toSet()) }
    var busy by remember { mutableStateOf(false) }

    fun cleanup() {
        archive.delete()
    }

    AppDialog(
        onDismiss = {
            cleanup()
            onDismiss()
        },
        title = stringResource(R.string.backup_import_title),
        dismissible = !busy,
        confirm =
            DialogButton(
                text = stringResource(R.string.backup_import_button),
                busy = busy,
                enabled = !info.unsupportedSchema && (includeSettings || selected.isNotEmpty()),
                autoDismiss = false,
                onClick = {
                    if (info.unsupportedSchema) {
                        onNewerSchema()
                        return@DialogButton
                    }
                    busy = true
                    scope.launch {
                        val result =
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val payload = Backup.read(context, archive, includeSettings, selected)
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
            ),
        dismiss = DialogButton(text = stringResource(R.string.cancel), enabled = !busy),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (info.unsupportedSchema) {
                Text(
                    text = stringResource(R.string.backup_newer_schema),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            if (info.hasSettings) {
                CheckRow(
                    stringResource(R.string.backup_section_settings),
                    includeSettings,
                    !busy,
                ) { includeSettings = it }
            }
            if (info.cards.isNotEmpty()) {
                Text(
                    text = stringResource(R.string.backup_section_cards),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp),
                )
                LazyColumn(modifier = Modifier.heightIn(max = 280.dp)) {
                    items(info.cards, key = { it.id }) { card ->
                        // Ticking a folder ticks its cards as well; an empty folder is not imported.
                        val withChildren = if (card.isFolder) info.cards.filter { it.folderId == card.id }.map { it.id } else emptyList()
                        CheckRow(
                            card.label(),
                            card.id in selected,
                            !busy,
                        ) { on ->
                            selected = if (on) selected + withChildren + card.id else selected - withChildren - card.id
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CheckRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = enabled) { onChange(!checked) }
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = onChange, enabled = enabled)
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}
