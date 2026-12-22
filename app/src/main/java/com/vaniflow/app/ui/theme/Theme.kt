package com.vaniflow.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

@Immutable
data class VaniPalette(
    val isDark: Boolean,
    val bgTop: Color,
    val bgMid: Color,
    val bgBottom: Color,
    val bg: Color,
    val glassSurface: Color,
    val glassStrong: Color,
    val surface: Color,
    val elevated: Color,
    val skyTint: Color,
    val skyTintDeep: Color,
    val border: Color,
    val borderSubtle: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val navyCta: Color,
    val onNavyCta: Color,
    val accent: Color,
    val accentLight: Color,
    val accentSoft: Color,
    val accentBorder: Color,
    val stopCoral: Color,
    val live: Color,
    val liveSoft: Color,
    val error: Color,
    val errorSoft: Color,
    val dockBg: Color,
    val dockBorder: Color,
    val shadowColor: Color,
    val onAccent: Color,
    val scrim: Color,
    val auraTop: Color,
    val auraMid: Color,
    val auraDeep: Color,
    val orbCyan: Color,
    val orbCobalt: Color
)

/** Default light theme: minimal sky-blue & pure white modern frosted glassmorphism. */
val SkyGlassPalette = VaniPalette(
    isDark = false,
    bgTop = Color(0xFF7CC2FF),
    bgMid = Color(0xFFCDE7FF),
    bgBottom = Color(0xFFF8FBFF),
    bg = Color(0xFFF2F8FF),
    glassSurface = Color(0xD6FFFFFF),
    glassStrong = Color(0xEBFFFFFF),
    surface = Color(0xFFFFFFFF),
    elevated = Color(0xFFF2F7FE),
    skyTint = Color(0xFFEAF4FF),
    skyTintDeep = Color(0xFFCDE5FF),
    border = Color(0xF0FFFFFF),
    borderSubtle = Color(0xFFDCEBFA),
    inkPrimary = Color(0xFF0D1B2A),
    inkSecondary = Color(0xFF5B708B),
    inkTertiary = Color(0xFF8FA3BA),
    navyCta = Color(0xFF0A1428),
    onNavyCta = Color(0xFFFFFFFF),
    accent = Color(0xFF2E88FF),
    accentLight = Color(0xFF5FB6FF),
    accentSoft = Color(0x1F2E88FF),
    accentBorder = Color(0x4D2E88FF),
    stopCoral = Color(0xFFFF6B57),
    live = Color(0xFF22C55E),
    liveSoft = Color(0x1F22C55E),
    error = Color(0xFFE5484D),
    errorSoft = Color(0x1AE5484D),
    dockBg = Color(0xEBFFFFFF),
    dockBorder = Color(0xF7FFFFFF),
    shadowColor = Color(0x1A2E75D4),
    onAccent = Color(0xFFFFFFFF),
    scrim = Color(0x520A1428),
    auraTop = Color(0xFF66C4FF),
    auraMid = Color(0xFF2C86F6),
    auraDeep = Color(0xFF0D47C4),
    orbCyan = Color(0xFF44D4FF),
    orbCobalt = Color(0xFF176CE8)
)

/** Optional night theme: soft deep-azure frosted sky (clean, airy, zero neon slop). */
val NightSkyPalette = VaniPalette(
    isDark = true,
    bgTop = Color(0xFF0C1829),
    bgMid = Color(0xFF11233D),
    bgBottom = Color(0xFF0E1C31),
    bg = Color(0xFF0C1829),
    glassSurface = Color(0xCC1A2D4A),
    glassStrong = Color(0xE0213758),
    surface = Color(0xFF1A2D4A),
    elevated = Color(0xFF22395C),
    skyTint = Color(0x332E88FF),
    skyTintDeep = Color(0x4746A0FF),
    border = Color(0x3D63AEFF),
    borderSubtle = Color(0x2863AEFF),
    inkPrimary = Color(0xFFF0F6FF),
    inkSecondary = Color(0xFF9EB5D1),
    inkTertiary = Color(0xFF6A83A3),
    navyCta = Color(0xFFF0F6FF),
    onNavyCta = Color(0xFF0C1829),
    accent = Color(0xFF46A0FF),
    accentLight = Color(0xFF79C4FF),
    accentSoft = Color(0x2E46A0FF),
    accentBorder = Color(0x665FB6FF),
    stopCoral = Color(0xFFFF6B57),
    live = Color(0xFF34D399),
    liveSoft = Color(0x2634D399),
    error = Color(0xFFFF6B73),
    errorSoft = Color(0x26FF6B73),
    dockBg = Color(0xE0182A44),
    dockBorder = Color(0x4063AEFF),
    shadowColor = Color(0x45030B17),
    onAccent = Color(0xFFFFFFFF),
    scrim = Color(0x88040C18),
    auraTop = Color(0xFF3BA6FF),
    auraMid = Color(0xFF1E6DE6),
    auraDeep = Color(0xFF0B359A),
    orbCyan = Color(0xFF4CD9FF),
    orbCobalt = Color(0xFF1E75F0)
)

