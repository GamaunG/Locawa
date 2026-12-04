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
public val rotate_left: ImageVector
    get() {
        if (_rotate_left != null) {
            return _rotate_left!!
        }
        _rotate_left =
            ImageVector
                .Builder(
                    name = "rotate_left",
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
                        moveTo(10.95f, 22f)
                        verticalLineTo(19.95f)
                        quadTo(10.1f, 19.83f, 9.29f, 19.5f)
                        reflectiveQuadToRelative(-1.54f, -0.85f)
                        lineToRelative(-1.4f, 1.45f)
                        quadToRelative(1.05f, 0.8f, 2.2f, 1.29f)
                        reflectiveQuadTo(10.95f, 22f)
                        close()
                        moveToRelative(2f, 0f)
                        quadTo(16.4f, 21.55f, 18.67f, 19.01f)
                        quadTo(20.95f, 16.48f, 20.95f, 13.05f)
                        quadToRelative(0f, -1.88f, -0.71f, -3.51f)
                        quadTo(19.52f, 7.9f, 18.31f, 6.69f)
                        quadTo(17.1f, 5.47f, 15.46f, 4.76f)
                        quadTo(13.82f, 4.05f, 11.95f, 4.05f)
                        horizontalLineTo(11.8f)
                        lineTo(13.35f, 2.5f)
                        lineToRelative(-1.4f, -1.45f)
                        lineToRelative(-4f, 4f)
                        lineToRelative(4f, 4f)
                        lineToRelative(1.4f, -1.4f)
                        lineToRelative(-1.6f, -1.6f)
                        horizontalLineToRelative(0.2f)
                        quadToRelative(2.93f, 0f, 4.96f, 2.04f)
                        quadTo(18.95f, 10.13f, 18.95f, 13.05f)
                        quadToRelative(0f, 2.6f, -1.7f, 4.56f)
                        reflectiveQuadToRelative(-4.3f, 2.34f)
                        verticalLineTo(22f)
                        close()
                        moveTo(4.9f, 18.65f)
                        lineToRelative(1.45f, -1.4f)
                        quadToRelative(-0.52f, -0.73f, -0.85f, -1.54f)
                        reflectiveQuadToRelative(-0.45f, -1.66f)
                        horizontalLineTo(3f)
                        quadToRelative(0.13f, 1.25f, 0.61f, 2.4f)
                        reflectiveQuadToRelative(1.29f, 2.2f)
                        close()
                        moveTo(3f, 12.05f)
                        horizontalLineTo(5.05f)
                        quadTo(5.17f, 11.2f, 5.5f, 10.39f)
                        reflectiveQuadTo(6.35f, 8.85f)
                        lineTo(4.9f, 7.45f)
                        quadToRelative(-0.8f, 0.97f, -1.27f, 2.15f)
                        quadToRelative(-0.48f, 1.17f, -0.63f, 2.45f)
                        close()
                    }
                }.build()
        return _rotate_left!!
    }

private var _rotate_left: ImageVector? = null
