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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import loyalty.card.wallet.data.ShortcutTarget
import loyalty.card.wallet.ui.LocawaApp
import loyalty.card.wallet.ui.Routes
import loyalty.card.wallet.ui.theme.LocawaTheme

class MainActivity : ComponentActivity() {
    private val container get() = AppContainer.from(this)

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val shortcutCard = consumeShortcut(intent)

        // The splash stays until the wallet is read so a shortcut opens its card
        // directly, without composing the home screen first; the theme waits for
        // the stored settings so the first frame is never the default palette.
        var startRoute by mutableStateOf(Routes.HOME)
        var ready by mutableStateOf(false)
        splash.setKeepOnScreenCondition { !ready }
        if (savedInstanceState == null && shortcutCard != null) {
            lifecycleScope.launch {
                container.settings.flow.first()
                val data = container.wallet.awaitLoaded()
                startRoute =
                    if (data.card(shortcutCard) == null) {
                        Toast.makeText(this@MainActivity, R.string.card_not_found, Toast.LENGTH_SHORT).show()
                        Routes.HOME
                    } else {
                        shortcutRoute(shortcutCard)
                    }
                // The start route already opens the card; the pending id must
                // not trigger a second navigation from the composable.
                container.pendingShortcutCard.value = null
                ready = true
            }
        } else {
            lifecycleScope.launch {
                container.settings.flow.first()
                ready = true
            }
        }

        setContent {
            val settings by container.settingsState.collectAsStateWithLifecycle()
            LocawaTheme(settings = settings) {
                LocawaApp(container = container, startRoute = startRoute)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShortcut(intent)
    }

    /** Returns the card id of a shortcut launch, or null; warm launches go through the container. */
    private fun consumeShortcut(intent: Intent?): Long? {
        if (intent?.action != CardShortcuts.ACTION_OPEN_CARD) return null
        val id = intent.getLongExtra(CardShortcuts.EXTRA_CARD_ID, -1L)
        intent.removeExtra(CardShortcuts.EXTRA_CARD_ID)
        if (id < 0) return null
        container.pendingShortcutCard.value = id
        return id
    }

    private suspend fun shortcutRoute(cardId: Long): String {
        val target =
            container.settings.flow
                .first()
                .shortcutTarget
        return if (target == ShortcutTarget.DETAILS) Routes.card(cardId) else Routes.show(cardId, 0)
    }
}
