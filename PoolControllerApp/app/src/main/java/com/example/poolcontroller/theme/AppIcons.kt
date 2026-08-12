package com.example.poolcontroller.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object AppIcons {
    val Flame: ImageVector by lazy {
        ImageVector.Builder(
            name = "Flame",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(13.5f, 0.67f)
                curveToRelative(-0.96f, 2.5f, -3.67f, 5.5f, -5.5f, 8f)
                curveTo(5.83f, 11.58f, 5f, 13.56f, 5f, 16f)
                curveToRelative(0f, 3.87f, 3.13f, 7f, 7f, 7f)
                curveToRelative(3.87f, 0f, 7f, -3.13f, 7f, -7f)
                curveToRelative(0f, -3.88f, -2.57f, -7.06f, -5.5f, -15.33f)
                close()
                moveTo(12f, 21f)
                curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
                curveToRelative(0f, -1.82f, 0.85f, -3.59f, 2.22f, -5.46f)
                curveToRelative(1.23f, -1.68f, 2.44f, -3.17f, 2.78f, -3.61f)
                curveToRelative(0.34f, 0.44f, 1.55f, 1.93f, 2.78f, 3.61f)
                curveTo(16.15f, 12.41f, 17f, 14.18f, 17f, 16f)
                curveToRelative(0f, 2.76f, -2.24f, 5f, -5f, 5f)
                close()
                moveTo(12f, 13.5f)
                curveToRelative(-1.38f, 0f, -2.5f, 1.12f, -2.5f, 2.5f)
                curveToRelative(0f, 1.38f, 1.12f, 2.5f, 2.5f, 2.5f)
                curveToRelative(1.38f, 0f, 2.5f, -1.12f, 2.5f, -2.5f)
                curveToRelative(0f, -1.38f, -1.12f, -2.5f, -2.5f, -2.5f)
                close()
            }
        }.build()
    }

    val Spillway: ImageVector by lazy {
        ImageVector.Builder(
            name = "Spillway",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                curveToRelative(-0.8f, 2.2f, -2.8f, 4.5f, -4.2f, 6.5f)
                curveTo(6.3f, 10.6f, 5.5f, 12.2f, 5.5f, 14f)
                curveToRelative(0f, 3.6f, 2.9f, 6.5f, 6.5f, 6.5f)
                curveToRelative(3.6f, 0f, 6.5f, -2.9f, 6.5f, -6.5f)
                curveToRelative(0f, -3.2f, -2.2f, -6f, -4.5f, -12f)
                close()
                moveTo(3f, 20f)
                curveToRelative(1.5f, -1f, 3.5f, -1f, 5f, 0f)
                curveToRelative(1.5f, 1f, 3.5f, 1f, 5f, 0f)
                curveToRelative(1.5f, -1f, 3.5f, -1f, 5f, 0f)
                curveToRelative(1.5f, 1f, 3.5f, 1f, 5f, 0f)
                verticalLineToRelative(2f)
                curveToRelative(-1.5f, -1f, -3.5f, -1f, -5f, 0f)
                curveToRelative(-1.5f, 1f, -3.5f, 1f, -5f, 0f)
                curveToRelative(-1.5f, -1f, -3.5f, -1f, -5f, 0f)
                curveToRelative(-1.5f, 1f, -3.5f, 1f, -5f, 0f)
                close()
            }
        }.build()
    }

    val Lightbulb: ImageVector by lazy {
        ImageVector.Builder(
            name = "Lightbulb",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(9f, 21f)
                horizontalLineToRelative(6f)
                verticalLineToRelative(-2f)
                horizontalLineTo(9f)
                verticalLineToRelative(2f)
                close()
                moveTo(12f, 2f)
                curveTo(7.86f, 2f, 4.5f, 5.36f, 4.5f, 9.5f)
                curveToRelative(0f, 2.6f, 1.31f, 4.88f, 3.3f, 6.22f)
                verticalLineTo(17f)
                curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
                horizontalLineToRelative(6f)
                curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
                verticalLineToRelative(-1.28f)
                curveToRelative(1.99f, -1.34f, 3.3f, -3.62f, 3.3f, -6.22f)
                curveTo(19.5f, 5.36f, 16.14f, 2f, 12f, 2f)
                close()
                moveTo(14f, 15.5f)
                horizontalLineToRelative(-4f)
                verticalLineTo(14f)
                horizontalLineToRelative(4f)
                verticalLineToRelative(1.5f)
                close()
                moveTo(14.7f, 12.72f)
                lineTo(14f, 13.19f)
                verticalLineTo(10f)
                horizontalLineTo(10f)
                verticalLineToRelative(3.19f)
                lineToRelative(-0.7f, -0.47f)
                curveTo(7.81f, 11.71f, 6.5f, 9.94f, 6.5f, 8f)
                curveTo(6.5f, 4.97f, 8.97f, 2.5f, 12f, 2.5f)
                curveToRelative(3.03f, 0f, 5.5f, 2.47f, 5.5f, 5.5f)
                curveToRelative(0f, 1.94f, -1.31f, 3.71f, -2.8f, 4.72f)
                close()
            }
        }.build()
    }

    val WaterDrop: ImageVector by lazy {
        ImageVector.Builder(
            name = "WaterDrop",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2.02f)
                curveToRelative(-5.51f, 8.21f, -8f, 11.56f, -8f, 14.48f)
                curveToRelative(0f, 4.42f, 3.58f, 8f, 8f, 8f)
                curveToRelative(4.42f, 0f, 8f, -3.58f, 8f, -8f)
                curveToRelative(0f, -2.92f, -2.49f, -6.27f, -8f, -14.48f)
                close()
                moveTo(12f, 22.5f)
                curveToRelative(-3.31f, 0f, -6f, -2.69f, -6f, -6f)
                curveToRelative(0f, -2.04f, 1.83f, -4.84f, 6f, -11.08f)
                curveToRelative(4.17f, 6.24f, 6f, 9.04f, 6f, 11.08f)
                curveToRelative(0f, 3.31f, -2.69f, 6f, -6f, 6f)
                close()
                moveTo(10.5f, 14f)
                curveToRelative(0f, 1.38f, 1.12f, 2.5f, 2.5f, 2.5f)
                curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f)
                curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
                curveToRelative(-2.48f, 0f, -4.5f, -2.02f, -4.5f, -4.5f)
                curveToRelative(0f, -0.55f, 0.45f, -1f, 1f, -1f)
                curveToRelative(0.55f, 0f, 1f, 0.45f, 1f, 1f)
                close()
            }
        }.build()
    }

    val NorthGusher: ImageVector by lazy {
        ImageVector.Builder(
            name = "NorthGusher",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                lineTo(6.5f, 7.5f)
                horizontalLineToRelative(4f)
                verticalLineTo(14f)
                horizontalLineToRelative(3f)
                verticalLineTo(7.5f)
                horizontalLineToRelative(4f)
                lineTo(12f, 2f)
                close()
                moveTo(4f, 17f)
                curveToRelative(2f, -1f, 4f, -1f, 6f, 0f)
                curveToRelative(2f, 1f, 4f, 1f, 6f, 0f)
                curveToRelative(2f, -1f, 4f, -1f, 6f, 0f)
                verticalLineToRelative(2f)
                curveToRelative(-2f, -1f, -4f, -1f, -6f, 0f)
                curveToRelative(-2f, 1f, -4f, 1f, -6f, 0f)
                curveToRelative(-2f, -1f, -4f, -1f, -6f, 0f)
                close()
                moveTo(6f, 21f)
                curveToRelative(2f, -0.8f, 4f, -0.8f, 6f, 0f)
                curveToRelative(2f, 0.8f, 4f, 0.8f, 6f, 0f)
                verticalLineToRelative(1.5f)
                curveToRelative(-2f, -0.8f, -4f, -0.8f, -6f, 0f)
                curveToRelative(-2f, 0.8f, -4f, 0.8f, -6f, 0f)
                close()
            }
        }.build()
    }

    val SouthGusher: ImageVector by lazy {
        ImageVector.Builder(
            name = "SouthGusher",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 16f)
                lineTo(17.5f, 10.5f)
                horizontalLineToRelative(-4f)
                verticalLineTo(4f)
                horizontalLineToRelative(-3f)
                verticalLineToRelative(6.5f)
                horizontalLineToRelative(-4f)
                lineTo(12f, 16f)
                close()
                moveTo(4f, 18f)
                curveToRelative(2f, -1f, 4f, -1f, 6f, 0f)
                curveToRelative(2f, 1f, 4f, 1f, 6f, 0f)
                curveToRelative(2f, -1f, 4f, -1f, 6f, 0f)
                verticalLineToRelative(2f)
                curveToRelative(-2f, -1f, -4f, -1f, -6f, 0f)
                curveToRelative(-2f, 1f, -4f, 1f, -6f, 0f)
                curveToRelative(-2f, -1f, -4f, -1f, -6f, 0f)
                close()
            }
        }.build()
    }

    val Play: ImageVector by lazy {
        ImageVector.Builder(
            name = "Play",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(8f, 5f)
                verticalLineToRelative(14f)
                lineToRelative(11f, -7f)
                close()
            }
        }.build()
    }

    val Pause: ImageVector by lazy {
        ImageVector.Builder(
            name = "Pause",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 19f)
                horizontalLineToRelative(4f)
                verticalLineTo(5f)
                horizontalLineTo(6f)
                verticalLineToRelative(14f)
                close()
                moveTo(14f, 5f)
                verticalLineToRelative(14f)
                horizontalLineToRelative(4f)
                verticalLineTo(5f)
                horizontalLineToRelative(-4f)
                close()
            }
        }.build()
    }

    val Stop: ImageVector by lazy {
        ImageVector.Builder(
            name = "Stop",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 6f)
                horizontalLineToRelative(12f)
                verticalLineToRelative(12f)
                horizontalLineTo(6f)
                close()
            }
        }.build()
    }

    val SkipNext: ImageVector by lazy {
        ImageVector.Builder(
            name = "SkipNext",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 18f)
                lineToRelative(8.5f, -6f)
                lineTo(6f, 6f)
                verticalLineToRelative(12f)
                close()
                moveTo(16f, 6f)
                verticalLineToRelative(12f)
                horizontalLineToRelative(2f)
                verticalLineTo(6f)
                horizontalLineToRelative(-2f)
                close()
            }
        }.build()
    }

    val SkipPrev: ImageVector by lazy {
        ImageVector.Builder(
            name = "SkipPrev",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(6f, 6f)
                horizontalLineToRelative(2f)
                verticalLineToRelative(12f)
                horizontalLineTo(6f)
                close()
                moveTo(9.5f, 12f)
                lineTo(18f, 18f)
                verticalLineTo(6f)
                lineTo(9.5f, 12f)
                close()
            }
        }.build()
    }

    val Repeat: ImageVector by lazy {
        ImageVector.Builder(
            name = "Repeat",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(7f, 7f)
                horizontalLineToRelative(10f)
                verticalLineTo(3f)
                lineToRelative(5f, 5f)
                lineToRelative(-5f, 5f)
                verticalLineTo(9f)
                horizontalLineTo(7f)
                verticalLineToRelative(6f)
                horizontalLineTo(5f)
                verticalLineTo(9f)
                curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f)
                close()
                moveTo(17f, 17f)
                horizontalLineTo(7f)
                verticalLineToRelative(4f)
                lineToRelative(-5f, -5f)
                lineToRelative(5f, -5f)
                verticalLineToRelative(4f)
                horizontalLineToRelative(10f)
                verticalLineToRelative(-6f)
                horizontalLineToRelative(2f)
                verticalLineToRelative(6f)
                curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
                close()
            }
        }.build()
    }

    val Sparkles: ImageVector by lazy {
        ImageVector.Builder(
            name = "Sparkles",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 2f)
                lineToRelative(2.4f, 5.6f)
                lineTo(20f, 10f)
                lineToRelative(-5.6f, 2.4f)
                lineTo(12f, 18f)
                lineToRelative(-2.4f, -5.6f)
                lineTo(4f, 10f)
                lineToRelative(5.6f, -2.4f)
                close()
                moveTo(19f, 16f)
                lineToRelative(1.2f, 2.8f)
                lineTo(23f, 20f)
                lineToRelative(-2.8f, 1.2f)
                lineTo(19f, 24f)
                lineToRelative(-1.2f, -2.8f)
                lineTo(15f, 20f)
                lineToRelative(2.8f, -1.2f)
                close()
            }
        }.build()
    }

    val Power: ImageVector by lazy {
        ImageVector.Builder(
            name = "Power",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(13f, 3f)
                horizontalLineToRelative(-2f)
                verticalLineToRelative(10f)
                horizontalLineToRelative(2f)
                close()
                moveTo(17.83f, 5.17f)
                lineToRelative(-1.42f, 1.42f)
                curveTo(17.99f, 7.86f, 19f, 9.81f, 19f, 12f)
                curveToRelative(0f, 3.87f, -3.13f, 7f, -7f, 7f)
                curveToRelative(-3.87f, 0f, -7f, -3.13f, -7f, -7f)
                curveToRelative(0f, -2.19f, 1.01f, -4.14f, 2.58f, -5.42f)
                lineTo(6.17f, 5.17f)
                curveTo(4.23f, 6.82f, 3f, 9.26f, 3f, 12f)
                curveToRelative(0f, 4.97f, 4.03f, 9f, 9f, 9f)
                curveToRelative(4.97f, 0f, 9f, -4.03f, 9f, -9f)
                curveToRelative(0f, -2.74f, -1.23f, -5.18f, -3.17f, -6.83f)
                close()
            }
        }.build()
    }

    val Bluetooth: ImageVector by lazy {
        ImageVector.Builder(
            name = "Bluetooth",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(fill = SolidColor(Color.White)) {
                moveTo(17.71f, 7.71f)
                lineTo(12f, 2f)
                horizontalLineToRelative(-1f)
                verticalLineToRelative(8.59f)
                lineTo(6.41f, 5.0f)
                lineTo(5f, 6.41f)
                lineTo(10.59f, 12f)
                lineTo(5f, 17.59f)
                lineTo(6.41f, 19f)
                lineTo(11f, 14.41f)
                verticalLineTo(23f)
                horizontalLineToRelative(1f)
                lineToRelative(5.71f, -5.71f)
                lineToRelative(-4.3f, -4.29f)
                lineToRelative(4.3f, -4.29f)
                close()
                moveTo(13f, 5.83f)
                lineToRelative(1.88f, 1.88f)
                lineTo(13f, 9.59f)
                verticalLineTo(5.83f)
                close()
                moveTo(13f, 18.17f)
                verticalLineToRelative(-3.76f)
                lineToRelative(1.88f, 1.88f)
                lineTo(13f, 18.17f)
                close()
            }
        }.build()
    }
}
