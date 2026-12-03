package loyalty.card.wallet.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamiccolor.ColorSpec
import com.materialkolor.material3.rememberDynamicColorScheme
import loyalty.card.wallet.data.AppSettings

enum class ThemeMode {
    AUTO,
    LIGHT,
    DARK,
    OLED,
}

/** Spec versions offered in Settings; names match MaterialKolor's ColorSpec.SpecVersion. */
val SPEC_VERSIONS = listOf("SPEC_2021", "SPEC_2025", "SPEC_2026")

/** Palette styles offered in Settings; names match MaterialKolor's PaletteStyle. */
val PALETTE_STYLES = listOf("TonalSpot", "Neutral", "Vibrant", "Expressive", "Rainbow", "FruitSalad", "Monochrome", "Fidelity", "Content")

fun specVersionOf(name: String): ColorSpec.SpecVersion =
    when (name) {
        "SPEC_2021" -> ColorSpec.SpecVersion.SPEC_2021
        "SPEC_2026" -> ColorSpec.SpecVersion.SPEC_2026
        else -> ColorSpec.SpecVersion.SPEC_2025
    }

fun paletteStyleOf(name: String): PaletteStyle = PaletteStyle.fromNameOrNull(name) ?: PaletteStyle.TonalSpot

/** Dark scheme variant with pure black surfaces. */
fun ColorScheme.toAmoled(): ColorScheme =
    copy(
        background = Color.Black,
        surface = Color.Black,
        surfaceContainer = Color.Black,
        surfaceContainerHigh = surfaceContainerHigh.darken(0.85f),
        surfaceContainerHighest = surfaceContainerHighest.darken(0.85f),
        surfaceVariant = surfaceVariant.darken(0.8f),
        inverseSurface = inverseSurface.darken(0.8f),
        primaryContainer = primaryContainer.darken(0.8f),
        secondaryContainer = secondaryContainer.darken(0.8f),
        tertiaryContainer = tertiaryContainer.darken(0.8f),
        errorContainer = errorContainer.darken(0.8f),
        outline = outline.darken(0.8f),
        outlineVariant = outlineVariant.darken(0.8f),
        scrim = Color.Black,
    )

/** Composite this color over black at the given alpha — darkens without losing hue. */
private fun Color.darken(alpha: Float): Color = copy(alpha = alpha).compositeOver(Color.Black)

@Composable
fun LocawaTheme(
    settings: AppSettings,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark =
        when (settings.themeMode) {
            ThemeMode.AUTO -> systemDark
            ThemeMode.LIGHT -> false
            ThemeMode.DARK, ThemeMode.OLED -> true
        }
    val isOled = settings.themeMode == ThemeMode.OLED
    val context = LocalContext.current

    val scheme =
        if (settings.useSystemColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val base = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            if (isOled) base.toAmoled() else base
        } else {
            rememberDynamicColorScheme(
                seedColor = Color(settings.seedColor),
                isDark = isDark,
                isAmoled = isOled,
                style = paletteStyleOf(settings.paletteStyle),
                specVersion = specVersionOf(settings.specVersion),
            )
        }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? android.app.Activity)?.window ?: return@SideEffect
            WindowCompat.setDecorFitsSystemWindows(window, false)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
        }
    }
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        content = content,
    )
}

val AppTypography =
    Typography(
        displayLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 32.sp, lineHeight = 40.sp),
        headlineMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 32.sp),
        titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp),
        bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp),
    )
