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
public val rotate_right: ImageVector
    get() {
        if (_rotate_right != null) {
            return _rotate_right!!
        }
        _rotate_right =
            ImageVector
                .Builder(
                    name = "rotate_right",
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
                        moveTo(13.05f, 22f)
                        verticalLineTo(19.95f)
                        quadTo(13.9f, 19.83f, 14.71f, 19.5f)
                        reflectiveQuadToRelative(1.54f, -0.85f)
                        lineToRelative(1.4f, 1.45f)
                        quadToRelative(-1.05f, 0.8f, -2.2f, 1.29f)
                        reflectiveQuadTo(13.05f, 22f)
                        close()
                        moveToRelative(-2f, 0f)
                        quadTo(7.6f, 21.55f, 5.33f, 19.01f)
                        quadTo(3.05f, 16.48f, 3.05f, 13.05f)
                        quadToRelative(0f, -1.88f, 0.71f, -3.51f)
                        quadTo(4.48f, 7.9f, 5.69f, 6.69f)
                        quadTo(6.9f, 5.47f, 8.54f, 4.76f)
                        quadTo(10.18f, 4.05f, 12.05f, 4.05f)
                        horizontalLineTo(12.2f)
                        lineTo(10.65f, 2.5f)
                        lineToRelative(1.4f, -1.45f)
                        lineToRelative(4f, 4f)
                        lineToRelative(-4f, 4f)
                        lineToRelative(-1.4f, -1.4f)
                        lineToRelative(1.6f, -1.6f)
                        horizontalLineToRelative(-0.2f)
                        quadToRelative(-2.93f, 0f, -4.96f, 2.04f)
                        quadTo(5.05f, 10.13f, 5.05f, 13.05f)
                        quadToRelative(0f, 2.6f, 1.7f, 4.56f)
                        reflectiveQuadToRelative(4.3f, 2.34f)
                        verticalLineTo(22f)
                        close()
                        moveTo(19.1f, 18.65f)
                        lineToRelative(-1.45f, -1.4f)
                        quadToRelative(0.52f, -0.73f, 0.85f, -1.54f)
                        reflectiveQuadToRelative(0.45f, -1.66f)
                        horizontalLineTo(21f)
                        quadToRelative(-0.13f, 1.25f, -0.61f, 2.4f)
                        reflectiveQuadToRelative(-1.29f, 2.2f)
                        close()
                        moveTo(21f, 12.05f)
                        horizontalLineTo(18.95f)
                        quadTo(18.83f, 11.2f, 18.5f, 10.39f)
                        reflectiveQuadTo(17.65f, 8.85f)
                        lineTo(19.1f, 7.45f)
                        quadToRelative(0.8f, 0.97f, 1.27f, 2.15f)
                        quadToRelative(0.48f, 1.17f, 0.63f, 2.45f)
                        close()
                    }
                }.build()
        return _rotate_right!!
    }

private var _rotate_right: ImageVector? = null
