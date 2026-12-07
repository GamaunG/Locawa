package loyalty.card.wallet.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import loyalty.card.wallet.ui.theme.ThemeMode

const val DEFAULT_SEED_COLOR = 0xFFE04A4FL
const val DEFAULT_PALETTE_STYLE = "TonalSpot"
const val DEFAULT_SPEC_VERSION = "SPEC_2025"
const val DEFAULT_GRID_COLUMNS_PORTRAIT = 2
const val DEFAULT_GRID_COLUMNS_LANDSCAPE = 3

@Serializable
enum class DisplayMode {
    GRID,
    STACK,
}

@Serializable
enum class CardNamesMode {
    ALL,
    WITHOUT_PHOTO,
    NONE,
}

@Serializable
enum class ShortcutTarget {
    /** Fullscreen code presentation. */
    SHOW,

    /** Card details. */
    DETAILS,
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    /** Material You colors from the wallpaper (Android 12+). */
    val useSystemColors: Boolean = true,
    val seedColor: Long = DEFAULT_SEED_COLOR,
    val paletteStyle: String = DEFAULT_PALETTE_STYLE,
    val specVersion: String = DEFAULT_SPEC_VERSION,
    val brightnessEnabled: Boolean = true,
    /** 0..100, applied to the code presentation window only. */
    val brightnessLevel: Int = 100,
    val shortcutTarget: ShortcutTarget = ShortcutTarget.SHOW,
    val gridColumnsPortrait: Int = DEFAULT_GRID_COLUMNS_PORTRAIT,
    val gridColumnsLandscape: Int = DEFAULT_GRID_COLUMNS_LANDSCAPE,
    val displayMode: DisplayMode = DisplayMode.GRID,
    val cardNamesMode: CardNamesMode = CardNamesMode.ALL,
    val keepPhotoOriginals: Boolean = true,
)

/** Backup-friendly mirror of [AppSettings]. */
@Serializable
data class SettingsJson(
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val useSystemColors: Boolean = true,
    val seedColor: Long = DEFAULT_SEED_COLOR,
    val paletteStyle: String = DEFAULT_PALETTE_STYLE,
    val specVersion: String = DEFAULT_SPEC_VERSION,
    val brightnessEnabled: Boolean = true,
    val brightnessLevel: Int = 100,
    val shortcutTarget: ShortcutTarget = ShortcutTarget.SHOW,
    val gridColumnsPortrait: Int = DEFAULT_GRID_COLUMNS_PORTRAIT,
    val gridColumnsLandscape: Int = DEFAULT_GRID_COLUMNS_LANDSCAPE,
    val displayMode: DisplayMode = DisplayMode.GRID,
    val cardNamesMode: CardNamesMode = CardNamesMode.ALL,
    val keepPhotoOriginals: Boolean = true,
)

private val Context.prefs: DataStore<Preferences> by preferencesDataStore("settings")

