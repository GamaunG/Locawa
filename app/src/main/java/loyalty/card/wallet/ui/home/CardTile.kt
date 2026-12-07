package loyalty.card.wallet.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import loyalty.card.wallet.data.CARD_CORNER_RATIO
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.CardAppearance
import loyalty.card.wallet.data.CardNamesMode
import loyalty.card.wallet.data.CardStyle
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.ui.icons.check
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** One entry in a folder's 2x2 collage preview; [cover] is null for photo-less cards. */
data class FolderCardPreview(
    val card: Card,
    val cover: Photo?,
)

val CardShape =
    RoundedCornerShape(
        object : CornerSize {
            override fun toPx(
                shapeSize: Size,
                density: Density,
            ): Float = shapeSize.width * CARD_CORNER_RATIO
        },
    )

/** Card-shaped tile: cover photo, generated preview or a folder collage, with a name overlay. */
@Composable
fun CardTile(
    card: Card,
    cover: Photo?,
    folderCards: List<FolderCardPreview>,
    photoFiles: PhotoFiles,
    modifier: Modifier = Modifier,
    countText: String? = null,
    compactCountText: String? = null,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    namesMode: CardNamesMode = CardNamesMode.ALL,
    topName: Boolean = false,
    selectionMode: Boolean = false,
    selected: Boolean = false,
    indeterminate: Boolean = false,
    onSelectionClick: (() -> Unit)? = null,
) {
    val showFolderBar = card.isFolder && namesMode != CardNamesMode.NONE
    val showCountPill = countText != null
    val showPhotoOverlay = !card.isFolder && cover != null && ((card.name.isNotBlank() && namesMode == CardNamesMode.ALL) || showCountPill)
    val showFallbackPillOverlay = !card.isFolder && cover == null && showCountPill
    val showGeneratedName = namesMode != CardNamesMode.NONE

    Surface(
        shape = CardShape,
        color = Color(card.color),
        tonalElevation = if (highlighted || selected || indeterminate) 6.dp else 1.dp,
        shadowElevation = if (highlighted || selected || indeterminate) 8.dp else 2.dp,
        border =
            if (highlighted || selected || indeterminate) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
        modifier =
            modifier
                .aspectRatio(CARD_RATIO)
                .clip(CardShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val scale = sqrt((maxWidth.value / 360f).coerceAtLeast(0.05f))
            val density = LocalDensity.current

            when {
                card.isFolder -> {
                    FolderCollage(folderCards, photoFiles, card.color, showGeneratedNames = showGeneratedName)
                }
                cover != null -> {
                    CoverImage(cover, photoFiles)
                }
                else -> {
                    GeneratedPreview(
                        name = if (showGeneratedName) card.name else "",
                        appearance = card.appearance,
                        topName = topName,
                        selectionShift = selectionMode,
                    )
                }
            }
            if (showFolderBar || showPhotoOverlay || showFallbackPillOverlay) {
                val horizPad = (12f * scale).dp
                val vertPad = (10f * scale).dp
                val startPad = if (selectionMode && topName) selectionNameStartPad(scale) else horizPad
                val pillHorizPad = (9f * scale).dp
                val pillVertPad = (3.5f * scale).dp
                val gap = (8f * scale).dp
                val maxNameLines = if (topName) 1 else 2
                val nameStyle =
                    MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (18f * scale).sp,
                        lineHeight = (22f * scale).sp,
                    )
                val pillStyle =
                    MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = (13.5f * scale).sp,
                        lineHeight = (16f * scale).sp,
                    )
                val shownCount =
                    if (countText == null) {
                        null
                    } else {
                        val compact = compactCountText ?: countText
                        if (compact == countText) {
                            countText
                        } else {
                            val textMeasurer = rememberTextMeasurer()
                            val startPadPx = with(density) { startPad.toPx() }
                            val horizPadPx = with(density) { horizPad.toPx() }
                            val pillHorizPadPx = with(density) { pillHorizPad.toPx() }
                            val gapPx = with(density) { gap.toPx() }
                            val rowWidthPx = (constraints.maxWidth - startPadPx - horizPadPx).roundToInt().coerceAtLeast(0)
                            val useCompact =
                                remember(
                                    card.name,
                                    countText,
                                    compact,
                                    nameStyle,
                                    pillStyle,
                                    rowWidthPx,
                                    pillHorizPadPx,
                                    gapPx,
                                    maxNameLines,
                                ) {
                                    val fullPill =
                                        textMeasurer.measure(
                                            text = countText,
                                            style = pillStyle,
                                            maxLines = 1,
                                            softWrap = false,
                                        )
                                    val fullPillBoxW = (fullPill.size.width + pillHorizPadPx * 2f).roundToInt()
                                    if (fullPill.hasVisualOverflow || fullPillBoxW > rowWidthPx) {
                                        true
                                    } else if (card.name.isBlank()) {
                                        false
                                    } else {
                                        val availNameW = (rowWidthPx - fullPillBoxW - gapPx.roundToInt()).coerceAtLeast(0)
                                        if (availNameW == 0) {
                                            true
                                        } else {
                                            textMeasurer
                                                .measure(
                                                    text = card.name,
                                                    style = nameStyle,
                                                    maxLines = maxNameLines,
                                                    overflow = TextOverflow.Ellipsis,
                                                    constraints = Constraints(maxWidth = availNameW),
                                                ).hasVisualOverflow
                                        }
                                    }
                                }
                            if (useCompact) compact else countText
                        }
                    }

                // Stack mode leaves only the top strip of collapsed cards uncovered, so
                // the gradient and label move to the top edge there.
                val gradientBrush =
                    if (topName) {
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.38f to Color.Transparent,
                        )
                    } else {
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.55f),
                        )
                    }
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(gradientBrush),
                )
                Row(
                    modifier =
                        Modifier
                            .align(if (topName) Alignment.TopStart else Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(start = startPad, end = horizPad, top = vertPad, bottom = vertPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val shownName =
                        if (card.isFolder || (cover != null && namesMode == CardNamesMode.ALL)) {
                            card.name
                        } else {
                            ""
                        }
                    Text(
                        text = shownName,
                        style = nameStyle,
                        color = Color.White,
                        maxLines = maxNameLines,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (shownCount != null) {
                        Spacer(Modifier.width(gap))
                        Surface(shape = RoundedCornerShape(100.dp), color = Color.White.copy(alpha = 0.25f)) {
                            Text(
                                text = shownCount,
                                style = pillStyle,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = pillHorizPad, vertical = pillVertPad),
                            )
                        }
                    }
                }
            }
            if (selectionMode) {
                val badgeScale = scale.coerceIn(0.65f, 1.15f)
                val badgePad = (8f * scale.coerceAtLeast(0.5f)).dp
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .size(44.dp)
                            .then(
                                if (onSelectionClick != null) {
                                    Modifier.clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                        onClick = onSelectionClick,
                                    )
                                } else {
                                    Modifier
                                },
                            ),
                ) {
                    SelectionBadge(
                        selected = selected,
                        indeterminate = indeterminate,
                        size = (24f * badgeScale).dp,
                        modifier = Modifier.align(Alignment.TopStart).padding(badgePad),
                    )
                }
            }
            if (dimmed) {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)))
            }
        }
    }
}

