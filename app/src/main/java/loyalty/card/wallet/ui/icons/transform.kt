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
public val transform: ImageVector
    get() {
        if (_transform != null) {
            return _transform!!
        }
        _transform =
            ImageVector
                .Builder(
                    name = "transform",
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
                        moveTo(16f, 23f)
                        lineTo(12f, 19f)
                        lineToRelative(1.4f, -1.45f)
                        lineToRelative(1.6f, 1.6f)
                        verticalLineTo(17f)
                        horizontalLineTo(9f)
                        quadTo(8.18f, 17f, 7.59f, 16.41f)
                        reflectiveQuadTo(7f, 15f)
                        verticalLineTo(9f)
                        horizontalLineTo(2f)
                        verticalLineTo(7f)
                        horizontalLineTo(7f)
                        verticalLineTo(4.85f)
                        lineTo(5.4f, 6.45f)
                        lineTo(4f, 5f)
                        lineTo(8f, 1f)
                        lineToRelative(4f, 4f)
                        lineTo(10.6f, 6.45f)
                        lineTo(9f, 4.85f)
                        verticalLineTo(15f)
                        horizontalLineTo(22f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(17f)
                        verticalLineToRelative(2.15f)
                        lineToRelative(1.6f, -1.6f)
                        lineTo(20f, 19f)
                        lineToRelative(-4f, 4f)
                        close()
                        moveTo(15f, 13f)
                        verticalLineTo(9f)
                        horizontalLineTo(11f)
                        verticalLineTo(7f)
                        horizontalLineToRelative(4f)
                        quadToRelative(0.83f, 0f, 1.41f, 0.59f)
                        reflectiveQuadTo(17f, 9f)
                        verticalLineToRelative(4f)
                        horizontalLineTo(15f)
                        close()
                    }
                }.build()
        return _transform!!
    }

private var _transform: ImageVector? = null
