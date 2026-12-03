package loyalty.card.wallet.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import kotlinx.coroutines.delay
import loyalty.card.wallet.R
import loyalty.card.wallet.ui.components.AppDropdownMenu
import loyalty.card.wallet.ui.components.AppDropdownMenuItem
import loyalty.card.wallet.ui.icons.add
import loyalty.card.wallet.ui.icons.image
import loyalty.card.wallet.ui.icons.photo_camera
import loyalty.card.wallet.ui.icons.qr_code_2

/** Entries of the add menu shared by the home and card screens. */
enum class AddAction {
    TAKE_PHOTO,
    PICK_FILE,
    GENERATE,
}

/** Floating "+" button with a long-press tooltip that expands into the three add options. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AddFabMenu(
    tooltip: String,
    onAction: (AddAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var showTooltip by remember { mutableStateOf(false) }
    LaunchedEffect(showTooltip) {
        if (showTooltip) {
            delay(2500L)
            showTooltip = false
        }
    }
    Box(modifier = modifier) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            shadowElevation = 6.dp,
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .combinedClickable(
                        onClick = { expanded = true },
                        onLongClick = { showTooltip = true },
                        onLongClickLabel = tooltip,
                    ),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(imageVector = add, contentDescription = null, modifier = Modifier.size(24.dp))
            }
        }
        if (showTooltip) {
            Popup(alignment = Alignment.TopCenter, onDismissRequest = {
                showTooltip = false
            }, offset = IntOffset(0, -with(androidx.compose.ui.platform.LocalDensity.current) { 40.dp.roundToPx() })) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.inverseSurface, shadowElevation = 4.dp) {
                    Text(
                        text = tooltip,
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
        AppDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = DpOffset(0.dp, (-8).dp),
        ) {
            AppDropdownMenuItem(
                text = stringResource(R.string.add_take_photo),
                leadingIcon = photo_camera,
                onClick = {
                    expanded = false
                    onAction(AddAction.TAKE_PHOTO)
                },
            )
            AppDropdownMenuItem(
                text = stringResource(R.string.add_pick_file),
                leadingIcon = image,
                onClick = {
                    expanded = false
                    onAction(AddAction.PICK_FILE)
                },
            )
            AppDropdownMenuItem(
                text = stringResource(R.string.add_generate),
                leadingIcon = qr_code_2,
                onClick = {
                    expanded = false
                    onAction(AddAction.GENERATE)
                },
            )
        }
    }
}
