package loyalty.card.wallet.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

@Suppress("CheckReturnValue")
public val playlist_add_check: ImageVector
    get() {
        if (_playlist_add_check != null) {
            return _playlist_add_check!!
        }
        _playlist_add_check =
            ImageVector
                .Builder(
                    name = "playlist_add_check",
                    defaultWidth = 24.dp,
                    defaultHeight = 24.dp,
                    viewportWidth = 24f,
                    viewportHeight = 24f,
                ).apply {
                    path(
                        fill = SolidColor(Color.Black),
                        fillAlpha = 1f,
                        stroke = null,
                        strokeAlpha = 1f,
                        strokeLineWidth = 1f,
                        strokeLineCap = StrokeCap.Butt,
                        strokeLineJoin = StrokeJoin.Bevel,
                        strokeLineMiter = 1f,
                        pathFillType = PathFillType.Companion.NonZero,
                    ) {
                        moveTo(3f, 16f)
                        verticalLineToRelative(-2f)
                        horizontalLineToRelative(8f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(3f)
                        close()
                        moveToRelative(0f, -4f)
                        verticalLineToRelative(-2f)
                        horizontalLineToRelative(12f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(3f)
                        close()
                        moveToRelative(0f, -4f)
                        verticalLineToRelative(-2f)
                        horizontalLineToRelative(12f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(3f)
                        close()
                        moveToRelative(13.35f, 11f)
                        lineTo(12.8f, 15.45f)
                        lineToRelative(1.4f, -1.4f)
                        lineToRelative(2.15f, 2.1f)
                        lineToRelative(4.25f, -4.25f)
                        lineToRelative(1.4f, 1.45f)
                        lineToRelative(-5.65f, 5.65f)
                        close()
                    }
                }.build()
        return _playlist_add_check!!
    }

private var _playlist_add_check: ImageVector? = null
