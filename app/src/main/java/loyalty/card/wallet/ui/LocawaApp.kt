package loyalty.card.wallet.ui

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.core.animateDp
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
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
    val context = LocalContext.current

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

    /** Back from a screen opened directly by a shortcut exits to the launcher instead of opening Home. */
    fun NavBackStackEntry.safeBackOrExit() {
        if (navController.currentBackStackEntry != this) return
        if (navController.previousBackStackEntry == null) {
            (context as? Activity)?.finish()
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

    val pendingCard by container.pendingShortcutCard.collectAsStateWithLifecycle()
    val wallet by container.wallet.state.collectAsStateWithLifecycle()
    val currentEntry by navController.currentBackStackEntryAsState()

    // Shortcut targets replace the whole back stack so switching from one open
    // shortcut card to another works directly and Back still returns to the launcher.
    LaunchedEffect(pendingCard, wallet) {
        val id = pendingCard ?: return@LaunchedEffect
        val data = wallet ?: return@LaunchedEffect
        if (data.card(id) == null) {
            Toast.makeText(context, R.string.card_not_found, Toast.LENGTH_SHORT).show()
            navController.navigate(Routes.HOME) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        } else {
            val target = container.settingsState.value.shortcutTarget
            val route = if (target == ShortcutTarget.DETAILS) Routes.card(id) else Routes.show(id, 0)
            navController.navigate(route) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
        }
        container.pendingShortcutCard.value = null
    }

    NavHost(
        navController = navController,
        startDestination = startRoute,
        enterTransition = { fadeIn(animationSpec = tween(300)) },
        exitTransition = { fadeOut(animationSpec = tween(300)) },
        popEnterTransition = { fadeIn(animationSpec = tween(300)) },
        popExitTransition = { fadeOut(animationSpec = tween(300)) },
        predictivePopEnterTransition = { _ -> fadeIn(animationSpec = tween(300)) },
        predictivePopExitTransition = { _ -> fadeOut(animationSpec = tween(300)) },
    ) {
        composable(Routes.HOME) { entry ->
            ScreenContainer {
                HomeScreen(
                    container = container,
                    folderId = null,
                    onOpenCard = { entry.safeNavigate(Routes.card(it)) },
                    onOpenFolder = { entry.safeNavigate(Routes.folder(it)) },
                    onOpenSettings = { entry.safeNavigate(Routes.SETTINGS) },
                    onPhotoReady = { file -> entry.safeOpenEditor(file, Routes.CARD_NEW) },
                )
            }
        }
        composable(
            route = "folder/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            ScreenContainer {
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
        }
        composable(
            route = "card/{id}",
            arguments = listOf(navArgument("id") { type = NavType.LongType }),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: -1L
            BackHandler(enabled = currentEntry == entry && navController.previousBackStackEntry == null) {
                entry.safeBackOrExit()
            }
            ScreenContainer {
                CardScreen(
                    container = container,
                    cardId = id,
                    onBack = { entry.safeBackOrExit() },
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
            ScreenContainer {
                ShowScreen(
                    container = container,
                    cardId = entry.arguments?.getLong("cardId") ?: -1L,
                    initialIndex = entry.arguments?.getInt("index") ?: 0,
                    onBack = { entry.safeBackOrExit() },
                )
            }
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
            ScreenContainer {
                PhotoEditorScreen(
                    container = container,
                    cardId = entry.arguments?.getLong("cardId") ?: Routes.CARD_NEW,
                    folderId = entry.arguments?.getLong("folderId")?.takeIf { it >= 0 },
                    onDone = { entry.safeBackOrExit() },
                    onCardCreated = { newCardId ->
                        if (navController.currentBackStackEntry == entry) {
                            navController.navigate(Routes.card(newCardId)) {
                                popUpTo(entry.destination.id) { inclusive = true }
                            }
                        }
                    },
                )
            }
        }
        composable(Routes.SETTINGS) { entry ->
            ScreenContainer {
                SettingsScreen(
                    container = container,
                    onBack = { entry.safePopBack() },
                    onOpenAbout = { entry.safeNavigate(Routes.ABOUT) },
                )
            }
        }
        composable(Routes.ABOUT) { entry ->
            ScreenContainer {
                AboutScreen(
                    container = container,
                    onBack = { entry.safePopBack() },
                )
            }
        }
    }
}

/** Rounds the outgoing screen corners dynamically during predictive back and transitions. */
@Composable
private fun AnimatedContentScope.ScreenContainer(content: @Composable () -> Unit) {
    val corner =
        transition.animateDp(label = "backCorner") { state ->
            if (state == EnterExitState.PostExit) 28.dp else 0.dp
        }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Assigned every frame so the layer stops clipping once the
                    // corners are square again; a conditional assignment would
                    // leave the last non-zero shape and the clip flag in place.
                    val c = corner.value
                    shape = RoundedCornerShape(c)
                    clip = c > 0.dp
                },
    ) {
        content()
    }
}
