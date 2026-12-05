package loyalty.card.wallet.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import loyalty.card.wallet.R
import loyalty.card.wallet.data.CARD_RATIO
import loyalty.card.wallet.data.CardAppearance
import loyalty.card.wallet.data.CardStyle
import loyalty.card.wallet.ui.home.CardShape
import loyalty.card.wallet.ui.home.GeneratedPreview
import loyalty.card.wallet.ui.icons.blur_on
import loyalty.card.wallet.ui.icons.refresh

/** Controls for editing a photoless card's color, background style, accent color, and effect intensity. */
@Composable
fun CardAppearancePicker(
    appearance: CardAppearance,
    onChange: (CardAppearance) -> Unit,
    previewName: String,
    customColorTitle: String,
    confirmText: String,
    cancelText: String,
    showLargePreview: Boolean = false,
) {
    val sampleName = previewName.ifBlank { stringResource(R.string.card_title) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (showLargePreview) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = CardShape,
                    shadowElevation = 2.dp,
                    modifier = Modifier.width(220.dp).aspectRatio(CARD_RATIO),
                ) {
                    GeneratedPreview(
                        name = previewName,
                        appearance = appearance,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Text(
            text = stringResource(R.string.generate_color_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ColorSwatchPicker(
            selected = appearance.color,
            onSelect = { onChange(appearance.copy(color = it)) },
            customTitle = customColorTitle,
            confirmText = confirmText,
            cancelText = cancelText,
        )

        Text(
            text = stringResource(R.string.card_style_label),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 2.dp),
        ) {
            items(CardStyle.entries) { style ->
                val selected = appearance.style == style
                val previewAppearance = appearance.copy(style = style)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier =
                        Modifier
                            .width(80.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onChange(appearance.copy(style = style)) }
                            .padding(vertical = 2.dp),
                ) {
                    Surface(
                        shape = CardShape,
                        border =
                            if (selected) {
                                BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                            } else {
                                null
                            },
                        shadowElevation = if (selected) 4.dp else 1.dp,
                        modifier = Modifier.width(76.dp).aspectRatio(CARD_RATIO),
                    ) {
                        GeneratedPreview(
                            name = if (style == CardStyle.PILL) sampleName else "",
                            appearance = previewAppearance,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(cardStyleLabel(style)),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        if (appearance.style != CardStyle.SOLID) {
            Text(
                text = stringResource(R.string.card_effect_color_label),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val isAuto = appearance.accentColor == null
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color =
                        if (isAuto) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHighest
                        },
                    border = if (isAuto) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    onClick = { onChange(appearance.copy(accentColor = null)) },
                    modifier = Modifier.height(40.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = refresh,
                            contentDescription = null,
                            tint =
                                if (isAuto) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.card_effect_color_auto),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color =
                                if (isAuto) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                        )
                    }
                }
                ColorSwatchPicker(
                    selected = appearance.accentColor ?: appearance.color,
                    hasSelection = appearance.accentColor != null,
                    onSelect = { onChange(appearance.copy(accentColor = it)) },
                    onDeselect = { onChange(appearance.copy(accentColor = null)) },
                    customTitle = stringResource(R.string.card_effect_color_label),
                    confirmText = confirmText,
                    cancelText = cancelText,
                )
            }
            SettingSliderRow(
                title = stringResource(R.string.card_effect_strength),
                value = appearance.effectStrength,
                range = 10f..100f,
                valueLabel = { "$it%" },
                icon = blur_on,
                onValueChange = { v -> onChange(appearance.copy(effectStrength = v)) },
            )
        }
    }
}

private fun cardStyleLabel(style: CardStyle): Int =
    when (style) {
        CardStyle.SOLID -> R.string.card_style_solid
        CardStyle.GRADIENT -> R.string.card_style_gradient
        CardStyle.GLOW -> R.string.card_style_glow
        CardStyle.PILL -> R.string.card_style_pill
        CardStyle.RINGS -> R.string.card_style_rings
        CardStyle.STRIPE -> R.string.card_style_stripe
    }