private fun selectionNameStartPad(scale: Float): Dp {
    val badgeScale = scale.coerceIn(0.65f, 1.15f)
    val badgePad = (8f * scale.coerceAtLeast(0.5f)).dp
    val badgeSize = (24f * badgeScale).dp
    return badgePad + badgeSize + (8f * scale).dp
}

@Composable
private fun SelectionBadge(
    selected: Boolean,
    indeterminate: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    if (selected || indeterminate) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(1.5.dp, Color.White),
            shadowElevation = 2.dp,
            modifier = modifier.size(size),
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (selected) {
                    Icon(
                        imageVector = check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(size * 0.67f),
                    )
                } else {
                    Box(
                        modifier =
                            Modifier
                                .size(width = size * 0.48f, height = (size * 0.11f).coerceAtLeast(2.dp))
                                .clip(RoundedCornerShape(100.dp))
                                .background(MaterialTheme.colorScheme.onPrimary),
                    )
                }
            }
        }
    } else {
        Box(
            modifier =
                modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.25f))
                    .border(2.dp, Color.White, CircleShape),
        )
    }
}

@Composable
private fun CoverImage(
    photo: Photo,
    photoFiles: PhotoFiles,
) {
    AsyncImage(
        model = photoFiles.file(photo.file),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
private fun FolderCollage(
    cards: List<FolderCardPreview>,
    photoFiles: PhotoFiles,
    fallbackColor: Long,
    showGeneratedNames: Boolean = true,
) {
    val shown = cards.take(4)
    if (shown.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().background(Color(fallbackColor)))
        return
    }
    val columns = if (shown.size == 1) 1 else 2
    val rows = if (shown.size <= 2) 1 else 2
    Column(
        modifier = Modifier.fillMaxSize().background(Color(fallbackColor)),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        repeat(rows) { r ->
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                repeat(columns) { c ->
                    val entry = shown.getOrNull(r * columns + c)
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when {
                            entry?.cover != null -> {
                                AsyncImage(
                                    model = photoFiles.file(entry.cover.file),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            entry != null -> {
                                GeneratedPreview(
                                    name = if (showGeneratedNames) entry.card.name else "",
                                    appearance = entry.card.appearance,
                                )
                            }
                            else -> {
                                Box(modifier = Modifier.fillMaxSize().background(Color(fallbackColor).copy(alpha = 0.35f)))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Preview for cards without a photo: brand color, configurable effect and the name. */
@Composable
fun GeneratedPreview(
    name: String,
    appearance: CardAppearance,
    modifier: Modifier = Modifier,
    topName: Boolean = false,
    selectionShift: Boolean = false,
) {
    val base = Color(appearance.color)
    val baseLum = base.luminance()
    val strength = appearance.effectStrength.coerceIn(10, 100) / 100f
    val customAccent = appearance.accentColor?.let(::Color)
    val autoGradientEnd = remember(appearance.color) { autoAccentColor(appearance.color) }
    val overlayColor = customAccent ?: if (baseLum > 0.6f) Color(0xFF1C1B1F) else Color.White

    val gradientEnd =
        if (appearance.style == CardStyle.GRADIENT) {
            lerp(base, customAccent ?: autoGradientEnd, 0.30f + 0.70f * strength)
        } else {
            base
        }
    val glowAlpha = if (customAccent != null) 0.20f + 0.55f * strength else 0.10f + 0.28f * strength
    val pillAlpha = if (customAccent != null) 0.25f + 0.65f * strength else 0.12f + 0.24f * strength
    val pillBg = overlayColor.copy(alpha = pillAlpha)

    val textColor =
        when (appearance.style) {
            CardStyle.PILL -> {
                if (name.isNotEmpty()) {
                    if (pillBg.compositeOver(base).luminance() > 0.55f) Color(0xFF1C1B1F) else Color.White
                } else {
                    if (baseLum > 0.55f) Color(0xFF1C1B1F) else Color.White
                }
            }
            CardStyle.GRADIENT -> {
                val avgLum = (baseLum + gradientEnd.luminance()) * 0.5f
                if (avgLum > 0.55f) Color(0xFF1C1B1F) else Color.White
            }
            CardStyle.GLOW -> {
                val centerLum = overlayColor.copy(alpha = glowAlpha).compositeOver(base).luminance()
                if (centerLum > 0.55f) Color(0xFF1C1B1F) else Color.White
            }
            else -> {
                if (baseLum > 0.55f) Color(0xFF1C1B1F) else Color.White
            }
        }

    BoxWithConstraints(modifier = modifier.fillMaxSize().background(base)) {
        val scale = sqrt((maxWidth.value / 360f).coerceAtLeast(0.05f))

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            when (appearance.style) {
                CardStyle.SOLID, CardStyle.PILL -> {}
                CardStyle.GRADIENT -> {
                    drawRect(
                        brush =
                            Brush.linearGradient(
                                colors = listOf(base, gradientEnd),
                                start = Offset.Zero,
                                end = Offset(w, h),
                            ),
                    )
                }
                CardStyle.GLOW -> {
                    drawRect(
                        brush =
                            Brush.radialGradient(
                                colors = listOf(overlayColor.copy(alpha = glowAlpha), Color.Transparent),
                                center = Offset(w * 0.5f, h * 0.5f),
                                radius = maxOf(w, h) * (0.40f + 0.25f * strength),
                            ),
                    )
                }
                CardStyle.RINGS -> {
                    val a = if (customAccent != null) 0.12f + 0.28f * strength else 0.06f + 0.16f * strength
                    val c = Offset(w * 0.88f, h * 0.22f)
                    drawCircle(color = overlayColor.copy(alpha = a), radius = w * 0.40f, center = c)
                    drawCircle(color = overlayColor.copy(alpha = (a * 1.15f).coerceAtMost(1f)), radius = w * 0.23f, center = c)
                    drawCircle(
                        color = overlayColor.copy(alpha = a * 0.75f),
                        radius = w * 0.20f,
                        center = Offset(w * 0.14f, h * 0.86f),
                    )
                }
                CardStyle.STRIPE -> {
                    val a = if (customAccent != null) 0.14f + 0.34f * strength else 0.07f + 0.18f * strength
                    val mainStripe =
                        Path().apply {
                            moveTo(w * 0.52f, 0f)
                            lineTo(w * 0.80f, 0f)
                            lineTo(w * 0.44f, h)
                            lineTo(w * 0.16f, h)
                            close()
                        }
                    val thinStripe =
                        Path().apply {
                            moveTo(w * 0.84f, 0f)
                            lineTo(w * 0.90f, 0f)
                            lineTo(w * 0.54f, h)
                            lineTo(w * 0.48f, h)
                            close()
                        }
                    drawPath(mainStripe, color = overlayColor.copy(alpha = a))
                    drawPath(thinStripe, color = overlayColor.copy(alpha = a * 0.65f))
                }
            }
        }

        val textStyle =
            if (topName) {
                MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (18f * scale).sp,
                    lineHeight = (22f * scale).sp,
                )
            } else {
                MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = (23f * scale).sp,
                    lineHeight = (28f * scale).sp,
                )
            }

        val horizPad = (12f * scale).dp
        val startPad = if (topName && selectionShift) selectionNameStartPad(scale) else horizPad

        if (appearance.style == CardStyle.PILL) {
            if (name.isNotEmpty()) {
                if (topName) {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.TopStart)
                                .padding(start = startPad, end = horizPad, top = (7f * scale).dp)
                                .clip(RoundedCornerShape(100.dp))
                                .background(pillBg)
                                .padding(horizontal = (14f * scale).dp, vertical = (4f * scale).dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = name,
                            style = textStyle,
                            color = textColor,
                            textAlign = TextAlign.Start,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    Box(
                        modifier =
                            Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = horizPad)
                                .clip(RoundedCornerShape(100.dp))
                                .background(pillBg)
                                .padding(horizontal = (18f * scale).dp, vertical = (7f * scale).dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = name,
                            style = textStyle,
                            color = textColor,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.Center)
                            .size(width = maxWidth * 0.44f, height = maxHeight * 0.22f)
                            .clip(RoundedCornerShape(100.dp))
                            .background(pillBg),
                )
            }
        } else if (name.isNotEmpty()) {
            if (topName) {
                Text(
                    text = name,
                    style = textStyle,
                    color = textColor,
                    textAlign = TextAlign.Start,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .padding(start = startPad, end = horizPad, top = (10f * scale).dp),
                )
            } else {
                Text(
                    text = name,
                    style = textStyle,
                    color = textColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = (16f * scale).dp),
                )
            }
        }
    }
}

private fun autoAccentColor(baseColor: Long): Color {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(baseColor.toInt(), hsv)
    if (hsv[2] < 0.14f) {
        // Near-black colors cannot be lightened by scaling value; shift toward cool slate.
        return Color(0xFF3A414E)
    }
    if (hsv[2] > 0.85f && hsv[1] < 0.25f) {
        return Color(0xFFD0D5DD)
    }
    hsv[0] = (hsv[0] + 28f) % 360f
    hsv[1] = (hsv[1] * 0.88f).coerceIn(0.15f, 1f)
    hsv[2] = if (hsv[2] > 0.65f) (hsv[2] * 0.78f) else (hsv[2] + 0.20f).coerceAtMost(1f)
    return Color(android.graphics.Color.HSVToColor(hsv))
}

/** Smaller tile used for code thumbnails and photo rows. */
@Composable
fun MiniTile(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = if (highlighted) 6.dp else 0.dp,
        border =
            if (selected || highlighted) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                null
            },
        modifier =
            modifier
                .aspectRatio(CARD_RATIO)
                .clip(CardShape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
    }
}
