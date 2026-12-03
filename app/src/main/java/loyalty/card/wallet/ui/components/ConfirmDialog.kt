package loyalty.card.wallet.ui.components

import androidx.compose.runtime.Composable

/** Standard "are you sure" dialog with an error-colored confirm button. */
@Composable
fun ConfirmDestructiveDialog(
    visible: Boolean,
    title: String,
    message: String,
    confirmText: String,
    dismissText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (!visible) return
    AppDialog(
        onDismiss = onDismiss,
        title = title,
        message = message,
        confirm = DialogButton(text = confirmText, onClick = onConfirm, destructive = true),
        dismiss = DialogButton(text = dismissText),
    )
}
