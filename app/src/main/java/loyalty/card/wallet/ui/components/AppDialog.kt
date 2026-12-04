package loyalty.card.wallet.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BasicAlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties

/**
 * Material 3 dialog with pill-shaped buttons in a full-width row (dismiss left, confirm right).
 * When [dismissible] is false, Back and outside taps do nothing — for operations that must finish.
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
    content: @Composable (() -> Unit)? = null,
) {
    val defaultColor = MaterialTheme.colorScheme.surfaceContainerHigh
    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties =
            DialogProperties(
                usePlatformDefaultWidth = false,
                dismissOnBackPress = dismissible,
                dismissOnClickOutside = dismissible,
            ),
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = containerColor,
            tonalElevation = if (containerColor == defaultColor) 6.dp else 0.dp,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .widthIn(max = 560.dp),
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
                )
                if (content != null) {
                    content()
                } else if (message != null) {
                    Text(
                        message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (confirm != null || dismiss != null) {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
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
                            Spacer(Modifier.width(8.dp))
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
                        modifier = Modifier.padding(start = 20.dp).size(16.dp),
                        strokeWidth = 2.dp,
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
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }
    }
}
