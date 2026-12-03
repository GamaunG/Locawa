package loyalty.card.wallet.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Connected button group with a sliding selection indicator; [icons] replaces text labels with icon-only buttons. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppButtonGroup(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    icons: List<ImageVector>? = null,
) {
    val pad = if (height >= 56.dp) 6.dp else 4.dp

    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier =
                modifier
                    .height(height)
                    .fillMaxWidth(),
        ) {
            BoxWithConstraints(
                modifier =
                    Modifier
                        .padding(all = pad)
                        .fillMaxSize(),
            ) {
                val count = options.size.coerceAtLeast(1)
                val itemWidth = (maxWidth - pad * (count - 1)) / count

                if (options.isNotEmpty() && selected in options.indices) {
                    val animatedOffset by animateDpAsState(
                        targetValue = (itemWidth + pad) * selected,
                        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
                        label = "btnGroup_indicator_offset",
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier =
                            Modifier
                                .offset(x = animatedOffset)
                                .width(itemWidth)
                                .fillMaxHeight(),
                    ) {}
                }

                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.spacedBy(pad),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    options.forEachIndexed { i, label ->
                        val isSelected = i == selected
                        val animTextColor by animateColorAsState(
                            targetValue =
                                if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            animationSpec = tween(durationMillis = 150),
                            label = "btnGroup_text_$i",
                        )
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            onClick = { onSelect(i) },
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .fillMaxHeight(),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize(),
                            ) {
                                val icon = icons?.getOrNull(i)
                                if (icon != null) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = animTextColor,
                                        modifier = Modifier.size(20.dp),
                                    )
                                } else {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = animTextColor,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
