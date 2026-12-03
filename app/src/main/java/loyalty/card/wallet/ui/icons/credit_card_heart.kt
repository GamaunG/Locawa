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
public val credit_card_heart: ImageVector
    get() {
        if (_credit_card_heart != null) {
            return _credit_card_heart!!
        }
        _credit_card_heart =
            ImageVector
                .Builder(
                    name = "credit_card_heart",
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
                        moveTo(4f, 18f)
                        quadTo(4f, 17.75f, 4f, 17.51f)
                        reflectiveQuadTo(4f, 17f)
                        quadTo(4f, 14.08f, 4f, 12.04f)
                        reflectiveQuadTo(4f, 10f)
                        reflectiveQuadToRelative(0f, 0.09f)
                        reflectiveQuadToRelative(0f, 0.24f)
                        verticalLineTo(6f)
                        verticalLineTo(18f)
                        close()
                        moveToRelative(13.9f, 2.5f)
                        lineTo(14.4f, 17f)
                        quadTo(14.08f, 16.68f, 13.94f, 16.3f)
                        reflectiveQuadTo(13.8f, 15.55f)
                        quadToRelative(0f, -0.8f, 0.57f, -1.42f)
                        reflectiveQuadTo(15.85f, 13.5f)
                        quadToRelative(0.7f, 0f, 1.1f, 0.32f)
                        reflectiveQuadTo(17.9f, 14.7f)
                        quadToRelative(0.5f, -0.5f, 0.91f, -0.85f)
                        quadTo(19.23f, 13.5f, 19.95f, 13.5f)
                        quadToRelative(0.92f, 0f, 1.49f, 0.64f)
                        quadTo(22f, 14.78f, 22f, 15.58f)
                        quadToRelative(0f, 0.38f, -0.15f, 0.75f)
                        reflectiveQuadTo(21.4f, 17f)
                        lineToRelative(-3.5f, 3.5f)
                        close()
                        moveTo(4f, 8f)
                        horizontalLineTo(20f)
                        verticalLineTo(6f)
                        horizontalLineTo(4f)
                        verticalLineTo(8f)
                        close()
                        moveToRelative(7.58f, 12f)
                        horizontalLineTo(4f)
                        quadTo(3.18f, 20f, 2.59f, 19.41f)
                        reflectiveQuadTo(2f, 18f)
                        verticalLineTo(6f)
                        quadTo(2f, 5.18f, 2.59f, 4.59f)
                        reflectiveQuadTo(4f, 4f)
                        horizontalLineTo(20f)
                        quadToRelative(0.83f, 0f, 1.41f, 0.59f)
                        quadTo(22f, 5.18f, 22f, 6f)
                        verticalLineToRelative(5.32f)
                        quadTo(21.13f, 10.7f, 20.09f, 10.35f)
                        reflectiveQuadTo(17.9f, 10f)
                        quadToRelative(-1.43f, 0f, -2.69f, 0.54f)
                        reflectiveQuadTo(13f, 12f)
                        horizontalLineTo(4f)
                        verticalLineToRelative(6f)
                        horizontalLineToRelative(6.98f)
                        quadToRelative(0.07f, 0.52f, 0.22f, 1.02f)
                        reflectiveQuadTo(11.58f, 20f)
                        close()
                    }
                }.build()
        return _credit_card_heart!!
    }

private var _credit_card_heart: ImageVector? = null
