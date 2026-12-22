package com.vaniflow.app.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.ui.theme.VaniTheme
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

/**
 * Signature minimal puffy white cloud mascot with two adorable vertical sky-blue pill eyes.
 * Gently floats & blinks when idle, reacts to live amplitude while listening, sparkles when
 * processing, and shows joyful happy arc eyes when done.
 */
@Composable
fun CuteCloudMascot(
    phase: DictationPhase,
    liveAmplitude: Float = 0f,
    size: Dp = 112.dp,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val infinite = rememberInfiniteTransition(label = "cloudFloat")
    val floatT by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "floatT"
    )
    val smoothAmp by animateFloatAsState(
        targetValue = if (phase == DictationPhase.LISTENING) liveAmplitude.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "cloudAmp"
    )

    var blinking by remember { mutableStateOf(false) }
    LaunchedEffect(phase) {
        if (phase == DictationPhase.IDLE || phase == DictationPhase.LISTENING) {
            while (true) {
                delay(if (phase == DictationPhase.IDLE) 3800L else 2900L)
                blinking = true
                delay(145L)
                blinking = false
            }
        } else {
            blinking = false
        }
    }

    val eyeScaleY by animateFloatAsState(
        targetValue = when {
            blinking -> 0.14f
            phase == DictationPhase.LISTENING -> 1.12f + smoothAmp * 0.16f
            else -> 1f
        },
        animationSpec = tween(durationMillis = 90),
        label = "eyeScaleY"
    )

    Canvas(
        modifier = modifier.size(width = size * 1.28f, height = size)
    ) {
        val w = this.size.width
        val h = this.size.height
        val floatOffsetY = when (phase) {
            DictationPhase.PROCESSING -> sin(floatT * 2.2f) * (h * 0.04f)
            DictationPhase.LISTENING -> sin(floatT * 1.6f) * (h * 0.024f) - smoothAmp * (h * 0.04f)
            else -> sin(floatT) * (h * 0.028f)
        }
        val cy = h * 0.54f + floatOffsetY
        val cx = w * 0.5f

        // Soft diffused shadow under the cloud
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    if (palette.isDark) Color(0x55001638) else Color(0x362C7CE0),
                    Color.Transparent
                ),
                center = Offset(cx, h * 0.89f),
                radius = w * 0.38f
            ),
            topLeft = Offset(cx - w * 0.36f, h * 0.80f),
            size = Size(w * 0.72f, h * 0.16f)
        )

        val puffScale = 1f + smoothAmp * 0.04f
        val baseH = h * 0.36f * puffScale
        val baseW = w * 0.72f * puffScale
        val cloudBottom = cy + baseH * 0.55f

        val puffColorTop = Color(0xFFFFFFFF)
        val puffColorBottom = if (palette.isDark) Color(0xFFD6E9FF) else Color(0xFFD5EAFF)

        val bodyBrush = Brush.verticalGradient(
            colors = listOf(puffColorTop, Color(0xFFF6FAFF), puffColorBottom),
            startY = cy - h * 0.34f,
            endY = cloudBottom + h * 0.05f
        )

        // Left puff
        val leftR = h * 0.21f * puffScale
        val leftC = Offset(cx - w * 0.20f * puffScale, cy + h * 0.01f)
        // Center crown puff (slightly taller & super cute)
        val centerR = h * 0.27f * puffScale
        val centerC = Offset(cx - w * 0.01f, cy - h * 0.11f * puffScale)
        // Right puff
        val rightR = h * 0.22f * puffScale
        val rightC = Offset(cx + w * 0.20f * puffScale, cy - h * 0.005f)

        // Soft outer sky rim halo for dreamy crispness
        val glowAlpha = if (phase == DictationPhase.LISTENING) 0.42f else 0.25f
        drawCircle(
            color = Color(0xFF8FD0FF).copy(alpha = glowAlpha),
            radius = centerR * 1.18f,
            center = Offset(cx, cy - h * 0.02f)
        )

        // Cloud silhouette puffs
        drawCircle(brush = bodyBrush, radius = leftR, center = leftC)
        drawCircle(brush = bodyBrush, radius = rightR, center = rightC)
        drawCircle(brush = bodyBrush, radius = centerR, center = centerC)

        // Smooth rounded cloud base capsule unifying all puffs
        drawRoundRect(
            brush = bodyBrush,
            topLeft = Offset(cx - baseW / 2f, cloudBottom - baseH * 0.88f),
            size = Size(baseW, baseH * 0.88f),
            cornerRadius = CornerRadius(baseH * 0.44f, baseH * 0.44f)
        )

        // Subtle rosy-sky sheen highlight on upper crown
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0x99FFFFFF), Color.Transparent),
                center = Offset(centerC.x - centerR * 0.26f, centerC.y - centerR * 0.30f),
                radius = centerR * 0.65f
            ),
            radius = centerR * 0.65f,
            center = Offset(centerC.x - centerR * 0.26f, centerC.y - centerR * 0.30f)
        )

        // Eyes! Deep sky-blue vertical pills matching references t6z1jy & jrcnx6
        val eyeColor = if (phase == DictationPhase.ERROR) Color(0xFFE5484D) else Color(0xFF2582F7)
        val eyeSpacing = w * 0.105f
        val eyeY = cy + h * 0.01f
        val eyeW = w * 0.068f
        val fullEyeH = h * 0.175f

        if (phase == DictationPhase.DONE) {
            // Cute joyful upward curved squint arcs!
            val arcW = w * 0.092f
            val arcH = h * 0.072f
            listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                val ex = cx + dx
                val arcPath = Path().apply {
                    moveTo(ex - arcW / 2f, eyeY + arcH * 0.25f)
                    quadraticBezierTo(ex, eyeY - arcH * 0.9f, ex + arcW / 2f, eyeY + arcH * 0.25f)
                }
                drawPath(
                    path = arcPath,
                    color = eyeColor,
                    style = Stroke(width = w * 0.045f, cap = StrokeCap.Round)
                )
            }
        } else {
            val eyeH = (fullEyeH * eyeScaleY).coerceAtLeast(w * 0.024f)
            listOf(-eyeSpacing, eyeSpacing).forEach { dx ->
                val ex = cx + dx
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(ex - eyeW / 2f, eyeY - eyeH / 2f),
                    size = Size(eyeW, eyeH),
                    cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f)
                )
                // Tiny crisp specular dot inside each eye when open
                if (eyeScaleY > 0.45f) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.72f),
                        radius = eyeW * 0.22f,
                        center = Offset(ex - eyeW * 0.13f, eyeY - eyeH * 0.24f)
                    )
                }
            }
        }

        // Subtle soft cheek blushes in pale sky-rose when happy or listening
        if (phase == DictationPhase.DONE || phase == DictationPhase.LISTENING) {
            val cheekColor = Color(0x45FF8FA3)
            val cheekR = w * 0.048f
            drawCircle(color = cheekColor, radius = cheekR, center = Offset(cx - eyeSpacing * 1.92f, eyeY + h * 0.08f))
            drawCircle(color = cheekColor, radius = cheekR, center = Offset(cx + eyeSpacing * 1.92f, eyeY + h * 0.08f))
        }

        // Tiny sky sparkle while processing
        if (phase == DictationPhase.PROCESSING) {
            val shimmer = (sin(floatT * 3.5f) * 0.5f + 0.5f)
            val starCenter = Offset(cx + w * 0.34f, cy - h * 0.28f)
            val sr = w * (0.042f + shimmer * 0.02f)
            val starPath = Path().apply {
                moveTo(starCenter.x, starCenter.y - sr)
                lineTo(starCenter.x + sr * 0.28f, starCenter.y - sr * 0.28f)
                lineTo(starCenter.x + sr, starCenter.y)
                lineTo(starCenter.x + sr * 0.28f, starCenter.y + sr * 0.28f)
                lineTo(starCenter.x, starCenter.y + sr)
                lineTo(starCenter.x - sr * 0.28f, starCenter.y + sr * 0.28f)
                lineTo(starCenter.x - sr, starCenter.y)
                lineTo(starCenter.x - sr * 0.28f, starCenter.y - sr * 0.28f)
                close()
            }
            drawPath(path = starPath, color = Color(0xFF4FB0FF).copy(alpha = 0.55f + shimmer * 0.45f))
        }
    }
}

