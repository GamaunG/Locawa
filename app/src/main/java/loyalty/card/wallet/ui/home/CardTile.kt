package loyalty.card.wallet.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.Card
import loyalty.card.wallet.data.Photo
import loyalty.card.wallet.data.PhotoFiles
import loyalty.card.wallet.ui.icons.credit_card_heart

/** Card-shaped tile: cover photo, generated preview or a folder collage, with a name overlay. */
@Composable
fun CardTile(
    card: Card,
    cover: Photo?,
    folderCovers: List<Photo?>,
    photoFiles: PhotoFiles,
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    countText: String? = null,
    onClick: (() -> Unit)? = null,
    highlighted: Boolean = false,
    dimmed: Boolean = false,
    compactOverlay: Boolean = false,
) {
    val shape = RoundedCornerShape(corner)
    Surface(
        shape = shape,
        color = Color(card.color),
        tonalElevation = if (highlighted) 6.dp else 1.dp,
        shadowElevation = if (highlighted) 8.dp else 2.dp,
        border =
            if (highlighted) {
                androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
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
                card.isFolder -> FolderCollage(folderCovers, photoFiles, card.color)
                cover != null -> CoverImage(cover, photoFiles)
                else -> GeneratedPreview(card.name, card.color)
            }
            if (!compactOverlay) {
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
                    modifier = Modifier.align(Alignment.BottomStart).padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = card.name.ifEmpty { "" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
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
            if (dimmed) {
                Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface.copy(alpha = 0.55f)))
            }
        }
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
    covers: List<Photo?>,
    photoFiles: PhotoFiles,
    fallbackColor: Long,
) {
    val shown = covers.take(4).ifEmpty { listOf(null) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = if (shown.size == 1) 1 else 2
        val rows = if (shown.size <= 2) 1 else 2
        Column(modifier = Modifier.fillMaxSize()) {
            repeat(rows) { r ->
                Row(modifier = Modifier.weight(1f)) {
                    repeat(columns) { c ->
                        val index = r * columns + c
                        val photo = shown.getOrNull(index)
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (photo != null) {
                                AsyncImage(
                                    model = photoFiles.file(photo.file),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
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
    Box(modifier = modifier.fillMaxSize().background(Color(color))) {
        Box(
            modifier =
                Modifier
                    .align(Alignment.TopEnd)
                    .size(width = 160.dp, height = 160.dp)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        ),
                    ),
        )
        Icon(
            imageVector = credit_card_heart,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.35f),
            modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(28.dp),
        )
        Text(
            text = name,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
        )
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
                androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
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
