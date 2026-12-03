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
public val crop: ImageVector
    get() {
        if (_crop != null) {
            return _crop!!
        }
        _crop =
            ImageVector
                .Builder(
                    name = "crop",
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
                        moveTo(17f, 23f)
                        verticalLineTo(19f)
                        horizontalLineTo(7f)
                        quadTo(6.18f, 19f, 5.59f, 18.41f)
                        reflectiveQuadTo(5f, 17f)
                        verticalLineTo(7f)
                        horizontalLineTo(1f)
                        verticalLineTo(5f)
                        horizontalLineTo(5f)
                        verticalLineTo(1f)
                        horizontalLineTo(7f)
                        verticalLineTo(17f)
                        horizontalLineTo(23f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(19f)
                        verticalLineToRelative(4f)
                        horizontalLineTo(17f)
                        close()
                        moveToRelative(0f, -8f)
                        verticalLineTo(7f)
                        horizontalLineTo(9f)
                        verticalLineTo(5f)
                        horizontalLineToRelative(8f)
                        quadToRelative(0.82f, 0f, 1.41f, 0.59f)
                        quadTo(19f, 6.18f, 19f, 7f)
                        verticalLineToRelative(8f)
                        horizontalLineTo(17f)
                        close()
                    }
                }.build()
        return _crop!!
    }

private var _crop: ImageVector? = null