class SettingsStore(
    private val context: Context,
) {
    private val json =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }
    private val keys =
        object {
            val themeMode = stringPreferencesKey("themeMode")
            val useSystemColors = booleanPreferencesKey("useSystemColors")
            val seedColor = longPreferencesKey("seedColor")
            val paletteStyle = stringPreferencesKey("paletteStyle")
            val specVersion = stringPreferencesKey("specVersion")
            val brightnessEnabled = booleanPreferencesKey("brightnessEnabled")
            val brightnessLevel = intPreferencesKey("brightnessLevel")
            val shortcutTarget = stringPreferencesKey("shortcutTarget")
            val gridColumnsPortrait = intPreferencesKey("gridColumnsPortrait")
            val gridColumnsLandscape = intPreferencesKey("gridColumnsLandscape")
            val displayMode = stringPreferencesKey("displayMode")
            val cardNamesMode = stringPreferencesKey("cardNamesMode")
            val keepPhotoOriginals = booleanPreferencesKey("keepPhotoOriginals")
        }

    private fun Preferences.toSettings(): AppSettings {
        val d = AppSettings()
        return AppSettings(
            themeMode = enumOr(this[keys.themeMode], d.themeMode),
            useSystemColors = this[keys.useSystemColors] ?: d.useSystemColors,
            seedColor = this[keys.seedColor] ?: d.seedColor,
            paletteStyle = this[keys.paletteStyle] ?: d.paletteStyle,
            specVersion = this[keys.specVersion] ?: d.specVersion,
            brightnessEnabled = this[keys.brightnessEnabled] ?: d.brightnessEnabled,
            brightnessLevel = (this[keys.brightnessLevel] ?: d.brightnessLevel).coerceIn(0, 100),
            shortcutTarget = enumOr(this[keys.shortcutTarget], d.shortcutTarget),
            gridColumnsPortrait =
                (this[keys.gridColumnsPortrait] ?: d.gridColumnsPortrait)
                    .coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS_PORTRAIT),
            gridColumnsLandscape =
                (this[keys.gridColumnsLandscape] ?: d.gridColumnsLandscape)
                    .coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS_LANDSCAPE),
            displayMode = enumOr(this[keys.displayMode], d.displayMode),
            cardNamesMode = enumOr(this[keys.cardNamesMode], d.cardNamesMode),
            keepPhotoOriginals = this[keys.keepPhotoOriginals] ?: d.keepPhotoOriginals,
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(raw: String?, fallback: T): T =
        raw?.let {
            runCatching { enumValueOf<T>(it) }.getOrNull()
        } ?: fallback

    val flow: Flow<AppSettings> = context.prefs.data.map { it.toSettings() }

    suspend fun current(): AppSettings = flow.first()

    suspend fun setThemeMode(v: ThemeMode) = context.prefs.edit { it[keys.themeMode] = v.name }

    suspend fun setUseSystemColors(v: Boolean) = context.prefs.edit { it[keys.useSystemColors] = v }

    suspend fun setSeedColor(v: Long) = context.prefs.edit { it[keys.seedColor] = v }

    suspend fun setPaletteStyle(v: String) = context.prefs.edit { it[keys.paletteStyle] = v }

    suspend fun setSpecVersion(v: String) = context.prefs.edit { it[keys.specVersion] = v }

    suspend fun setBrightnessEnabled(v: Boolean) = context.prefs.edit { it[keys.brightnessEnabled] = v }

    suspend fun setBrightnessLevel(v: Int) = context.prefs.edit { it[keys.brightnessLevel] = v.coerceIn(0, 100) }

    suspend fun setShortcutTarget(v: ShortcutTarget) = context.prefs.edit { it[keys.shortcutTarget] = v.name }

    suspend fun setGridColumns(
        landscape: Boolean,
        v: Int,
    ) {
        context.prefs.edit {
            if (landscape) {
                it[keys.gridColumnsLandscape] = v.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS_LANDSCAPE)
            } else {
                it[keys.gridColumnsPortrait] = v.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS_PORTRAIT)
            }
        }
    }

    suspend fun setDisplayMode(v: DisplayMode) = context.prefs.edit { it[keys.displayMode] = v.name }

    suspend fun setCardNamesMode(v: CardNamesMode) = context.prefs.edit { it[keys.cardNamesMode] = v.name }

    suspend fun setKeepPhotoOriginals(v: Boolean) = context.prefs.edit { it[keys.keepPhotoOriginals] = v }

    fun toJson(s: AppSettings): JsonObject =
        json
            .encodeToJsonElement(
                SettingsJson.serializer(),
                SettingsJson(
                    s.themeMode,
                    s.useSystemColors,
                    s.seedColor,
                    s.paletteStyle,
                    s.specVersion,
                    s.brightnessEnabled,
                    s.brightnessLevel,
                    s.shortcutTarget,
                    s.gridColumnsPortrait,
                    s.gridColumnsLandscape,
                    s.displayMode,
                    s.cardNamesMode,
                    s.keepPhotoOriginals,
                ),
            ).jsonObject

    /** Replaces every setting with the archive contents. Throws on malformed input. */
    suspend fun applyJson(obj: JsonObject) = applyValues(json.decodeFromJsonElement(SettingsJson.serializer(), obj))

    suspend fun applyValues(s: SettingsJson) {
        context.prefs.edit {
            it[keys.themeMode] = s.themeMode.name
            it[keys.useSystemColors] = s.useSystemColors
            it[keys.seedColor] = s.seedColor
            it[keys.paletteStyle] = s.paletteStyle
            it[keys.specVersion] = s.specVersion
            it[keys.brightnessEnabled] = s.brightnessEnabled
            it[keys.brightnessLevel] = s.brightnessLevel.coerceIn(0, 100)
            it[keys.shortcutTarget] = s.shortcutTarget.name
            it[keys.gridColumnsPortrait] = s.gridColumnsPortrait.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS_PORTRAIT)
            it[keys.gridColumnsLandscape] = s.gridColumnsLandscape.coerceIn(MIN_GRID_COLUMNS, MAX_GRID_COLUMNS_LANDSCAPE)
            it[keys.displayMode] = s.displayMode.name
            it[keys.cardNamesMode] = s.cardNamesMode.name
            it[keys.keepPhotoOriginals] = s.keepPhotoOriginals
        }
    }

    companion object {
        const val MIN_GRID_COLUMNS = 1
        const val MAX_GRID_COLUMNS_PORTRAIT = 4
        const val MAX_GRID_COLUMNS_LANDSCAPE = 6
    }
}