/** Tiny brand cloud mark for the top header of StudioScreen. */
@Composable
fun MiniCloudMark(modifier: Modifier = Modifier, size: Dp = 28.dp) {
    Canvas(modifier = modifier.size(width = size * 1.25f, height = size)) {
        val w = this.size.width
        val h = this.size.height
        val cy = h * 0.56f
        val cx = w * 0.5f
        val brush = Brush.verticalGradient(
            colors = listOf(Color.White, Color(0xFFDCEEFF))
        )
        drawCircle(brush = brush, radius = h * 0.24f, center = Offset(cx - w * 0.2f, cy + h * 0.04f))
        drawCircle(brush = brush, radius = h * 0.25f, center = Offset(cx + w * 0.2f, cy + h * 0.02f))
        drawCircle(brush = brush, radius = h * 0.30f, center = Offset(cx, cy - h * 0.1f))
        drawRoundRect(
            brush = brush,
            topLeft = Offset(cx - w * 0.38f, cy - h * 0.08f),
            size = Size(w * 0.76f, h * 0.38f),
            cornerRadius = CornerRadius(h * 0.19f, h * 0.19f)
        )
        val eyeC = Color(0xFF2582F7)
        val eyeW = w * 0.08f
        val eyeH = h * 0.22f
        drawRoundRect(
            color = eyeC,
            topLeft = Offset(cx - w * 0.12f - eyeW / 2f, cy - eyeH * 0.32f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f)
        )
        drawRoundRect(
            color = eyeC,
            topLeft = Offset(cx + w * 0.12f - eyeW / 2f, cy - eyeH * 0.32f),
            size = Size(eyeW, eyeH),
            cornerRadius = CornerRadius(eyeW / 2f, eyeW / 2f)
        )
    }
}