private val LocalVaniPalette = staticCompositionLocalOf { SkyGlassPalette }

object VaniTheme {
    val palette: VaniPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalVaniPalette.current
}

val VaniMonoStyle = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontFeatureSettings = "tnum"
)

private val VaniTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.7).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.45).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.4.sp
    )
)

private val VaniShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

private fun buildColorScheme(p: VaniPalette) = if (p.isDark) {
    darkColorScheme(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.accentSoft,
        onPrimaryContainer = p.accentLight,
        secondary = p.accentLight,
        onSecondary = Color(0xFF0A1428),
        secondaryContainer = p.elevated,
        onSecondaryContainer = p.inkPrimary,
        tertiary = p.live,
        onTertiary = Color(0xFF041C10),
        background = p.bg,
        onBackground = p.inkPrimary,
        surface = p.surface,
        onSurface = p.inkPrimary,
        surfaceVariant = p.elevated,
        onSurfaceVariant = p.inkSecondary,
        surfaceContainerLowest = p.bg,
        surfaceContainerLow = p.surface,
        surfaceContainer = p.surface,
        surfaceContainerHigh = p.elevated,
        surfaceContainerHighest = p.elevated,
        outline = p.border,
        outlineVariant = p.borderSubtle,
        error = p.error,
        onError = Color.White,
        errorContainer = p.errorSoft,
        onErrorContainer = p.error,
        scrim = p.scrim
    )
} else {
    lightColorScheme(
        primary = p.accent,
        onPrimary = p.onAccent,
        primaryContainer = p.skyTint,
        onPrimaryContainer = p.accent,
        secondary = p.accentLight,
        onSecondary = Color.White,
        secondaryContainer = p.skyTint,
        onSecondaryContainer = p.inkPrimary,
        tertiary = p.live,
        onTertiary = Color.White,
        background = p.bg,
        onBackground = p.inkPrimary,
        surface = p.surface,
        onSurface = p.inkPrimary,
        surfaceVariant = p.skyTint,
        onSurfaceVariant = p.inkSecondary,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFF6FAFF),
        surfaceContainer = p.surface,
        surfaceContainerHigh = p.skyTint,
        surfaceContainerHighest = p.skyTintDeep,
        outline = p.borderSubtle,
        outlineVariant = p.skyTint,
        error = p.error,
        onError = Color.White,
        errorContainer = p.errorSoft,
        onErrorContainer = p.error,
        scrim = p.scrim
    )
}

/**
 * Full-screen atmospheric sky-blue to airy white canvas with gentle soft radial clouds
 * behind frosted glass cards so glassmorphism layers genuinely glow with depth.
 */
@Composable
fun SkyAtmosphereBackground(modifier: Modifier = Modifier) {
    val p = VaniTheme.palette
    Canvas(modifier = modifier.fillMaxSize()) {
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = if (p.isDark) {
                    arrayOf(
                        0.0f to Color(0xFF132A4A),
                        0.38f to Color(0xFF0E1F38),
                        1.0f to Color(0xFF0A1424)
                    )
                } else {
                    arrayOf(
                        0.0f to Color(0xFF75BEFF),
                        0.26f to Color(0xFFAED7FF),
                        0.56f to Color(0xFFE9F4FF),
                        1.0f to Color(0xFFFAFDFE)
                    )
                }
            )
        )

        // Soft upper-left luminous bloom
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (p.isDark) {
                    listOf(Color(0x453592FF), Color.Transparent)
                } else {
                    listOf(Color(0x88FFFFFF), Color.Transparent)
                },
                center = Offset(size.width * 0.14f, size.height * 0.10f),
                radius = size.width * 0.72f
            ),
            radius = size.width * 0.72f,
            center = Offset(size.width * 0.14f, size.height * 0.10f)
        )

        // Soft right sky-cyan cloud glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (p.isDark) {
                    listOf(Color(0x3828A2FF), Color.Transparent)
                } else {
                    listOf(Color(0x5264BCFF), Color.Transparent)
                },
                center = Offset(size.width * 0.92f, size.height * 0.34f),
                radius = size.width * 0.70f
            ),
            radius = size.width * 0.70f,
            center = Offset(size.width * 0.92f, size.height * 0.34f)
        )

        // Gentle lower atmospheric mist for dock depth
        drawCircle(
            brush = Brush.radialGradient(
                colors = if (p.isDark) {
                    listOf(Color(0x2E1E6CE8), Color.Transparent)
                } else {
                    listOf(Color(0x409ED1FF), Color.Transparent)
                },
                center = Offset(size.width * 0.5f, size.height * 0.88f),
                radius = size.width * 0.85f
            ),
            radius = size.width * 0.85f,
            center = Offset(size.width * 0.5f, size.height * 0.88f)
        )
    }
}

@Composable
fun VaniFlowTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) NightSkyPalette else SkyGlassPalette
    val colorScheme = buildColorScheme(palette)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalVaniPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = VaniTypography,
            shapes = VaniShapes,
            content = content
        )
    }
}
