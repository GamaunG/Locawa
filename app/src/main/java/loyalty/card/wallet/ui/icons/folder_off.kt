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
public val folder_off: ImageVector
    get() {
        if (_folder_off != null) {
            return _folder_off!!
        }
        _folder_off =
            ImageVector
                .Builder(
                    name = "folder_off",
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
                        moveTo(21.78f, 18.95f)
                        lineTo(20f, 17.18f)
                        verticalLineTo(8f)
                        horizontalLineTo(10.85f)
                        lineToRelative(-2f, -2f)
                        lineToRelative(-2f, -2f)
                        horizontalLineTo(9.7f)
                        lineToRelative(2f, 2f)
                        horizontalLineTo(20f)
                        quadToRelative(0.83f, 0f, 1.41f, 0.59f)
                        quadTo(22f, 7.18f, 22f, 8f)
                        verticalLineTo(18f)
                        quadToRelative(0f, 0.27f, -0.05f, 0.51f)
                        reflectiveQuadToRelative(-0.18f, 0.44f)
                        close()
                        moveToRelative(-1.3f, 4.35f)
                        lineTo(17.18f, 20f)
                        horizontalLineTo(4f)
                        quadTo(3.18f, 20f, 2.59f, 19.41f)
                        reflectiveQuadTo(2f, 18f)
                        verticalLineTo(6f)
                        quadTo(2f, 5.18f, 2.59f, 4.59f)
                        reflectiveQuadTo(4f, 4f)
                        lineTo(6f, 6f)
                        horizontalLineTo(4f)
                        verticalLineTo(18f)
                        horizontalLineTo(15.18f)
                        lineTo(0.7f, 3.5f)
                        lineTo(2.1f, 2.1f)
                        lineTo(21.9f, 21.9f)
                        lineToRelative(-1.43f, 1.4f)
                        close()
                        moveTo(9.2f, 12f)
                        close()
                        moveToRelative(5.23f, -0.43f)
                        close()
                    }
                }.build()
        return _folder_off!!
    }

private var _folder_off: ImageVector? = null
