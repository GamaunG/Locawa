package loyalty.card.wallet.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
    showName: Boolean = true,
    selectionMode: Boolean = false,
    selected: Boolean = false,
) {
    Surface(
        shape = CardShape,
        color = Color(card.color),
        tonalElevation = if (highlighted || selected) 6.dp else 1.dp,
        shadowElevation = if (highlighted || selected) 8.dp else 2.dp,
        border =
            if (highlighted || selected) {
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
                card.isFolder -> FolderCollage(folderCards, photoFiles, card.color)
                cover != null -> CoverImage(cover, photoFiles)
                // Photo-less cards always carry the name: it is the only identity
                // of the generated background, so the names toggle does not apply to them.
                else -> GeneratedPreview(card.name, card.color)
            }
            // Folder names and counts are always shown regardless of the showCardNames setting.
            if (card.isFolder || (showName && cover != null)) {
                val horizPad = (12f * scale).dp
                val vertPad = (10f * scale).dp
                val pillHorizPad = (9f * scale).dp
                val pillVertPad = (3.5f * scale).dp
                val gap = (8f * scale).dp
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
                            val horizPadPx = with(density) { horizPad.toPx() }
                            val pillHorizPadPx = with(density) { pillHorizPad.toPx() }
                            val gapPx = with(density) { gap.toPx() }
                            val rowWidthPx = (constraints.maxWidth - horizPadPx * 2f).roundToInt().coerceAtLeast(0)
                            val useCompact =
                                remember(card.name, countText, compact, nameStyle, pillStyle, rowWidthPx, pillHorizPadPx, gapPx) {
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
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis,
                                                    constraints = Constraints(maxWidth = availNameW),
                                                ).hasVisualOverflow
                                        }
                                    }
                                }
                            if (useCompact) compact else countText
                        }
                    }

                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.55f to Color.Transparent,
                                    1f to Color.Black.copy(alpha = 0.55f),
                                ),
                            ),
                )
                Row(
                    modifier =
                        Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = horizPad, vertical = vertPad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = card.name,
                        style = nameStyle,
                        color = Color.White,
                        maxLines = 2,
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
                SelectionBadge(
                    selected = selected,
                    size = (24f * badgeScale).dp,
                    modifier = Modifier.align(Alignment.TopStart).padding((8f * scale.coerceAtLeast(0.5f)).dp),
                )
            }
            if (dimmed) {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)))
            }
        }
    }
}

@Composable
private fun SelectionBadge(
    selected: Boolean,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    if (selected) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(1.5.dp, Color.White),
            shadowElevation = 2.dp,
            modifier = modifier.size(size),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(size * 0.67f),
                )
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
                                    name = entry.card.name,
                                    color = entry.card.color,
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

/** Preview for cards without a photo: brand color, soft highlight and the name. */
@Composable
fun GeneratedPreview(
    name: String,
    color: Long,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize().background(Color(color))) {
        val scale = sqrt((maxWidth.value / 360f).coerceAtLeast(0.05f))
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .size(maxWidth * 0.45f)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        ),
                    ),
        )
        if (name.isNotEmpty()) {
            Text(
                text = name,
                style =
                    MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = (23f * scale).sp,
                        lineHeight = (28f * scale).sp,
                    ),
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = (16f * scale).dp),
            )
        }
    }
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
