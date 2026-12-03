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
public val filter_center_focus: ImageVector
    get() {
        if (_filter_center_focus != null) {
            return _filter_center_focus!!
        }
        _filter_center_focus =
            ImageVector
                .Builder(
                    name = "filter_center_focus",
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
                        moveTo(9.88f, 14.13f)
                        quadTo(9f, 13.25f, 9f, 12f)
                        reflectiveQuadTo(9.88f, 9.88f)
                        reflectiveQuadTo(12f, 9f)
                        reflectiveQuadToRelative(2.13f, 0.88f)
                        reflectiveQuadTo(15f, 12f)
                        reflectiveQuadToRelative(-0.88f, 2.13f)
                        reflectiveQuadTo(12f, 15f)
                        reflectiveQuadTo(9.88f, 14.13f)
                        close()
                        moveToRelative(2.84f, -1.41f)
                        quadTo(13f, 12.43f, 13f, 12f)
                        reflectiveQuadTo(12.71f, 11.29f)
                        reflectiveQuadTo(12f, 11f)
                        reflectiveQuadToRelative(-0.71f, 0.29f)
                        reflectiveQuadTo(11f, 12f)
                        reflectiveQuadToRelative(0.29f, 0.71f)
                        reflectiveQuadTo(12f, 13f)
                        reflectiveQuadToRelative(0.71f, -0.29f)
                        close()
                        moveTo(5f, 21f)
                        quadTo(4.18f, 21f, 3.59f, 20.41f)
                        reflectiveQuadTo(3f, 19f)
                        verticalLineTo(15f)
                        horizontalLineTo(5f)
                        verticalLineToRelative(4f)
                        horizontalLineTo(9f)
                        verticalLineToRelative(2f)
                        horizontalLineTo(5f)
                        close()
                        moveToRelative(10f, 0f)
                        verticalLineTo(19f)
                        horizontalLineToRelative(4f)
                        verticalLineTo(15f)
                        horizontalLineToRelative(2f)
                        verticalLineToRelative(4f)
                        quadToRelative(0f, 0.82f, -0.59f, 1.41f)
                        reflectiveQuadTo(19f, 21f)
                        horizontalLineTo(15f)
                        close()
                        moveTo(3f, 9f)
                        verticalLineTo(5f)
                        quadTo(3f, 4.17f, 3.59f, 3.59f)
                        reflectiveQuadTo(5f, 3f)
                        horizontalLineTo(9f)
                        verticalLineTo(5f)
                        horizontalLineTo(5f)
                        verticalLineTo(9f)
                        horizontalLineTo(3f)
                        close()
                        moveTo(19f, 9f)
                        verticalLineTo(5f)
                        horizontalLineTo(15f)
                        verticalLineTo(3f)
                        horizontalLineToRelative(4f)
                        quadToRelative(0.83f, 0f, 1.41f, 0.59f)
                        reflectiveQuadTo(21f, 5f)
                        verticalLineTo(9f)
                        horizontalLineTo(19f)
                        close()
                    }
                }.build()
        return _filter_center_focus!!
    }

private var _filter_center_focus: ImageVector? = null
