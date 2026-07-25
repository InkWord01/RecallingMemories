package com.recallingmemories.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object RecappIcons {
    val PenNib: ImageVector by lazy {
        ImageVector.Builder(
            name = "PenNib",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(20.24f, 2.24f)
                curveTo(1.96f, 2.24f, 2.24f, 1.96f, 2.24f, 20.24f)
                lineTo(2.24f, 21.76f)
                curveTo(2.24f, 22.04f, 2.44f, 22.24f, 2.72f, 22.24f)
                lineTo(4.24f, 22.24f)
                curveTo(4.52f, 22.24f, 4.72f, 22.04f, 4.72f, 21.76f)
                lineTo(4.72f, 14.08f)
                lineTo(10.4f, 19.76f)
                curveTo(10.76f, 20.12f, 11.32f, 20.12f, 11.68f, 19.76f)
                lineTo(21.76f, 9.68f)
                curveTo(22.12f, 9.32f, 22.12f, 8.76f, 21.76f, 8.4f)
                lineTo(15.92f, 2.56f)
                curveTo(15.56f, 2.2f, 15.0f, 2.2f, 14.64f, 2.56f)
                lineTo(4.72f, 12.48f)
                lineTo(4.72f, 4.72f)
                curveTo(4.72f, 4.44f, 4.52f, 4.24f, 4.24f, 4.24f)
                lineTo(2.72f, 4.24f)
                curveTo(2.44f, 4.24f, 2.24f, 4.44f, 2.24f, 4.72f)
                lineTo(2.24f, 20.24f)
            }
        }.build()
    }

    val Hourglass: ImageVector by lazy {
        ImageVector.Builder(
            name = "Hourglass",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(18.0f, 2.0f)
                lineTo(6.0f, 2.0f)
                curveTo(5.44f, 2.0f, 5.0f, 2.44f, 5.0f, 3.0f)
                lineTo(5.0f, 5.0f)
                curveTo(5.0f, 8.0f, 7.0f, 10.0f, 7.0f, 12.0f)
                curveTo(7.0f, 14.0f, 5.0f, 16.0f, 5.0f, 19.0f)
                lineTo(5.0f, 21.0f)
                curveTo(5.0f, 21.56f, 5.44f, 22.0f, 6.0f, 22.0f)
                lineTo(18.0f, 22.0f)
                curveTo(18.56f, 22.0f, 19.0f, 21.56f, 19.0f, 21.0f)
                lineTo(19.0f, 19.0f)
                curveTo(19.0f, 16.0f, 17.0f, 14.0f, 17.0f, 12.0f)
                curveTo(17.0f, 10.0f, 19.0f, 8.0f, 19.0f, 5.0f)
                lineTo(19.0f, 3.0f)
                curveTo(19.0f, 2.44f, 18.56f, 2.0f, 18.0f, 2.0f)
                close()
                moveTo(12.0f, 12.0f)
                curveTo(12.83f, 12.0f, 13.5f, 11.33f, 13.5f, 10.5f)
                curveTo(13.5f, 9.67f, 12.83f, 9.0f, 12.0f, 9.0f)
                curveTo(11.17f, 9.0f, 10.5f, 9.67f, 10.5f, 10.5f)
                curveTo(10.5f, 11.33f, 11.17f, 12.0f, 12.0f, 12.0f)
                close()
            }
        }.build()
    }

    val MapMarkerAlt: ImageVector by lazy {
        ImageVector.Builder(
            name = "MapMarkerAlt",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(12.0f, 2.0f)
                curveTo(8.13f, 2.0f, 5.0f, 5.13f, 5.0f, 9.0f)
                curveTo(5.0f, 14.25f, 12.0f, 22.0f, 12.0f, 22.0f)
                curveTo(12.0f, 22.0f, 19.0f, 14.25f, 19.0f, 9.0f)
                curveTo(19.0f, 5.13f, 15.87f, 2.0f, 12.0f, 2.0f)
                close()
                moveTo(12.0f, 11.5f)
                curveTo(10.62f, 11.5f, 9.5f, 10.38f, 9.5f, 9.0f)
                curveTo(9.5f, 7.62f, 10.62f, 6.5f, 12.0f, 6.5f)
                curveTo(13.38f, 6.5f, 14.5f, 7.62f, 14.5f, 9.0f)
                curveTo(14.5f, 10.38f, 13.38f, 11.5f, 12.0f, 11.5f)
                close()
            }
        }.build()
    }

    val User: ImageVector by lazy {
        ImageVector.Builder(
            name = "User",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                pathFillType = PathFillType.NonZero
            ) {
                moveTo(12.0f, 2.0f)
                curveTo(9.24f, 2.0f, 7.0f, 4.24f, 7.0f, 7.0f)
                curveTo(7.0f, 9.76f, 9.24f, 12.0f, 12.0f, 12.0f)
                curveTo(14.76f, 12.0f, 17.0f, 9.76f, 17.0f, 7.0f)
                curveTo(17.0f, 4.24f, 14.76f, 2.0f, 12.0f, 2.0f)
                close()
                moveTo(12.0f, 4.0f)
                curveTo(13.66f, 4.0f, 15.0f, 5.34f, 15.0f, 7.0f)
                curveTo(15.0f, 8.66f, 13.66f, 10.0f, 12.0f, 10.0f)
                curveTo(10.34f, 10.0f, 9.0f, 8.66f, 9.0f, 7.0f)
                curveTo(9.0f, 5.34f, 10.34f, 4.0f, 12.0f, 4.0f)
                close()
                moveTo(12.0f, 14.0f)
                curveTo(7.36f, 14.0f, 4.0f, 15.79f, 4.0f, 18.0f)
                lineTo(4.0f, 20.0f)
                lineTo(20.0f, 20.0f)
                lineTo(20.0f, 18.0f)
                curveTo(20.0f, 15.79f, 16.64f, 14.0f, 12.0f, 14.0f)
                close()
            }
        }.build()
    }
}
