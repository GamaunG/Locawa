package loyalty.card.wallet.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.stringResource
import loyalty.card.wallet.R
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

/** Material 3 Expressive FAB menu shared by the home and card screens. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AddFabMenu(
    tooltip: String,
    onAction: (AddAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    BackHandler(expanded) { expanded = false }

    FloatingActionButtonMenu(
        expanded = expanded,
        modifier = modifier,
        button = {
            TooltipBox(
                positionProvider =
                    TooltipDefaults.rememberTooltipPositionProvider(
                        if (expanded) TooltipAnchorPosition.Start else TooltipAnchorPosition.Above,
                    ),
                tooltip = { PlainTooltip { Text(tooltip) } },
                state = rememberTooltipState(),
            ) {
                ToggleFloatingActionButton(
                    checked = expanded,
                    onCheckedChange = { expanded = !expanded },
                ) {
                    Icon(
                        painter = rememberVectorPainter(add),
                        contentDescription = tooltip,
                        modifier =
                            Modifier
                                .animateIcon({ checkedProgress })
                                .graphicsLayer { rotationZ = 45f * checkedProgress },
                    )
                }
            }
        },
    ) {
        FloatingActionButtonMenuItem(
            onClick = {
                expanded = false
                onAction(AddAction.TAKE_PHOTO)
            },
            icon = { Icon(imageVector = photo_camera, contentDescription = null) },
            text = { Text(stringResource(R.string.add_take_photo)) },
        )
        FloatingActionButtonMenuItem(
            onClick = {
                expanded = false
                onAction(AddAction.PICK_FILE)
            },
            icon = { Icon(imageVector = image, contentDescription = null) },
            text = { Text(stringResource(R.string.add_pick_file)) },
        )
        FloatingActionButtonMenuItem(
            onClick = {
                expanded = false
                onAction(AddAction.GENERATE)
            },
            icon = { Icon(imageVector = qr_code_2, contentDescription = null) },
            text = { Text(stringResource(R.string.add_generate)) },
        )
    }
}
