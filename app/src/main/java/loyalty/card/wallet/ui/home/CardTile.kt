package loyalty.card.wallet.ui.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.ui.icons.check

/** One entry in a folder's 2x2 collage preview; [cover] is null for photo-less cards. */
data class FolderCardPreview(
    val card: Card,
    val cover: Photo?,
)

/** Card-shaped tile: cover photo, generated preview or a folder collage, with a name overlay. */
@Composable
fun CardTile(
    card: Card,
    cover: Photo?,
    folderCards: List<FolderCardPreview>,
    photoFiles: PhotoFiles,
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    countText: String? = null,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    showName: Boolean = true,
    selectionMode: Boolean = false,
    selected: Boolean = false,
) {
    val shape = RoundedCornerShape(corner)
    Surface(
        shape = shape,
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
                .clip(shape)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                card.isFolder -> FolderCollage(folderCards, photoFiles, card.color)
                cover != null -> CoverImage(cover, photoFiles)
                // Photo-less cards always carry the name: it is the only identity
                // of the generated background, so the names toggle does not apply to them.
                else -> GeneratedPreview(card.name, card.color)
            }
            // Folder names and counts are always shown regardless of the showCardNames setting.
            if (card.isFolder || (showName && cover != null)) {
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
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = card.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (countText != null) {
                        Spacer(Modifier.width(8.dp))
                        Surface(shape = RoundedCornerShape(100.dp), color = Color.White.copy(alpha = 0.25f)) {
                            Text(
                                text = countText,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
            }
            if (selectionMode) {
                SelectionBadge(
                    selected = selected,
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp),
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
    modifier: Modifier = Modifier,
) {
    if (selected) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            border = BorderStroke(1.5.dp, Color.White),
            shadowElevation = 2.dp,
            modifier = modifier.size(24.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    } else {
        Box(
            modifier =
                modifier
                    .size(24.dp)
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
                                    compact = true,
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
    compact: Boolean = false,
) {
    Box(modifier = modifier.fillMaxSize().background(Color(color))) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .size(if (compact) 72.dp else 160.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        ),
                    ),
        )
        if (name.isNotEmpty()) {
            Text(
                text = name,
                style = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = if (compact) 1 else 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = if (compact) 6.dp else 16.dp),
            )
        }
    }
}

/** Smaller tile used for code thumbnails and photo rows. */
@Composable
fun MiniTile(
    modifier: Modifier = Modifier,
    corner: Dp = 10.dp,
    selected: Boolean = false,
    highlighted: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(corner),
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
                .clip(RoundedCornerShape(corner))
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Box(modifier = Modifier.fillMaxSize()) { content() }
    }
}
