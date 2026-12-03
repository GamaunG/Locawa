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
public val flip_to_front: ImageVector
    get() {
        if (_flip_to_front != null) {
            return _flip_to_front!!
        }
        _flip_to_front =
            ImageVector
                .Builder(
                    name = "flip_to_front",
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
                        moveTo(9f, 17f)
                        quadTo(8.18f, 17f, 7.59f, 16.41f)
                        reflectiveQuadTo(7f, 15f)
                        verticalLineTo(5f)
                        quadTo(7f, 4.17f, 7.59f, 3.59f)
                        reflectiveQuadTo(9f, 3f)
                        horizontalLineTo(19f)
                        quadToRelative(0.83f, 0f, 1.41f, 0.59f)
                        reflectiveQuadTo(21f, 5f)
                        verticalLineTo(15f)
                        quadToRelative(0f, 0.82f, -0.59f, 1.41f)
                        reflectiveQuadTo(19f, 17f)
                        horizontalLineTo(9f)
                        close()
                        moveTo(9f, 15f)
                        horizontalLineTo(19f)
                        verticalLineTo(5f)
                        horizontalLineTo(9f)
                        verticalLineTo(15f)
                        close()
                        moveTo(5f, 19f)
                        verticalLineToRelative(2f)
                        quadTo(4.18f, 21f, 3.59f, 20.41f)
                        reflectiveQuadTo(3f, 19f)
                        horizontalLineTo(5f)
                        close()
                        moveTo(3f, 17f)
                        verticalLineTo(15f)
                        horizontalLineTo(5f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(3f)
                        close()
                        moveTo(3f, 13f)
                        verticalLineTo(11f)
                        horizontalLineTo(5f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(3f)
                        close()
                        moveTo(3f, 9f)
                        verticalLineTo(7f)
                        horizontalLineTo(5f)
                        verticalLineTo(9f)
                        horizontalLineTo(3f)
                        close()
                        moveTo(7f, 21f)
                        verticalLineTo(19f)
                        horizontalLineTo(9f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(7f)
                        close()
                        moveToRelative(4f, 0f)
                        verticalLineTo(19f)
                        horizontalLineToRelative(2f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(11f)
                        close()
                        moveToRelative(4f, 0f)
                        verticalLineTo(19f)
                        horizontalLineToRelative(2f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(15f)
                        close()
                    }
                }.build()
        return _flip_to_front!!
    }

private var _flip_to_front: ImageVector? = null
