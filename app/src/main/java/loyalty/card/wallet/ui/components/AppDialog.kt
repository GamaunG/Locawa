package loyalty.card.wallet.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Material 3 dialog — wider than the default [AlertDialog], pill-shaped buttons in a full-width row
 * (optional leading slot or [infoText] left, dismiss/confirm right), 28dp-corner container.
 * The middle body takes only the remaining height so action buttons are never clipped or pushed off
 * screen on small or landscape displays. When [dismissible] is false, system Back and tapping
 * outside do nothing (no [onDismiss]) — for operations that must finish.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDialog(
    onDismiss: () -> Unit,
    title: String,
    confirm: DialogButton? = null,
    dismiss: DialogButton? = null,
    message: String? = null,
    dismissible: Boolean = true,
    // containerColor: Color = MaterialTheme.colorScheme.surface,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    dismissOnClickOutside: Boolean = dismissible,
    onDismissRequest: () -> Unit = onDismiss,
    maxWidth: Dp = 560.dp,
    horizontalMargin: Dp = 24.dp,
    scrollable: Boolean = true,
    bottomLeading: (@Composable () -> Unit)? = null,
    infoText: String? = null,
    content: @Composable (() -> Unit)? = null,
) {
    val defaultColor = MaterialTheme.colorScheme.surfaceContainerHigh
    Dialog(
        onDismissRequest = onDismissRequest,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = dismissible,
                dismissOnClickOutside = dismissOnClickOutside,
            ),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            tonalElevation = if (containerColor == defaultColor) 6.dp else 0.dp,
            modifier =
                Modifier
                    .padding(horizontal = horizontalMargin, vertical = 16.dp)
                    .widthIn(max = maxWidth)
                    .fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (content != null) {
                    val bodyModifier =
                        Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .then(if (scrollable) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    Box(modifier = bodyModifier) {
                        content()
                    }
                } else if (message != null) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier =
                            Modifier
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                    )
                }
                if (confirm != null || dismiss != null || bottomLeading != null || infoText != null) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (bottomLeading != null || infoText != null) {
                            Box(
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                                contentAlignment = Alignment.CenterStart,
                            ) {
                                if (bottomLeading != null) {
                                    bottomLeading()
                                } else if (infoText != null) {
                                    Text(
                                        text = infoText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            Spacer(Modifier.weight(1f))
                        }
                        if (dismiss != null) {
                            PillButton(
                                text = dismiss.text,
                                onClick = {
                                    dismiss.onClick()
                                    if (dismiss.autoDismiss) onDismiss()
                                },
                                filled = false,
                                destructive = dismiss.destructive,
                                enabled = dismiss.enabled,
                            )
                            if (confirm != null) Spacer(Modifier.width(8.dp))
                        }
                        if (confirm != null) {
                            PillButton(
                                text = confirm.text,
                                onClick = {
                                    if (!confirm.busy && confirm.enabled) {
                                        confirm.onClick()
                                        if (confirm.autoDismiss) onDismiss()
                                    }
                                },
                                filled = true,
                                destructive = confirm.destructive,
                                busy = confirm.busy,
                                enabled = confirm.enabled,
                            )
                        }
                    }
                }
            }
        }
    }
}

data class DialogButton(
    val text: String,
    val onClick: () -> Unit = {},
    val destructive: Boolean = false,
    val autoDismiss: Boolean = true,
    /** Shows a leading spinner and swallows clicks until it flips back to false. */
    val busy: Boolean = false,
    /** Renders dimmed and swallows clicks. */
    val enabled: Boolean = true,
)

@Composable
private fun PillButton(
    text: String,
    onClick: () -> Unit,
    filled: Boolean,
    destructive: Boolean = false,
    busy: Boolean = false,
    enabled: Boolean = true,
) {
    val (baseContainer, baseContent) =
        when {
            filled && destructive -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
            filled -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.onPrimary
            destructive -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
        }
    val (containerColor, contentColor) =
        if (enabled) baseContainer to baseContent else baseContainer.copy(alpha = 0.45f) to baseContent.copy(alpha = 0.45f)
    val compact = LocalConfiguration.current.screenWidthDp < 360
    val horizPad = if (compact) 14.dp else 20.dp
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 0.dp) {
        Surface(
            shape = RoundedCornerShape(100.dp),
            color = containerColor,
            contentColor = contentColor,
            onClick = { if (enabled) onClick() },
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (busy) {
                    CircularProgressIndicator(
                        modifier = Modifier.padding(start = horizPad).size(16.dp),
                        strokeWidth = 2.dp,
                        // Explicit content color: the M3 default resolves to
                        // primary, which is invisible on a filled primary button.
                        color = contentColor,
                    )
                }
                Text(
                    text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = horizPad, vertical = 10.dp),
                )
            }
        }
    }
}
