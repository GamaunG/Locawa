package loyalty.card.wallet

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import java.io.File

/** Pinned home-screen shortcuts that open a card directly. */
class CardShortcuts(
    context: Context,
) {
    private val context = context.applicationContext
    private val manager = context.getSystemService(ShortcutManager::class.java)

    fun intentFor(cardId: Long): Intent =
        Intent(context, MainActivity::class.java)
            .setAction(ACTION_OPEN_CARD)
            .putExtra(EXTRA_CARD_ID, cardId)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

    /**
     * Returns false when the launcher does not support pinned shortcuts or the request was declined synchronously.
     * [iconFile] is used as the shortcut icon; falls back to the app icon.
     */
    fun requestPin(
        cardId: Long,
        label: String,
        iconFile: File? = null,
    ): Boolean {
        if (!manager.isRequestPinShortcutSupported) return false
        val icon =
            iconFile
                ?.takeIf { it.exists() }
                ?.let { runCatching { Icon.createWithFilePath(it.absolutePath) }.getOrNull() }
                ?: Icon.createWithResource(context, R.mipmap.ic_launcher)
        val info =
            ShortcutInfo
                .Builder(context, "card-$cardId")
                .setShortLabel(label)
                .setLongLabel(label)
                .setIcon(icon)
                .setIntent(intentFor(cardId))
                .build()
        return manager.requestPinShortcut(info, null)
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

    companion object {
        fun from(context: Context): AppContainer = (context.applicationContext as LocawaApp).container
    }
}
