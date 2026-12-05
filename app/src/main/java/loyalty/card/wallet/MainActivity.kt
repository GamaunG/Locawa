package loyalty.card.wallet

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import loyalty.card.wallet.barcode.BarcodeFormat
import loyalty.card.wallet.barcode.BarcodeGenerator
import loyalty.card.wallet.data.ShortcutTarget
import loyalty.card.wallet.data.WalletData
import loyalty.card.wallet.ui.LocawaApp
import loyalty.card.wallet.ui.Routes
import loyalty.card.wallet.ui.theme.LocawaTheme

class MainActivity : ComponentActivity() {
    private val container get() = AppContainer.from(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val shortcutCard = if (savedInstanceState == null) extractShortcutCard(intent) else null

        // The splash stays until the wallet is read so a shortcut opens its card
        // directly, without composing the home screen first; the theme waits for
        // the stored settings so the first frame is never the default palette.
        var startRoute by mutableStateOf(Routes.HOME)
        var ready by mutableStateOf(false)
        splash.setKeepOnScreenCondition { !ready }
        if (shortcutCard != null) {
            lifecycleScope.launch {
                val settings = container.awaitSettings()
                val data = container.wallet.awaitLoaded()
                startRoute =
                    if (data.card(shortcutCard) == null) {
                        Toast.makeText(this@MainActivity, R.string.card_not_found, Toast.LENGTH_SHORT).show()
                        Routes.HOME
                    } else {
                        prewarmBarcode(data, shortcutCard, settings.shortcutTarget)
                        shortcutRoute(shortcutCard, settings.shortcutTarget)
                    }
                ready = true
            }
        } else {
            lifecycleScope.launch {
                container.awaitSettings()
                ready = true
            }
        }

        setContent {
            if (!ready) return@setContent
            val settings by container.settingsState.collectAsStateWithLifecycle()
            LocawaTheme(settings = settings) {
                LocawaApp(container = container, startRoute = startRoute)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val id = extractShortcutCard(intent) ?: return
        val data = container.wallet.state.value
        if (data != null && container.settingsReady.value) {
            prewarmBarcode(data, id, container.settingsState.value.shortcutTarget)
        }
        container.pendingShortcutCard.value = id
    }

    /** Returns the card id of a shortcut launch, or null. */
    private fun extractShortcutCard(intent: Intent?): Long? {
        if (intent?.action != CardShortcuts.ACTION_OPEN_CARD) return null
        val id = intent.getLongExtra(CardShortcuts.EXTRA_CARD_ID, -1L)
        intent.removeExtra(CardShortcuts.EXTRA_CARD_ID)
        return id.takeIf { it >= 0 }
    }

    private fun shortcutRoute(
        cardId: Long,
        target: ShortcutTarget,
    ): String = if (target == ShortcutTarget.DETAILS) Routes.card(cardId) else Routes.show(cardId, 0)

    /** Renders the first barcode into the memory cache while the UI tree is being built. */
    private fun prewarmBarcode(
        data: WalletData,
        cardId: Long,
        target: ShortcutTarget,
    ) {
        val code = data.codesOf(cardId).firstOrNull() ?: return
        val format = BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE
        val sizePx =
            if (target == ShortcutTarget.DETAILS) {
                BarcodeGenerator.CARD_SIZE_PX
            } else {
                (resources.configuration.screenWidthDp * resources.displayMetrics.density).toInt().coerceIn(600, 1600)
            }
        if (BarcodeGenerator.cached(code.content, format, sizePx) != null) return
        container.applicationScope.launch {
            runCatching { BarcodeGenerator.renderAsync(code.content, format, sizePx) }
        }
    }
}
