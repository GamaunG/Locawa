package loyalty.card.wallet.ui

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.first
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.EditorSource
import loyalty.card.wallet.R
import loyalty.card.wallet.data.ShortcutTarget
import loyalty.card.wallet.ui.card.CardScreen
import loyalty.card.wallet.ui.editor.PhotoEditorScreen
import loyalty.card.wallet.ui.home.HomeScreen
import loyalty.card.wallet.ui.settings.AboutScreen
import loyalty.card.wallet.ui.settings.SettingsScreen
import loyalty.card.wallet.ui.show.ShowScreen
import java.io.File

object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val CARD_NEW = -1L

    fun folder(id: Long) = "folder/$id"

    fun card(id: Long) = "card/$id"

    fun show(cardId: Long, index: Int) = "show/$cardId?index=$index"

    /** [folderId] is the folder a new card (cardId = [CARD_NEW]) should be created in. */
    fun editor(
        cardId: Long,
        folderId: Long? = null,
    ): String = "editor?cardId=$cardId&folderId=${folderId ?: CARD_NEW}"

    const val EDITOR_ROUTE = "editor?cardId={cardId}&folderId={folderId}"
}

@Composable
fun LocawaApp(
    container: AppContainer,
    startRoute: String = Routes.HOME,
) {
    val navController = rememberNavController()

    // Navigation helpers are scoped to the calling NavBackStackEntry: once it
    // starts leaving, currentBackStackEntry updates synchronously, so duplicate
    // taps during transitions cannot stack screens or pop the root destination.
    fun NavBackStackEntry.safeNavigate(route: String) {
        if (navController.currentBackStackEntry == this) {
            navController.navigate(route)
        }
    }

    fun NavBackStackEntry.safePopBack() {
        if (navController.currentBackStackEntry == this && navController.previousBackStackEntry != null) {
            navController.popBackStack()
        }
    }

    /** Back from a screen opened directly by a shortcut lands on Home instead of leaving the app. */
    fun NavBackStackEntry.safeBackOrHome() {
        if (navController.currentBackStackEntry != this) return
        if (navController.previousBackStackEntry == null) {
            navController.navigate(Routes.HOME) { popUpTo(0) { inclusive = true } }
        } else {
            navController.popBackStack()
        }
    }

    fun NavBackStackEntry.safeOpenEditor(
        file: File,
        cardId: Long,
        folderId: Long? = null,
    ) {
        if (navController.currentBackStackEntry == this) {
            container.pendingEditorSource = EditorSource.NewPhoto(file)
            navController.navigate(Routes.editor(cardId, folderId))
        } else {
            file.delete()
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
        composable(Routes.HOME) { entry ->
            HomeScreen(
                container = container,
                folderId = null,
                onOpenCard = { entry.safeNavigate(Routes.card(it)) },
                onOpenFolder = { entry.safeNavigate(Routes.folder(it)) },
                onOpenSettings = { entry.safeNavigate(Routes.SETTINGS) },
                onPhotoReady = { file -> entry.safeOpenEditor(file, Routes.CARD_NEW) },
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
                onOpenCard = { entry.safeNavigate(Routes.card(it)) },
                onOpenFolder = { entry.safeNavigate(Routes.folder(it)) },
                onOpenSettings = { entry.safeNavigate(Routes.SETTINGS) },
                onPhotoReady = { file -> entry.safeOpenEditor(file, Routes.CARD_NEW, id) },
                onBack = { entry.safePopBack() },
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
                onBack = { entry.safeBackOrHome() },
                onShow = { index -> entry.safeNavigate(Routes.show(id, index)) },
                onEditPhoto = { photoId ->
                    if (navController.currentBackStackEntry == entry) {
                        container.pendingEditorSource = EditorSource.EditPhoto(photoId)
                        navController.navigate(Routes.editor(id))
                    }
                },
                onPhotoReady = { file -> entry.safeOpenEditor(file, id) },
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
                onBack = { entry.safeBackOrHome() },
            )
        }
        composable(
            route = Routes.EDITOR_ROUTE,
            arguments =
                listOf(
                    navArgument("cardId") {
                        type = NavType.LongType
                        defaultValue = Routes.CARD_NEW
                    },
                    navArgument("folderId") {
                        type = NavType.LongType
                        defaultValue = Routes.CARD_NEW
                    },
                ),
        ) { entry ->
            PhotoEditorScreen(
                container = container,
                cardId = entry.arguments?.getLong("cardId") ?: Routes.CARD_NEW,
                folderId = entry.arguments?.getLong("folderId")?.takeIf { it >= 0 },
                onDone = { entry.safeBackOrHome() },
            )
        }
        composable(Routes.SETTINGS) { entry ->
            SettingsScreen(
                container = container,
                onBack = { entry.safePopBack() },
                onOpenAbout = { entry.safeNavigate(Routes.ABOUT) },
            )
        }
        composable(Routes.ABOUT) { entry ->
            AboutScreen(
                container = container,
                onBack = { entry.safePopBack() },
            )
        }
    }
}
