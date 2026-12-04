package loyalty.card.wallet

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import loyalty.card.wallet.imaging.AdaptiveIcon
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
    ): Boolean =
        withContext(Dispatchers.IO) {
            if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return@withContext false
            val icon =
                coverFile
                    ?.takeIf { it.exists() }
                    ?.let { AdaptiveIcon.fromPhoto(it) }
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

    /** Hot settings stream: collected once at process start so screens never render defaults. */
    val settingsState: StateFlow<loyalty.card.wallet.data.AppSettings> =
        settings.flow
            .stateIn(
                applicationScope,
                SharingStarted.Eagerly,
                loyalty.card.wallet.data
                    .AppSettings(),
            )
    val shortcuts = CardShortcuts(app)

    /** Card id requested by a shortcut while the navigation graph was not ready. */
    val pendingShortcutCard = MutableStateFlow<Long?>(null)
    var pendingEditorSource: EditorSource? = null

    val versionName: String =
        runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "" }.getOrDefault("")

    val versionCode: Long =
        runCatching {
            androidx.core.content.pm.PackageInfoCompat
                .getLongVersionCode(app.packageManager.getPackageInfo(app.packageName, 0))
        }.getOrDefault(0L)

    init {
        // Sweep leftovers of interrupted exports, imports or crashes. Recent
        // camera captures are kept so a process-death TakePicture return still
        // finds its file.
        applicationScope.launch(Dispatchers.IO) { cleanupStaleCache(app.cacheDir) }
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
