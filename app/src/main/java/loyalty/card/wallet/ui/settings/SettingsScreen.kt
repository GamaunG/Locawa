package loyalty.card.wallet.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.data.Backup
import loyalty.card.wallet.data.SettingsStore.Companion.MAX_GRID_COLUMNS
import loyalty.card.wallet.data.SettingsStore.Companion.MIN_GRID_COLUMNS
import loyalty.card.wallet.data.ShortcutTarget
import loyalty.card.wallet.data.WalletData
import loyalty.card.wallet.ui.components.AppButtonGroup
import loyalty.card.wallet.ui.components.AppSelectField
import loyalty.card.wallet.ui.components.AppSnackbarHost
import loyalty.card.wallet.ui.components.ColorSwatchPicker
import loyalty.card.wallet.ui.components.GroupedCard
import loyalty.card.wallet.ui.components.SectionHeader
import loyalty.card.wallet.ui.components.SettingActionRow
import loyalty.card.wallet.ui.components.SettingButtonGroupRow
import loyalty.card.wallet.ui.components.SettingDivider
import loyalty.card.wallet.ui.components.SettingInlineRow
import loyalty.card.wallet.ui.components.SettingSliderRow
import loyalty.card.wallet.ui.components.SettingToggleRow
import loyalty.card.wallet.ui.components.TooltipIconButton
import loyalty.card.wallet.ui.icons.arrow_back
import loyalty.card.wallet.ui.icons.brightness_6
import loyalty.card.wallet.ui.icons.download
import loyalty.card.wallet.ui.icons.grid_view
import loyalty.card.wallet.ui.icons.info
import loyalty.card.wallet.ui.icons.palette
import loyalty.card.wallet.ui.icons.upload_file
import loyalty.card.wallet.ui.theme.PALETTE_STYLES
import loyalty.card.wallet.ui.theme.SPEC_VERSIONS
import loyalty.card.wallet.ui.theme.ThemeMode
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onOpenAbout: () -> Unit,
) {
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val wallet by container.wallet.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var showExport by remember { mutableStateOf(false) }
    var pendingImport by remember { mutableStateOf<Pair<File, Backup.ArchiveInfo>?>(null) }

    val importLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                val tmp = File(context.cacheDir, "import-${System.currentTimeMillis()}.zip")
                val copied =
                    withContext(Dispatchers.IO) {
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { input -> tmp.outputStream().use { input.copyTo(it) } }
                            tmp.length() > 0
                        }.getOrDefault(false)
                    }
                if (!copied) {
                    tmp.delete()
                    snackbar.showSnackbar(context.getString(R.string.backup_invalid))
                    return@launch
                }
                val info = withContext(Dispatchers.IO) { runCatching { Backup.inspect(tmp) }.getOrNull() }
                if (info == null) {
                    tmp.delete()
                    snackbar.showSnackbar(context.getString(R.string.backup_invalid))
                } else {
                    pendingImport = tmp to info
                }
            }
        }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text(stringResource(R.string.settings_title), fontWeight = FontWeight.SemiBold) },
                navigationIcon = {
                    TooltipIconButton(onClick = onBack, tooltip = stringResource(R.string.tooltip_back)) {
                        Icon(arrow_back, contentDescription = stringResource(R.string.back))
                    }
                },
            )
        },
        snackbarHost = { AppSnackbarHost(snackbar) },
        containerColor = MaterialTheme.colorScheme.surface,
    ) { padding ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val s = settings
            val themeOptions = listOf(ThemeMode.AUTO, ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.OLED)
            val themeLabels =
                listOf(
                    stringResource(R.string.theme_auto),
                    stringResource(R.string.theme_light),
                    stringResource(R.string.theme_dark),
                    stringResource(R.string.theme_oled),
                )

            SectionHeader(title = stringResource(R.string.settings_appearance), icon = palette)
            GroupedCard {
                SettingButtonGroupRow(
                    title = stringResource(R.string.settings_theme),
                    options = themeLabels,
                    selected = themeOptions.indexOf(s.themeMode),
                    onSelect = { i -> scope.launch { container.settings.setThemeMode(themeOptions[i]) } },
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    SettingDivider()
                    SettingToggleRow(
                        title = stringResource(R.string.settings_system_colors),
                        desc = stringResource(R.string.settings_system_colors_desc),
                        checked = s.useSystemColors,
                        onCheckedChange = { on -> scope.launch { container.settings.setUseSystemColors(on) } },
                    )
                }
                if (!s.useSystemColors || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    SettingDivider()
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = stringResource(R.string.settings_seed_color),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        ColorSwatchPicker(
                            selected = s.seedColor,
                            onSelect = { color -> scope.launch { container.settings.setSeedColor(color) } },
                            customTitle = stringResource(R.string.settings_seed_color),
                            confirmText = stringResource(R.string.ok),
                            cancelText = stringResource(R.string.cancel),
                        )
                    }
                    SettingDivider()
                    SettingInlineRow(title = stringResource(R.string.settings_palette_style)) {
                        AppSelectField(
                            value =
                                PALETTE_STYLES.getOrElse(
                                    PALETTE_STYLES.indexOf(s.paletteStyle).coerceAtLeast(0),
                                ) { PALETTE_STYLES.first() },
                            options = PALETTE_STYLES,
                            onSelect = { i -> scope.launch { container.settings.setPaletteStyle(PALETTE_STYLES[i]) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    SettingDivider()
                    SettingInlineRow(title = stringResource(R.string.settings_spec_version)) {
                        AppSelectField(
                            value =
                                SPEC_VERSIONS.getOrElse(
                                    SPEC_VERSIONS.indexOf(s.specVersion).coerceAtLeast(0),
                                ) { SPEC_VERSIONS.first() },
                            options = SPEC_VERSIONS,
                            onSelect = { i -> scope.launch { container.settings.setSpecVersion(SPEC_VERSIONS[i]) } },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            SectionHeader(title = stringResource(R.string.settings_display), icon = grid_view)
            GroupedCard {
                SettingToggleRow(
                    title = stringResource(R.string.settings_show_card_names),
                    desc = stringResource(R.string.settings_show_card_names_desc),
                    checked = s.showCardNames,
                    onCheckedChange = { on -> scope.launch { container.settings.setShowCardNames(on) } },
                )
                SettingDivider()
                SettingInlineRow(title = stringResource(R.string.settings_grid_columns)) {
                    AppButtonGroup(
                        options = (MIN_GRID_COLUMNS..MAX_GRID_COLUMNS).map { it.toString() },
                        selected = (s.gridColumns - MIN_GRID_COLUMNS).coerceIn(0, MAX_GRID_COLUMNS - MIN_GRID_COLUMNS),
                        onSelect = { i -> scope.launch { container.settings.setGridColumns(MIN_GRID_COLUMNS + i) } },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SectionHeader(title = stringResource(R.string.settings_presentation), icon = brightness_6)
            GroupedCard {
                SettingToggleRow(
                    title = stringResource(R.string.settings_brightness),
                    desc = stringResource(R.string.settings_brightness_desc),
                    checked = s.brightnessEnabled,
                    onCheckedChange = { on -> scope.launch { container.settings.setBrightnessEnabled(on) } },
                )
                if (s.brightnessEnabled) {
                    SettingDivider()
                    // Live preview only while dragging; the value is persisted once released.
                    var level by remember(s.brightnessLevel) { mutableStateOf(s.brightnessLevel) }
                    SettingSliderRow(
                        title = stringResource(R.string.settings_brightness_level),
                        value = level,
                        range = 10f..100f,
                        valueLabel = { "$it%" },
                        onValueChange = { v -> level = v },
                        onValueChangeFinished = {
                            scope.launch { container.settings.setBrightnessLevel(level) }
                        },
                    )
                }
                SettingDivider()
                SettingInlineRow(title = stringResource(R.string.settings_shortcut_target)) {
                    AppButtonGroup(
                        options = listOf(stringResource(R.string.shortcut_target_show), stringResource(R.string.shortcut_target_details)),
                        selected = if (s.shortcutTarget == ShortcutTarget.SHOW) 0 else 1,
                        onSelect = { i ->
                            scope.launch {
                                container.settings.setShortcutTarget(
                                    if (i == 0) ShortcutTarget.SHOW else ShortcutTarget.DETAILS,
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            SectionHeader(title = stringResource(R.string.settings_data), icon = download)
            GroupedCard {
                SettingActionRow(
                    title = stringResource(R.string.settings_export),
                    desc = stringResource(R.string.settings_export_desc),
                    icon = upload_file,
                    onClick = { showExport = true },
                )
                SettingActionRow(
                    title = stringResource(R.string.settings_import),
                    desc = stringResource(R.string.settings_import_desc),
                    icon = download,
                    onClick = { importLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                )
            }

            SectionHeader(title = stringResource(R.string.settings_about), icon = info)
            GroupedCard {
                SettingActionRow(
                    title = stringResource(R.string.about_title),
                    desc = "${container.versionName} · ${stringResource(R.string.about_source)}",
                    icon = info,
                    onClick = onOpenAbout,
                )
            }
        }
    }

    if (showExport) {
        ExportDialog(
            container = container,
            cards = (wallet ?: WalletData()).itemsIn(null),
            onDismiss = { showExport = false },
            onExported = {
                showExport = false
                scope.launch { snackbar.showSnackbar(context.getString(R.string.backup_exported)) }
            },
            onError = {
                showExport = false
                scope.launch { snackbar.showSnackbar(context.getString(R.string.backup_failed)) }
            },
        )
    }
    pendingImport?.let { (file, info) ->
        ImportDialog(
            container = container,
            archive = file,
            info = info,
            onDismiss = { pendingImport = null },
            onImported = { count ->
                pendingImport = null
                val message =
                    if (count == 0) {
                        context.getString(R.string.backup_import_done)
                    } else {
                        context.resources.getQuantityString(R.plurals.card_imported_count, count, count)
                    }
                scope.launch { snackbar.showSnackbar(message) }
            },
            onError = {
                pendingImport = null
                scope.launch { snackbar.showSnackbar(context.getString(R.string.backup_failed)) }
            },
            onNewerSchema = {
                pendingImport = null
                scope.launch { snackbar.showSnackbar(context.getString(R.string.backup_newer_schema)) }
            },
        )
    }
}