/**
 * Glowing breathing cyan-azure orb inspired by the serene voice stage (rynf3j.jpg).
 */
@Composable
fun BreathingAzureSphere(
    phase: DictationPhase,
    liveAmplitude: Float,
    modifier: Modifier = Modifier,
    size: Dp = 112.dp
) {
    val palette = VaniTheme.palette
    val infinite = rememberInfiniteTransition(label = "azureSphere")
    val breathe by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "breathe"
    )
    val smoothAmp by animateFloatAsState(
        targetValue = if (phase == DictationPhase.LISTENING) liveAmplitude.coerceIn(0f, 1f) else 0f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMediumLow),
        label = "sphereAmp"
    )

    Canvas(modifier = modifier.size(size)) {
        val center = Offset(this.size.width / 2f, this.size.height / 2f)
        val baseR = this.size.minDimension * 0.30f
        val pulse = (sin(breathe) * 0.5f + 0.5f)
        val dynamicR = baseR * (1f + pulse * 0.09f + smoothAmp * 0.22f)

        // Outer soft luminous cyan halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    palette.orbCyan.copy(alpha = 0.52f + smoothAmp * 0.24f),
                    palette.orbCobalt.copy(alpha = 0.22f),
                    Color.Transparent
                ),
                center = center,
                radius = dynamicR * 1.95f
            ),
            radius = dynamicR * 1.95f,
            center = center
        )

        // Core translucent breathing sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFE6FAFF),
                    palette.orbCyan,
                    palette.orbCobalt
                ),
                center = Offset(center.x - dynamicR * 0.24f, center.y - dynamicR * 0.26f),
                radius = dynamicR * 1.25f
            ),
            radius = dynamicR,
            center = center
        )

        // Soft glossy crescent reflection
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xCCFFFFFF), Color.Transparent),
                center = Offset(center.x - dynamicR * 0.32f, center.y - dynamicR * 0.34f),
                radius = dynamicR * 0.55f
            ),
            radius = dynamicR * 0.55f,
            center = Offset(center.x - dynamicR * 0.32f, center.y - dynamicR * 0.34f)
        )
    }
}

