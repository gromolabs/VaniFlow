package com.vaniflow.app.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

object VaniIcons {

    private fun strokeIcon(
        name: String,
        build: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(build).build()

    private fun ImageVector.Builder.strokePath(
        strokeWidth: Float = 1.85f,
        fillBlack: Boolean = false,
        builder: PathBuilder.() -> Unit
    ) {
        path(
            fill = if (fillBlack) SolidColor(Color.Black) else null,
            stroke = if (fillBlack) null else SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = builder
        )
    }

    val Mic: ImageVector by lazy {
        strokeIcon("VaniMic") {
            // Capsule body
            strokePath {
                moveTo(12f, 3f)
                curveTo(10.34f, 3f, 9f, 4.34f, 9f, 6f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
                curveTo(13.66f, 14f, 15f, 12.66f, 15f, 11f)
                verticalLineTo(6f)
                curveTo(15f, 4.34f, 13.66f, 3f, 12f, 3f)
                close()
            }
            // Cradle arc & stem
            strokePath {
                moveTo(5.5f, 11f)
                curveTo(5.5f, 14.59f, 8.41f, 17.5f, 12f, 17.5f)
                curveTo(15.59f, 17.5f, 18.5f, 14.59f, 18.5f, 11f)
                moveTo(12f, 17.5f)
                verticalLineTo(21f)
                moveTo(8.5f, 21f)
                horizontalLineTo(15.5f)
            }
        }
    }

    val MicOff: ImageVector by lazy {
        strokeIcon("VaniMicOff") {
            strokePath {
                moveTo(3f, 3f)
                lineTo(21f, 21f)
                moveTo(9f, 9f)
                verticalLineTo(11f)
                curveTo(9f, 12.66f, 10.34f, 14f, 12f, 14f)
                curveTo(12.6f, 14f, 13.15f, 13.82f, 13.62f, 13.52f)
                moveTo(15f, 10.5f)
                verticalLineTo(6f)
                curveTo(15f, 4.34f, 13.66f, 3f, 12f, 3f)
                curveTo(10.67f, 3f, 9.54f, 3.86f, 9.15f, 5.05f)
            }
            strokePath {
                moveTo(5.5f, 11f)
                curveTo(5.5f, 14.59f, 8.41f, 17.5f, 12f, 17.5f)
                curveTo(13.8f, 17.5f, 15.43f, 16.77f, 16.61f, 15.59f)
                moveTo(18.5f, 11f)
                curveTo(18.5f, 12.05f, 18.25f, 13.04f, 17.81f, 13.92f)
                moveTo(12f, 17.5f)
                verticalLineTo(21f)
                moveTo(8.5f, 21f)
                horizontalLineTo(15.5f)
            }
        }
    }

    val History: ImageVector by lazy {
        strokeIcon("VaniHistory") {
            strokePath {
                moveTo(4f, 12f)
                curveTo(4f, 7.58f, 7.58f, 4f, 12f, 4f)
                curveTo(16.42f, 4f, 20f, 7.58f, 20f, 12f)
                curveTo(20f, 16.42f, 16.42f, 20f, 12f, 20f)
                curveTo(9.05f, 20f, 6.47f, 18.4f, 5.08f, 16.02f)
            }
            strokePath {
                moveTo(4f, 7.5f)
                verticalLineTo(12f)
                horizontalLineTo(8.5f)
            }
            strokePath {
                moveTo(12f, 8f)
                verticalLineTo(12.2f)
                lineTo(15f, 14f)
            }
        }
    }

    val Library: ImageVector by lazy {
        strokeIcon("VaniLibrary") {
            strokePath {
                moveTo(4f, 6f)
                curveTo(4f, 4.9f, 4.9f, 4f, 6f, 4f)
                horizontalLineTo(9.5f)
                curveTo(10.88f, 4f, 12f, 5.12f, 12f, 6.5f)
                verticalLineTo(19.5f)
                curveTo(12f, 18.4f, 11.1f, 17.5f, 10f, 17.5f)
                horizontalLineTo(5.5f)
                curveTo(4.67f, 17.5f, 4f, 16.83f, 4f, 16f)
                close()
            }
            strokePath {
                moveTo(20f, 6f)
                curveTo(20f, 4.9f, 19.1f, 4f, 18f, 4f)
                horizontalLineTo(14.5f)
                curveTo(13.12f, 4f, 12f, 5.12f, 12f, 6.5f)
                verticalLineTo(19.5f)
                curveTo(12f, 18.4f, 12.9f, 17.5f, 14f, 17.5f)
                horizontalLineTo(18.5f)
                curveTo(19.33f, 17.5f, 20f, 16.83f, 20f, 16f)
                close()
            }
        }
    }

    val Keyboard: ImageVector by lazy {
        strokeIcon("VaniKeyboard") {
            strokePath {
                moveTo(4f, 6f)
                horizontalLineTo(20f)
                curveTo(21.1f, 6f, 22f, 6.9f, 22f, 8f)
                verticalLineTo(16f)
                curveTo(22f, 17.1f, 21.1f, 18f, 20f, 18f)
                horizontalLineTo(4f)
                curveTo(2.9f, 18f, 2f, 17.1f, 2f, 16f)
                verticalLineTo(8f)
                curveTo(2f, 6.9f, 2.9f, 6f, 4f, 6f)
                close()
            }
            strokePath(strokeWidth = 1.9f) {
                moveTo(6f, 10f); horizontalLineTo(6.05f)
                moveTo(10f, 10f); horizontalLineTo(10.05f)
                moveTo(14f, 10f); horizontalLineTo(14.05f)
                moveTo(18f, 10f); horizontalLineTo(18.05f)
                moveTo(7.5f, 14f); horizontalLineTo(16.5f)
            }
        }
    }

    val Settings: ImageVector by lazy {
        strokeIcon("VaniSettings") {
            strokePath {
                moveTo(4f, 7f); horizontalLineTo(9f)
                moveTo(13f, 7f); horizontalLineTo(20f)
                moveTo(4f, 12f); horizontalLineTo(13f)
                moveTo(17f, 12f); horizontalLineTo(20f)
                moveTo(4f, 17f); horizontalLineTo(7f)
                moveTo(11f, 17f); horizontalLineTo(20f)
            }
            strokePath {
                moveTo(11f, 5f)
                curveTo(12.1f, 5f, 13f, 5.9f, 13f, 7f)
                curveTo(13f, 8.1f, 12.1f, 9f, 11f, 9f)
                curveTo(9.9f, 9f, 9f, 8.1f, 9f, 7f)
                curveTo(9f, 5.9f, 9.9f, 5f, 11f, 5f)
                close()
            }
            strokePath {
                moveTo(15f, 10f)
                curveTo(16.1f, 10f, 17f, 10.9f, 17f, 12f)
                curveTo(17f, 13.1f, 16.1f, 14f, 15f, 14f)
                curveTo(13.9f, 14f, 13f, 13.1f, 13f, 12f)
                curveTo(13f, 10.9f, 13.9f, 10f, 15f, 10f)
                close()
            }
            strokePath {
                moveTo(9f, 15f)
                curveTo(10.1f, 15f, 11f, 15.9f, 11f, 17f)
                curveTo(11f, 18.1f, 10.1f, 19f, 9f, 19f)
                curveTo(7.9f, 19f, 7f, 18.1f, 7f, 17f)
                curveTo(7f, 15.9f, 7.9f, 15f, 9f, 15f)
                close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        strokeIcon("VaniSun") {
            strokePath {
                moveTo(12f, 8f)
                curveTo(14.21f, 8f, 16f, 9.79f, 16f, 12f)
                curveTo(16f, 14.21f, 14.21f, 16f, 12f, 16f)
                curveTo(9.79f, 16f, 8f, 14.21f, 8f, 12f)
                curveTo(8f, 9.79f, 9.79f, 8f, 12f, 8f)
                close()
            }
            strokePath {
                moveTo(12f, 3f); verticalLineTo(5f)
                moveTo(12f, 19f); verticalLineTo(21f)
                moveTo(3f, 12f); horizontalLineTo(5f)
                moveTo(19f, 12f); horizontalLineTo(21f)
                moveTo(5.64f, 5.64f); lineTo(7.05f, 7.05f)
                moveTo(16.95f, 16.95f); lineTo(18.36f, 18.36f)
                moveTo(5.64f, 18.36f); lineTo(7.05f, 16.95f)
                moveTo(16.95f, 7.05f); lineTo(18.36f, 5.64f)
            }
        }
    }

    val Moon: ImageVector by lazy {
        strokeIcon("VaniMoon") {
            strokePath {
                moveTo(19.5f, 14.5f)
                curveTo(18.4f, 14.95f, 17.22f, 15.2f, 16f, 15.2f)
                curveTo(11.47f, 15.2f, 7.8f, 11.53f, 7.8f, 7f)
                curveTo(7.8f, 5.78f, 8.05f, 4.6f, 8.5f, 3.5f)
                curveTo(5.36f, 4.86f, 3.2f, 7.98f, 3.2f, 11.6f)
                curveTo(3.2f, 16.46f, 7.14f, 20.4f, 12f, 20.4f)
                curveTo(15.62f, 20.4f, 18.74f, 18.24f, 19.5f, 14.5f)
                close()
            }
        }
    }

    val Copy: ImageVector by lazy {
        strokeIcon("VaniCopy") {
            strokePath {
                moveTo(10f, 9f)
                horizontalLineTo(18f)
                curveTo(19.1f, 9f, 20f, 9.9f, 20f, 11f)
                verticalLineTo(19f)
                curveTo(20f, 20.1f, 19.1f, 21f, 18f, 21f)
                horizontalLineTo(10f)
                curveTo(8.9f, 21f, 8f, 20.1f, 8f, 19f)
                verticalLineTo(11f)
                curveTo(8f, 9.9f, 8.9f, 9f, 10f, 9f)
                close()
            }
            strokePath {
                moveTo(5.5f, 15f)
                curveTo(4.67f, 15f, 4f, 14.33f, 4f, 13.5f)
                verticalLineTo(5.5f)
                curveTo(4f, 4.12f, 5.12f, 3f, 6.5f, 3f)
                horizontalLineTo(14.5f)
                curveTo(15.33f, 3f, 16f, 3.67f, 16f, 4.5f)
            }
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("VaniShare") {
            strokePath {
                moveTo(12f, 3.5f)
                verticalLineTo(14.5f)
                moveTo(8f, 7.5f)
                lineTo(12f, 3.5f)
                lineTo(16f, 7.5f)
            }
            strokePath {
                moveTo(5f, 13f)
                verticalLineTo(18f)
                curveTo(5f, 19.1f, 5.9f, 20f, 7f, 20f)
                horizontalLineTo(17f)
                curveTo(18.1f, 20f, 19f, 19.1f, 19f, 18f)
                verticalLineTo(13f)
            }
        }
    }

    val Sparkles: ImageVector by lazy {
        strokeIcon("VaniSparkles") {
            strokePath {
                moveTo(11.5f, 3.5f)
                lineTo(13.3f, 8.7f)
                lineTo(18.5f, 10.5f)
                lineTo(13.3f, 12.3f)
                lineTo(11.5f, 17.5f)
                lineTo(9.7f, 12.3f)
                lineTo(4.5f, 10.5f)
                lineTo(9.7f, 8.7f)
                close()
            }
            strokePath {
                moveTo(18.5f, 15.5f)
                lineTo(19.2f, 17.5f)
                lineTo(21.2f, 18.2f)
                lineTo(19.2f, 18.9f)
                lineTo(18.5f, 20.9f)
                lineTo(17.8f, 18.9f)
                lineTo(15.8f, 18.2f)
                lineTo(17.8f, 17.5f)
                close()
            }
        }
    }

    val Trash: ImageVector by lazy {
        strokeIcon("VaniTrash") {
            strokePath {
                moveTo(4f, 6.5f); horizontalLineTo(20f)
                moveTo(9f, 6.5f)
                verticalLineTo(4.8f)
                curveTo(9f, 4.36f, 9.36f, 4f, 9.8f, 4f)
                horizontalLineTo(14.2f)
                curveTo(14.64f, 4f, 15f, 4.36f, 15f, 4.8f)
                verticalLineTo(6.5f)
            }
            strokePath {
                moveTo(6.5f, 6.5f)
                lineTo(7.4f, 18.6f)
                curveTo(7.47f, 19.39f, 8.13f, 20f, 8.92f, 20f)
                horizontalLineTo(15.08f)
                curveTo(15.87f, 20f, 16.53f, 19.39f, 16.6f, 18.6f)
                lineTo(17.5f, 6.5f)
                moveTo(10.5f, 10.5f); verticalLineTo(16f)
                moveTo(13.5f, 10.5f); verticalLineTo(16f)
            }
        }
    }

    val Plus: ImageVector by lazy {
        strokeIcon("VaniPlus") {
            strokePath(strokeWidth = 2.0f) {
                moveTo(12f, 5f); verticalLineTo(19f)
                moveTo(5f, 12f); horizontalLineTo(19f)
            }
        }
    }

    val Edit: ImageVector by lazy {
        strokeIcon("VaniEdit") {
            strokePath {
                moveTo(4f, 20f)
                lineTo(5f, 15.8f)
                lineTo(15.6f, 5.2f)
                curveTo(16.38f, 4.42f, 17.64f, 4.42f, 18.42f, 5.2f)
                lineTo(18.8f, 5.58f)
                curveTo(19.58f, 6.36f, 19.58f, 7.62f, 18.8f, 8.4f)
                lineTo(8.2f, 19f)
                close()
                moveTo(13.8f, 7f)
                lineTo(17f, 10.2f)
            }
        }
    }

    val Search: ImageVector by lazy {
        strokeIcon("VaniSearch") {
            strokePath {
                moveTo(11f, 4f)
                curveTo(14.87f, 4f, 18f, 7.13f, 18f, 11f)
                curveTo(18f, 14.87f, 14.87f, 18f, 11f, 18f)
                curveTo(7.13f, 18f, 4f, 14.87f, 4f, 11f)
                curveTo(4f, 7.13f, 7.13f, 4f, 11f, 4f)
                close()
                moveTo(20f, 20f)
                lineTo(16.1f, 16.1f)
            }
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("VaniCheck") {
            strokePath(strokeWidth = 2.2f) {
                moveTo(5f, 12.5f)
                lineTo(9.8f, 17.2f)
                lineTo(19f, 7.5f)
            }
        }
    }

    val CheckCircle: ImageVector by lazy {
        strokeIcon("VaniCheckCircle") {
            strokePath {
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                close()
            }
            strokePath {
                moveTo(8.5f, 12.2f)
                lineTo(10.9f, 14.6f)
                lineTo(15.6f, 9.6f)
            }
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("VaniClose") {
            strokePath(strokeWidth = 2.0f) {
                moveTo(6f, 6f); lineTo(18f, 18f)
                moveTo(18f, 6f); lineTo(6f, 18f)
            }
        }
    }

    val ChevronDown: ImageVector by lazy {
        strokeIcon("VaniChevronDown") {
            strokePath(strokeWidth = 2.0f) {
                moveTo(6.5f, 9.5f)
                lineTo(12f, 15f)
                lineTo(17.5f, 9.5f)
            }
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("VaniChevronRight") {
            strokePath(strokeWidth = 2.0f) {
                moveTo(9.5f, 6.5f)
                lineTo(15f, 12f)
                lineTo(9.5f, 17.5f)
            }
        }
    }

    val ArrowRight: ImageVector by lazy {
        strokeIcon("VaniArrowRight") {
            strokePath(strokeWidth = 1.9f) {
                moveTo(5f, 12f); horizontalLineTo(19f)
                moveTo(13.5f, 6.5f); lineTo(19f, 12f); lineTo(13.5f, 17.5f)
            }
        }
    }

    val Globe: ImageVector by lazy {
        strokeIcon("VaniGlobe") {
            strokePath {
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                close()
            }
            strokePath {
                moveTo(3.5f, 12f); horizontalLineTo(20.5f)
                moveTo(12f, 3f)
                curveTo(14.5f, 5.7f, 15.8f, 8.7f, 15.8f, 12f)
                curveTo(15.8f, 15.3f, 14.5f, 18.3f, 12f, 21f)
                moveTo(12f, 3f)
                curveTo(9.5f, 5.7f, 8.2f, 8.7f, 8.2f, 12f)
                curveTo(8.2f, 15.3f, 9.5f, 18.3f, 12f, 21f)
            }
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("VaniDownload") {
            strokePath {
                moveTo(12f, 4f); verticalLineTo(15f)
                moveTo(7.8f, 10.8f); lineTo(12f, 15f); lineTo(16.2f, 10.8f)
                moveTo(5f, 19.5f); horizontalLineTo(19f)
            }
        }
    }

    val Upload: ImageVector by lazy {
        strokeIcon("VaniUpload") {
            strokePath {
                moveTo(12f, 15f); verticalLineTo(4f)
                moveTo(7.8f, 8.2f); lineTo(12f, 4f); lineTo(16.2f, 8.2f)
                moveTo(5f, 19.5f); horizontalLineTo(19f)
            }
        }
    }

    val Eye: ImageVector by lazy {
        strokeIcon("VaniEye") {
            strokePath {
                moveTo(2.5f, 12f)
                curveTo(4.7f, 7.8f, 8.1f, 5.8f, 12f, 5.8f)
                curveTo(15.9f, 5.8f, 19.3f, 7.8f, 21.5f, 12f)
                curveTo(19.3f, 16.2f, 15.9f, 18.2f, 12f, 18.2f)
                curveTo(8.1f, 18.2f, 4.7f, 16.2f, 2.5f, 12f)
                close()
            }
            strokePath {
                moveTo(12f, 9.5f)
                curveTo(13.38f, 9.5f, 14.5f, 10.62f, 14.5f, 12f)
                curveTo(14.5f, 13.38f, 13.38f, 14.5f, 12f, 14.5f)
                curveTo(10.62f, 14.5f, 9.5f, 13.38f, 9.5f, 12f)
                curveTo(9.5f, 10.62f, 10.62f, 9.5f, 12f, 9.5f)
                close()
            }
        }
    }

    val EyeOff: ImageVector by lazy {
        strokeIcon("VaniEyeOff") {
            strokePath {
                moveTo(3f, 3f); lineTo(21f, 21f)
                moveTo(10.6f, 6.0f)
                curveTo(11.06f, 5.87f, 11.53f, 5.8f, 12f, 5.8f)
                curveTo(15.9f, 5.8f, 19.3f, 7.8f, 21.5f, 12f)
                curveTo(20.6f, 13.7f, 19.45f, 15.1f, 18.1f, 16.1f)
                moveTo(6.2f, 7.9f)
                curveTo(4.7f, 9.0f, 3.45f, 10.35f, 2.5f, 12f)
                curveTo(4.7f, 16.2f, 8.1f, 18.2f, 12f, 18.2f)
                curveTo(13.2f, 18.2f, 14.35f, 18.0f, 15.45f, 17.6f)
            }
        }
    }

    val ExternalLink: ImageVector by lazy {
        strokeIcon("VaniExternalLink") {
            strokePath {
                moveTo(14f, 4.5f); horizontalLineTo(19.5f); verticalLineTo(10f)
                moveTo(10.5f, 13.5f); lineTo(19.5f, 4.5f)
                moveTo(18f, 13.5f)
                verticalLineTo(18f)
                curveTo(18f, 19.1f, 17.1f, 20f, 16f, 20f)
                horizontalLineTo(6f)
                curveTo(4.9f, 20f, 4f, 19.1f, 4f, 18f)
                verticalLineTo(8f)
                curveTo(4f, 6.9f, 4.9f, 6f, 6f, 6f)
                horizontalLineTo(10.5f)
            }
        }
    }

    val Bubble: ImageVector by lazy {
        strokeIcon("VaniBubble") {
            strokePath {
                moveTo(12f, 3.5f)
                curveTo(17.1f, 3.5f, 21f, 6.9f, 21f, 11.2f)
                curveTo(21f, 15.5f, 17.1f, 18.9f, 12f, 18.9f)
                curveTo(10.5f, 18.9f, 9.1f, 18.6f, 7.8f, 18.0f)
                lineTo(4f, 19.8f)
                lineTo(5.1f, 16.0f)
                curveTo(3.8f, 14.7f, 3f, 13.0f, 3f, 11.2f)
                curveTo(3f, 6.9f, 6.9f, 3.5f, 12f, 3.5f)
                close()
            }
            strokePath {
                moveTo(8.5f, 11.2f); horizontalLineTo(8.55f)
                moveTo(12f, 11.2f); horizontalLineTo(12.05f)
                moveTo(15.5f, 11.2f); horizontalLineTo(15.55f)
            }
        }
    }

    val AlertCircle: ImageVector by lazy {
        strokeIcon("VaniAlertCircle") {
            strokePath {
                moveTo(12f, 3f)
                curveTo(16.97f, 3f, 21f, 7.03f, 21f, 12f)
                curveTo(21f, 16.97f, 16.97f, 21f, 12f, 21f)
                curveTo(7.03f, 21f, 3f, 16.97f, 3f, 12f)
                curveTo(3f, 7.03f, 7.03f, 3f, 12f, 3f)
                close()
                moveTo(12f, 8f); verticalLineTo(12.5f)
                moveTo(12f, 16f); horizontalLineTo(12.05f)
            }
        }
    }

    val Bolt: ImageVector by lazy {
        strokeIcon("VaniBolt") {
            strokePath {
                moveTo(13.2f, 3f)
                lineTo(5f, 13.5f)
                horizontalLineTo(11.6f)
                lineTo(10.8f, 21f)
                lineTo(19f, 10.5f)
                horizontalLineTo(12.4f)
                close()
            }
        }
    }

    val Cpu: ImageVector by lazy {
        strokeIcon("VaniCpu") {
            strokePath {
                moveTo(7.5f, 6f)
                horizontalLineTo(16.5f)
                curveTo(17.33f, 6f, 18f, 6.67f, 18f, 7.5f)
                verticalLineTo(16.5f)
                curveTo(18f, 17.33f, 17.33f, 18f, 16.5f, 18f)
                horizontalLineTo(7.5f)
                curveTo(6.67f, 18f, 6f, 17.33f, 6f, 16.5f)
                verticalLineTo(7.5f)
                curveTo(6f, 6.67f, 6.67f, 6f, 7.5f, 6f)
                close()
            }
            strokePath {
                moveTo(10f, 10f); horizontalLineTo(14f); verticalLineTo(14f); horizontalLineTo(10f); close()
                moveTo(9.5f, 3f); verticalLineTo(6f)
                moveTo(14.5f, 3f); verticalLineTo(6f)
                moveTo(9.5f, 18f); verticalLineTo(21f)
                moveTo(14.5f, 18f); verticalLineTo(21f)
                moveTo(3f, 9.5f); horizontalLineTo(6f)
                moveTo(3f, 14.5f); horizontalLineTo(6f)
                moveTo(18f, 9.5f); horizontalLineTo(21f)
                moveTo(18f, 14.5f); horizontalLineTo(21f)
            }
        }
    }

    val Server: ImageVector by lazy {
        strokeIcon("VaniServer") {
            strokePath {
                moveTo(5f, 4.5f)
                horizontalLineTo(19f)
                curveTo(20.1f, 4.5f, 21f, 5.4f, 21f, 6.5f)
                verticalLineTo(9f)
                curveTo(21f, 10.1f, 20.1f, 11f, 19f, 11f)
                horizontalLineTo(5f)
                curveTo(3.9f, 11f, 3f, 10.1f, 3f, 9f)
                verticalLineTo(6.5f)
                curveTo(3f, 5.4f, 3.9f, 4.5f, 5f, 4.5f)
                close()
            }
            strokePath {
                moveTo(5f, 13.5f)
                horizontalLineTo(19f)
                curveTo(20.1f, 13.5f, 21f, 14.4f, 21f, 15.5f)
                verticalLineTo(18f)
                curveTo(21f, 19.1f, 20.1f, 20f, 19f, 20f)
                horizontalLineTo(5f)
                curveTo(3.9f, 20f, 3f, 19.1f, 3f, 18f)
                verticalLineTo(15.5f)
                curveTo(3f, 14.4f, 3.9f, 13.5f, 5f, 13.5f)
                close()
            }
            strokePath {
                moveTo(7f, 7.75f); horizontalLineTo(7.05f)
                moveTo(7f, 16.75f); horizontalLineTo(7.05f)
            }
        }
    }

    val Flame: ImageVector by lazy {
        strokeIcon("VaniFlame") {
            strokePath {
                moveTo(12.3f, 3.2f)
                curveTo(12.6f, 6.2f, 16.5f, 8.2f, 17.6f, 12.2f)
                curveTo(18.6f, 15.9f, 16.2f, 20.2f, 12f, 20.5f)
                curveTo(7.8f, 20.2f, 5.6f, 16.4f, 6.6f, 12.4f)
                curveTo(7.1f, 10.4f, 8.4f, 9.0f, 9.1f, 7.8f)
                curveTo(9.4f, 9.2f, 10.4f, 10.0f, 10.9f, 10.2f)
                curveTo(10.8f, 7.5f, 11.4f, 5.2f, 12.3f, 3.2f)
                close()
            }
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("VaniRefresh") {
            strokePath {
                moveTo(19.5f, 11.5f)
                curveTo(19.2f, 7.3f, 15.7f, 4f, 11.5f, 4f)
                curveTo(8.15f, 4f, 5.3f, 6.08f, 4.12f, 9f)
                moveTo(4.5f, 12.5f)
                curveTo(4.8f, 16.7f, 8.3f, 20f, 12.5f, 20f)
                curveTo(15.85f, 20f, 18.7f, 17.92f, 19.88f, 15f)
            }
            strokePath {
                moveTo(16.5f, 4.2f); lineTo(19.5f, 4.2f); lineTo(19.5f, 7.5f)
                moveTo(7.5f, 19.8f); lineTo(4.5f, 19.8f); lineTo(4.5f, 16.5f)
            }
        }
    }

    val Lock: ImageVector by lazy {
        strokeIcon("VaniLock") {
            strokePath {
                moveTo(6f, 10.5f)
                horizontalLineTo(18f)
                curveTo(19.1f, 10.5f, 20f, 11.4f, 20f, 12.5f)
                verticalLineTo(18.5f)
                curveTo(20f, 19.6f, 19.1f, 20.5f, 18f, 20.5f)
                horizontalLineTo(6f)
                curveTo(4.9f, 20.5f, 4f, 19.6f, 4f, 18.5f)
                verticalLineTo(12.5f)
                curveTo(4f, 11.4f, 4.9f, 10.5f, 6f, 10.5f)
                close()
            }
            strokePath {
                moveTo(8f, 10.5f)
                verticalLineTo(7.5f)
                curveTo(8f, 5.29f, 9.79f, 3.5f, 12f, 3.5f)
                curveTo(14.21f, 3.5f, 16f, 5.29f, 16f, 7.5f)
                verticalLineTo(10.5f)
            }
        }
    }

    val Swap: ImageVector by lazy {
        strokeIcon("VaniSwap") {
            strokePath {
                moveTo(6.5f, 8.5f); horizontalLineTo(18.5f)
                moveTo(15f, 5f); lineTo(18.5f, 8.5f); lineTo(15f, 12f)
                moveTo(17.5f, 15.5f); horizontalLineTo(5.5f)
                moveTo(9f, 12f); lineTo(5.5f, 15.5f); lineTo(9f, 19f)
            }
        }
    }

    val StopSquare: ImageVector by lazy {
        strokeIcon("VaniStopSquare") {
            strokePath(fillBlack = true) {
                moveTo(8.2f, 6.5f)
                horizontalLineTo(15.8f)
                curveTo(16.74f, 6.5f, 17.5f, 7.26f, 17.5f, 8.2f)
                verticalLineTo(15.8f)
                curveTo(17.5f, 16.74f, 16.74f, 17.5f, 15.8f, 17.5f)
                horizontalLineTo(8.2f)
                curveTo(7.26f, 17.5f, 6.5f, 16.74f, 6.5f, 15.8f)
                verticalLineTo(8.2f)
                curveTo(6.5f, 7.26f, 7.26f, 6.5f, 8.2f, 6.5f)
                close()
            }
        }
    }
}
