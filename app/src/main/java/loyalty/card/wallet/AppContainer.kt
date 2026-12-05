package loyalty.card.wallet

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.imaging.AdaptiveIcon
import loyalty.card.wallet.imaging.IconCrop
import java.io.File

/** Pinned home-screen shortcuts that open a card directly. */
class CardShortcuts(
    context: Context,
) {
    private val context = context.applicationContext

    fun intentFor(cardId: Long): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_CARD)
            .putExtra(EXTRA_CARD_ID, cardId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    identifier = "card-$cardId"
                }
            }

    /**
     * Requests a pinned shortcut whose icon is the card's cover photo, falling
     * back to the app icon. The photo is decoded into an adaptive bitmap and
     * embedded in the shortcut record itself: launchers cannot read the app's
     * private storage, so a file path would render as a placeholder. Returns
     * false when the launcher does not support pinned shortcuts.
     */
    suspend fun requestPin(
        cardId: Long,
        label: String,
        coverFile: File? = null,
        iconCrop: IconCrop = IconCrop(),
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return@withContext false
            val icon =
                coverFile
                    ?.takeIf { it.exists() }
                    ?.let { AdaptiveIcon.fromPhoto(it, iconCrop) }
                    ?.let { IconCompat.createWithAdaptiveBitmap(it) }
                    ?: IconCompat.createWithResource(context, R.mipmap.ic_launcher)
            val info =
                ShortcutInfoCompat
                    .Builder(context, "card-$cardId")
                    .setShortLabel(label)
                    .setLongLabel(label)
                    .setIcon(icon)
                    .setIntent(intentFor(cardId))
                    .build()
            ShortcutManagerCompat.requestPinShortcut(context, info, null)
        }

    companion object {
        const val ACTION_OPEN_CARD = "loyalty.card.wallet.OPEN_CARD"
        const val EXTRA_CARD_ID = "cardId"
    }

    fun isPinned(cardId: Long): Boolean {
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return false
        return ShortcutManagerCompat
            .getShortcuts(context, ShortcutManagerCompat.FLAG_MATCH_PINNED)
            .any { it.id == "card-$cardId" }
    }

    suspend fun updatePin(
        cardId: Long,
        label: String,
        coverFile: File? = null,
        iconCrop: IconCrop = IconCrop(),
    ): Boolean =
        withContext(Dispatchers.IO) {
            val icon =
                coverFile
                    ?.takeIf { it.exists() }
                    ?.let { AdaptiveIcon.fromPhoto(it, iconCrop) }
                    ?.let { IconCompat.createWithAdaptiveBitmap(it) }
                    ?: IconCompat.createWithResource(context, R.mipmap.ic_launcher)
            val info =
                ShortcutInfoCompat
                    .Builder(context, "card-$cardId")
                    .setShortLabel(label)
                    .setLongLabel(label)
                    .setIcon(icon)
                    .setIntent(intentFor(cardId))
                    .build()
            ShortcutManagerCompat.updateShortcuts(context, listOf(info))
        }
}

/** Source handed to the photo editor; consumed once when the editor opens. */
sealed interface EditorSource {
    data class NewPhoto(
        val file: java.io.File,
    ) : EditorSource

    data class EditPhoto(
        val photoId: Long,
    ) : EditorSource
}

/** Process-wide singletons; everything here is cheap to construct. */
class AppContainer(
    context: Context,
) {
    private val app = context.applicationContext as LocawaApp
    val applicationScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.Default)
    val wallet =
        loyalty.card.wallet.data
            .WalletStore(app, applicationScope)
    val settings =
        loyalty.card.wallet.data
            .SettingsStore(app)

    private val _settingsState =
        MutableStateFlow(
            loyalty.card.wallet.data
                .AppSettings(),
        )

    /** Hot settings stream: populated before the splash hides so screens never render defaults. */
    val settingsState: StateFlow<loyalty.card.wallet.data.AppSettings> = _settingsState.asStateFlow()

    private val _settingsReady = MutableStateFlow(false)
    val settingsReady: StateFlow<Boolean> = _settingsReady.asStateFlow()

    val shortcuts = CardShortcuts(app)

    /** Card id requested by a shortcut while the navigation graph was not ready. */
    val pendingShortcutCard = MutableStateFlow<Long?>(null)
    var pendingEditorSource: EditorSource? = null

    private val packageInfo by lazy(LazyThreadSafetyMode.PUBLICATION) {
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0) }.getOrNull()
    }

    val versionName: String by lazy(LazyThreadSafetyMode.PUBLICATION) {
        packageInfo?.versionName ?: ""
    }

    val versionCode: Long by lazy(LazyThreadSafetyMode.PUBLICATION) {
        packageInfo?.let {
            androidx.core.content.pm.PackageInfoCompat
                .getLongVersionCode(it)
        } ?: 0L
    }

    init {
        applicationScope.launch {
            settings.flow.collect {
                _settingsState.value = it
                _settingsReady.value = true
            }
        }
        // Sweep leftovers of interrupted exports, imports or crashes after the
        // wallet is loaded so startup I/O is not contended. Recent camera
        // captures are kept so a process-death TakePicture return still finds its file.
        applicationScope.launch(Dispatchers.IO) {
            wallet.awaitLoaded()
            cleanupStaleCache(app.cacheDir)
        }
    }

    /** Suspends until the initial settings have been loaded into [settingsState]. */
    suspend fun awaitSettings(): loyalty.card.wallet.data.AppSettings {
        _settingsReady.first { it }
        return _settingsState.value
    }

    private fun cleanupStaleCache(cacheDir: File) {
        val cameraCutoff = System.currentTimeMillis() - CAMERA_CACHE_TTL_MS
        cacheDir.listFiles()?.forEach { entry ->
            when {
                entry.name == "export.zip" ||
                    entry.name.startsWith("picked-") ||
                    entry.name.startsWith("import-") ||
                    entry.name == "image_cache" ||
                    entry.name == "coil3_disk_cache" -> {
                    entry.deleteRecursively()
                }
                entry.name == "camera" && entry.isDirectory -> {
                    entry.listFiles()?.forEach { f -> if (f.isFile && f.lastModified() < cameraCutoff) f.delete() }
                }
            }
        }
    }

    companion object {
        private const val CAMERA_CACHE_TTL_MS = 3_600_000L

        fun from(context: Context): AppContainer = (context.applicationContext as LocawaApp).container
    }
}