/**
 * 24-bar minimal crisp audio waveform rendered in luminous white inside the azure stage
 * (or sky-blue when shown on light glass).
 */
@Composable
fun AudioWaveformStrip(
    waveformHistory: List<Float>,
    phase: DictationPhase,
    liveAmplitude: Float,
    onAzureBackground: Boolean = true,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val infinite = rememberInfiniteTransition(label = "waveIdle")
    val wavePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wavePhase"
    )
    val smoothAmp by animateFloatAsState(
        targetValue = liveAmplitude.coerceIn(0f, 1f),
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "smoothAmp"
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp)
    ) {
        val barCount = 24
        val totalWidth = size.width
        val maxBarWidth = 3.5.dp.toPx()
        val gap = (totalWidth - barCount * maxBarWidth) / (barCount - 1).coerceAtLeast(1)
        val step = if (gap > 2.5.dp.toPx()) maxBarWidth + gap else totalWidth / barCount
        val barWidth = (if (gap > 2.5.dp.toPx()) maxBarWidth else step * 0.5f).coerceAtLeast(2.dp.toPx())
        val startX = (totalWidth - ((barCount - 1) * step + barWidth)) / 2f
        val centerY = size.height / 2f
        val maxH = size.height * 0.92f
        val minH = 3.5.dp.toPx()

        val barBrush = if (onAzureBackground) {
            Brush.horizontalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.55f),
                    Color.White.copy(alpha = 0.96f),
                    Color.White.copy(alpha = 0.55f)
                )
            )
        } else {
            Brush.horizontalGradient(
                colors = listOf(
                    palette.accentLight.copy(alpha = 0.65f),
                    palette.accent,
                    palette.accentLight.copy(alpha = 0.65f)
                )
            )
        }

        for (i in 0 until barCount) {
            val normalizedPos = i.toFloat() / (barCount - 1)
            val edgeEnvelope = sin(normalizedPos * PI).toFloat().coerceAtLeast(0.22f)
            val level = when (phase) {
                DictationPhase.LISTENING -> {
                    val sample = if (waveformHistory.isNotEmpty()) {
                        val idx = (i * waveformHistory.size / barCount).coerceIn(0, waveformHistory.lastIndex)
                        waveformHistory[idx]
                    } else 0.14f
                    (sample * 0.80f + smoothAmp * 0.34f) * edgeEnvelope
                }
                DictationPhase.PROCESSING -> {
                    val shimmer = sin(wavePhase * 1.8f - i * 0.48f) * 0.5f + 0.5f
                    (0.18f + shimmer * 0.62f) * edgeEnvelope
                }
                else -> {
                    val breathe = sin(wavePhase + i * 0.36f) * 0.5f + 0.5f
                    (0.10f + breathe * 0.22f) * edgeEnvelope
                }
            }.coerceIn(0.10f, 1f)

            val barH = (minH + (maxH - minH) * level).coerceAtMost(maxH)
            val x = startX + i * step
            drawRoundRect(
                brush = barBrush,
                topLeft = Offset(x, centerY - barH / 2f),
                size = Size(barWidth, barH),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

/**
 * Center 76.dp hero circular button inside the 3-circle Studio control row:
 * - Luminous Sky-Blue gradient Mic when IDLE / DONE / ERROR
 * - Soft radiant Coral-Red Stop circle (#FF6B57) ONLY while LISTENING
 * - Frosted spinning progress arc when PROCESSING
 */
@Composable
fun HeroMicButton(
    phase: DictationPhase,
    hasMicPermission: Boolean,
    hapticEnabled: Boolean,
    onTap: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()

    val isListening = phase == DictationPhase.LISTENING
    val isProcessing = phase == DictationPhase.PROCESSING

    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessHigh),
        label = "heroPress"
    )
    val infinite = rememberInfiniteTransition(label = "heroSpin")
    val spinAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "heroSpinAngle"
    )

    val bgBrush = when (phase) {
        DictationPhase.LISTENING -> Brush.verticalGradient(
            colors = listOf(Color(0xFFFF8270), palette.stopCoral)
        )
        DictationPhase.PROCESSING -> Brush.verticalGradient(
            colors = listOf(palette.glassStrong, palette.skyTint)
        )
        DictationPhase.DONE -> Brush.verticalGradient(
            colors = listOf(Color(0xFF4ADE80), palette.live)
        )
        DictationPhase.ERROR -> Brush.verticalGradient(
            colors = listOf(Color(0xFF68BEFF), palette.accent)
        )
        DictationPhase.IDLE -> Brush.verticalGradient(
            colors = listOf(Color(0xFF68BEFF), palette.accent)
        )
    }

    Box(
        modifier = modifier.size(86.dp),
        contentAlignment = Alignment.Center
    ) {
        if (isProcessing) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeW = 3.dp.toPx()
                val inset = strokeW
                drawArc(
                    brush = Brush.sweepGradient(
                        colors = listOf(Color.Transparent, palette.accentLight, palette.accent)
                    ),
                    startAngle = spinAngle,
                    sweepAngle = 140f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    style = Stroke(width = strokeW, cap = StrokeCap.Round)
                )
            }
        }

        Box(
            modifier = Modifier
                .size(76.dp)
                .scale(pressScale)
                .shadow(
                    elevation = if (isListening) 16.dp else 14.dp,
                    shape = CircleShape,
                    ambientColor = if (isListening) palette.stopCoral.copy(alpha = 0.45f) else palette.accent.copy(alpha = 0.4f),
                    spotColor = if (isListening) palette.stopCoral.copy(alpha = 0.5f) else palette.accent.copy(alpha = 0.45f)
                )
                .clip(CircleShape)
                .background(bgBrush)
                .border(
                    width = if (isProcessing) 1.5.dp else 1.5.dp,
                    color = if (isProcessing) palette.border else Color.White.copy(alpha = 0.55f),
                    shape = CircleShape
                )
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    onClick = {
                        if (hapticEnabled) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onTap()
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = Pair(phase, hasMicPermission),
                transitionSpec = {
                    (fadeIn(tween(170)) + scaleIn(initialScale = 0.78f)) togetherWith
                        (fadeOut(tween(130)) + scaleOut(targetScale = 0.78f))
                },
                label = "heroIcon"
            ) { (p, micOk) ->
                when (p) {
                    DictationPhase.LISTENING -> Icon(
                        imageVector = VaniIcons.StopSquare,
                        contentDescription = "Stop recording",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                    DictationPhase.PROCESSING -> Icon(
                        imageVector = VaniIcons.Sparkles,
                        contentDescription = "Polishing",
                        tint = palette.accent,
                        modifier = Modifier.size(26.dp)
                    )
                    DictationPhase.DONE -> Icon(
                        imageVector = VaniIcons.Check,
                        contentDescription = "Done",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                    else -> Icon(
                        imageVector = if (micOk) VaniIcons.Mic else VaniIcons.MicOff,
                        contentDescription = if (micOk) "Start dictation" else "Allow microphone",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    }
}
