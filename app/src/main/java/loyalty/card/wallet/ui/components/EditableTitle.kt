package loyalty.card.wallet.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import loyalty.card.wallet.R
import loyalty.card.wallet.ui.icons.check
import loyalty.card.wallet.ui.icons.edit

@Stable
class EditableTitleState(
    private val onCommit: (String) -> Unit,
) {
    var editing by mutableStateOf(false)
        private set
    var draft by mutableStateOf("")
        private set
    val focusRequester = FocusRequester()

    fun start(current: String) {
        draft = current
        editing = true
    }

    fun update(value: String) {
        draft = value
    }

    fun cancel() {
        editing = false
    }

    fun commit() {
        editing = false
        onCommit(draft)
    }
}

@Composable
fun rememberEditableTitleState(
    key: Any?,
    onCommit: (String) -> Unit,
): EditableTitleState {
    val currentOnCommit by rememberUpdatedState(onCommit)
    return remember(key) { EditableTitleState { currentOnCommit(it) } }
}

/**
 * Editable TopAppBar title shared by folder and card screens. Handles focus,
 * soft keyboard activation, and cancelling without saving on system Back.
 */
@Composable
fun EditableAppBarTitle(
    state: EditableTitleState,
    rawTitle: String,
    displayTitle: String,
    placeholder: String,
    showEditIcon: Boolean = true,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    BackHandler(enabled = state.editing) { state.cancel() }
    LaunchedEffect(state.editing) {
        if (state.editing) {
            state.focusRequester.requestFocus()
            keyboard?.show()
        }
    }
    if (state.editing) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppTextFieldDone(
                value = state.draft,
                onValueChange = state::update,
                onDone = state::commit,
                placeholder = placeholder,
                modifier = Modifier.weight(1f),
                inputModifier = Modifier.focusRequester(state.focusRequester),
            )
            IconButton(onClick = state::commit) {
                Icon(check, contentDescription = stringResource(R.string.done))
            }
        }
    } else {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { state.start(rawTitle) }
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = displayTitle,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (showEditIcon) {
                Icon(
                    imageVector = edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}
