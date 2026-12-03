package loyalty.card.wallet.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.first
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.data.ShortcutTarget
import loyalty.card.wallet.ui.card.CardScreen
import loyalty.card.wallet.ui.editor.PhotoEditorScreen
import loyalty.card.wallet.ui.home.HomeScreen
import loyalty.card.wallet.ui.settings.AboutScreen
import loyalty.card.wallet.ui.settings.SettingsScreen
import loyalty.card.wallet.ui.show.ShowScreen

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val CARD_NEW = -1L

    fun folder(id: Long) = "folder/$id"

    fun card(id: Long) = "card/$id"

    fun show(cardId: Long, index: Int) = "show/$cardId?index=$index"

    fun editor(cardId: Long) = "editor?cardId=$cardId"
}

@Composable
fun LocawaApp(
    container: AppContainer,
    startRoute: String = Routes.HOME,
) {
    val navController = rememberNavController()

    /** Back from a screen opened directly by a shortcut lands on Home instead of leaving the app. */
    fun backOrHome() {
        if (navController.previousBackStackEntry == null) {
            navController.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
        } else {
            navController.popBackStack()
        }
    }
    val context = LocalContext.current
    val pendingCard by container.pendingShortcutCard.collectAsStateWithLifecycle()
    val wallet by container.wallet.state.collectAsStateWithLifecycle()

    // Shortcut targets open on top of Home regardless of what was shown before.
    LaunchedEffect(pendingCard, wallet) {
        val id = pendingCard ?: return@LaunchedEffect
        val data = wallet ?: return@LaunchedEffect
        if (data.card(id) == null) {
            Toast.makeText(context, R.string.card_not_found, Toast.LENGTH_SHORT).show()
            navController.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
        } else {
            val target =
                container.settings.flow
                    .first()
                    .shortcutTarget
            val route = if (target == ShortcutTarget.DETAILS) Routes.card(id) else Routes.show(id, 0)
            navController.navigate(route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
        container.pendingShortcutCard.value = null
    }

    NavHost(navController = navController, startDestination = startRoute) {
        composable(Routes.HOME) {
            HomeScreen(
                container = container,
                folderId = null,
                onOpenCard = { navController.navigate(Routes.card(it)) },
                onOpenFolder = { navController.navigate(Routes.folder(it)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onPhotoReady = { file ->
                    container.pendingEditorSource =
                        loyalty.card.wallet.EditorSource
                            .NewPhoto(file)
                    navController.navigate(Routes.editor(Routes.CARD_NEW))
                },
            )
        }
        composable(
            route = "folder/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            HomeScreen(
                container = container,
                folderId = id,
                onOpenCard = { navController.navigate(Routes.card(it)) },
                onOpenFolder = { navController.navigate(Routes.folder(it)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onPhotoReady = { file ->
                    container.pendingEditorSource =
                        loyalty.card.wallet.EditorSource
                            .NewPhoto(file)
                    navController.navigate(Routes.editor(Routes.CARD_NEW))
                },
                onBack = { navController.popBackStack() },
            )
        }
        composable(
            route = "card/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            CardScreen(
                container = container,
                cardId = id,
                onBack = ::backOrHome,
                onShow = { index -> navController.navigate(Routes.show(id, index)) },
                onEditPhoto = { photoId ->
                    container.pendingEditorSource =
                        loyalty.card.wallet.EditorSource
                            .EditPhoto(photoId)
                    navController.navigate(Routes.editor(id))
                },
                onPhotoReady = { file ->
                    container.pendingEditorSource =
                        loyalty.card.wallet.EditorSource
                            .NewPhoto(file)
                    navController.navigate(Routes.editor(id))
                },
            )
        }
        composable(
            route = "show/{cardId}?index={index}",
            arguments =
                listOf(
                    navArgument("cardId") { type = NavType.LongType },
                    navArgument("index") {
                        type = NavType.IntType
                        defaultValue = 0
                    },
                ),
        ) { entry ->
            ShowScreen(
                container = container,
                cardId = entry.arguments?.getLong("cardId") ?: -1L,
                initialIndex = entry.arguments?.getInt("index") ?: 0,
                onBack = ::backOrHome,
            )
        }
        composable(
            route = "editor?cardId={cardId}",
            arguments =
                listOf(
                    navArgument("cardId") {
                        type = NavType.LongType
                        defaultValue = Routes.CARD_NEW
                    },
                ),
        ) { entry ->
            PhotoEditorScreen(
                container = container,
                cardId = entry.arguments?.getLong("cardId") ?: Routes.CARD_NEW,
                onDone = ::backOrHome,
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onOpenAbout = { navController.navigate(Routes.ABOUT) },
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(
                container = container,
                onBack = { navController.popBackStack() },
            )
        }
    }
}
