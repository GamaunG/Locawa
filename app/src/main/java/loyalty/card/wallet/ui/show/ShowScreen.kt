package loyalty.card.wallet.ui.show

import android.app.Activity
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import loyalty.card.wallet.AppContainer
import loyalty.card.wallet.R
import loyalty.card.wallet.barcode.BarcodeFormat
import loyalty.card.wallet.barcode.BarcodeGenerator
import loyalty.card.wallet.ui.icons.arrow_back

/**
 * Full-screen code presentation on a white background. Optionally raises the
 * window brightness and keeps the screen on while visible.
 */
@Composable
fun ShowScreen(
    container: AppContainer,
    cardId: Long,
    initialIndex: Int,
    onBack: () -> Unit,
) {
    val wallet by container.wallet.state.collectAsStateWithLifecycle()
    val settings by container.settingsState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val card = wallet?.card(cardId)
    val codes = wallet?.codesOf(cardId).orEmpty()
    val pagerState = rememberPagerState(initialPage = initialIndex.coerceIn(0, (codes.size - 1).coerceAtLeast(0))) { codes.size }

    BackHandler { onBack() }

    LaunchedEffect(wallet) {
        val w = wallet ?: return@LaunchedEffect
        if (w.card(cardId) == null) {
            Toast.makeText(context, R.string.card_not_found, Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    val view = LocalView.current
    DisposableEffect(settings.brightnessEnabled, settings.brightnessLevel, context) {
        val window = (context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        val original = window?.attributes?.screenBrightness
        // The theme sets the appearance per dark/light; capture it so leaving the
        // screen restores it instead of leaving dark icons over a dark app.
        val wasLightStatus = controller?.isAppearanceLightStatusBars ?: true
        val wasLightNavigation = controller?.isAppearanceLightNavigationBars ?: true
        if (window != null) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            if (settings.brightnessEnabled) {
                window.attributes =
                    window.attributes.apply { screenBrightness = settings.brightnessLevel / 100f }
            }
        }
        if (controller != null) {
            // Dark icons on the white presentation background regardless of the theme.
            controller.isAppearanceLightStatusBars = true
            controller.isAppearanceLightNavigationBars = true
        }
        onDispose {
            if (window != null) {
                window.attributes =
                    window.attributes.apply {
                        screenBrightness = original ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
            if (controller != null) {
                controller.isAppearanceLightStatusBars = wasLightStatus
                controller.isAppearanceLightNavigationBars = wasLightNavigation
            }
        }
    }

    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        Column(modifier = Modifier.fillMaxSize().navigationBarsPadding()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                beyondViewportPageCount = 1,
            ) { page ->
                codes.getOrNull(page)?.let { code ->
                    CodePage(code.content, BarcodeFormat.fromName(code.format) ?: BarcodeFormat.QR_CODE)
                }
            }
            if (codes.size > 1) {
                Text(
                    text = "${pagerState.currentPage + 1} / ${codes.size}",
                    color = Color.Black.copy(alpha = 0.5f),
                    style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                    modifier =
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = if (compact) 2.dp else 4.dp, bottom = if (compact) 8.dp else 12.dp),
                )
            }
        }
        Text(
            text = card?.name.orEmpty(),
            color = Color.Black,
            style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 56.dp, end = 56.dp),
        )
        Surface(
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.06f),
            onClick = onBack,
            modifier =
                Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 8.dp, top = 8.dp)
                    .size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(arrow_back, contentDescription = stringResource(R.string.back), tint = Color.Black)
            }
        }
    }
}

@Composable
private fun CodePage(
    content: String,
    format: BarcodeFormat,
) {
    val sizePx = rememberSizePx()
    val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 480
    val bitmapState =
        remember(content, format, sizePx) {
            mutableStateOf(BarcodeGenerator.cached(content, format, sizePx))
        }
    LaunchedEffect(bitmapState) {
        if (bitmapState.value == null) {
            bitmapState.value = runCatching { BarcodeGenerator.renderAsync(content, format, sizePx) }.getOrNull()
        }
    }
    val bitmap = bitmapState.value
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(top = if (compact) 8.dp else 52.dp, start = 24.dp, end = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            bitmap?.let {
                Image(bitmap = it, contentDescription = content, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            }
        }
        Spacer(Modifier.height(if (compact) 6.dp else 12.dp))
        Text(
            text = content,
            color = Color.Black,
            style = androidx.compose.material3.MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            maxLines = if (compact) 2 else 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(if (compact) 8.dp else 20.dp))
    }
}

@Composable
private fun rememberSizePx(): Int {
    val metrics = androidx.compose.ui.platform.LocalConfiguration.current
    return (metrics.screenWidthDp * androidx.compose.ui.platform.LocalDensity.current.density).toInt().coerceIn(600, 1600)
}
