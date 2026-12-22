package com.vaniflow.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.DictationItem
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.data.DictationUiState
import com.vaniflow.app.data.LanguageOption
import com.vaniflow.app.data.SupportedLanguages
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.ui.components.AudioWaveformStrip
import com.vaniflow.app.ui.components.BreathingAzureSphere
import com.vaniflow.app.ui.components.CuteCloudMascot
import com.vaniflow.app.ui.components.HeroMicButton
import com.vaniflow.app.ui.components.MiniCloudMark
import com.vaniflow.app.ui.components.VaniIcons
import com.vaniflow.app.ui.theme.VaniMonoStyle
import com.vaniflow.app.ui.theme.VaniTheme

@Composable
fun StudioScreen(
    settings: AppSettings,
    uiState: DictationUiState,
    engineLabel: String,
    hasMicPermission: Boolean,
    isImeEnabled: Boolean,
    onToggleTheme: () -> Unit,
    onSelectTone: (ToneMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenKeyboard: () -> Unit,
    onToggleDictation: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onRunDemoPolish: () -> Unit,
    onRepolish: (rawText: String, tone: ToneMode) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onClearResult: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val haptics = LocalHapticFeedback.current
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showRepolishSheet by remember { mutableStateOf(false) }
    var showRawText by remember(uiState.lastResult?.id) { mutableStateOf(false) }

    val selectedLang = SupportedLanguages.byCode(settings.languageCode)
    val lastResult = uiState.lastResult

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 12.dp, bottom = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 1. Clean Top Frosted Header (inspired by 07cevq.jpg)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MiniCloudMark(size = 26.dp)
                Text(
                    text = "VaniFlow",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        letterSpacing = (-0.5).sp
                    ),
                    color = palette.inkPrimary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                // Engine badge pill
                FrostedPillButton(
                    onClick = onOpenSettings,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (engineLabel.contains("On-Device", true)) palette.live else palette.accent)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = shortEngineLabel(engineLabel),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary,
                        maxLines = 1
                    )
                }

                // Language short pill
                FrostedPillButton(
                    onClick = { showLanguageSheet = true },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = VaniIcons.Globe,
                        contentDescription = "Language",
                        tint = palette.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = selectedLang.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                }

                // Theme sun/moon circle toggle
                FrostedCircleIconButton(
                    icon = if (palette.isDark) VaniIcons.Sun else VaniIcons.Moon,
                    contentDescription = "Toggle theme",
                    size = 34.dp,
                    iconSize = 16.dp,
                    onClick = onToggleTheme
                )
            }
        }

        // Compact keyboard setup nudge only when IME isn't enabled
        AnimatedVisibility(visible = !isImeEnabled && uiState.phase == DictationPhase.IDLE) {
            Row(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(palette.glassStrong)
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .clickable(onClick = onOpenKeyboard)
                    .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = VaniIcons.Keyboard,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Enable Voice Keyboard for WhatsApp & Gmail",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkPrimary
                )
                Icon(
                    imageVector = VaniIcons.ChevronRight,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // 2. Scrollable Sky-Blue / Crisp White Tone Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ToneMode.entries.forEach { tone ->
                val selected = settings.activeTone == tone
                val pillModifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .then(
                        if (selected) {
                            Modifier.background(
                                Brush.horizontalGradient(listOf(palette.accent, palette.accentLight))
                            )
                        } else {
                            Modifier
                                .background(palette.glassStrong)
                                .border(1.dp, palette.border, RoundedCornerShape(50))
                        }
                    )
                    .clickable {
                        if (settings.hapticFeedback) {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSelectTone(tone)
                    }
                    .padding(horizontal = 15.dp, vertical = 8.dp)

                Box(modifier = pillModifier, contentAlignment = Alignment.Center) {
                    Text(
                        text = tone.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selected) Color.White else palette.inkPrimary
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // 3. Centerpiece Dreamy Sky Aura Stage (matching rynf3j.jpg!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = Pair(uiState.phase, lastResult?.id),
                transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 16 }) togetherWith
                        fadeOut(tween(180))
                },
                label = "studioStage"
            ) { (phase, _) ->
                when {
                    phase == DictationPhase.LISTENING -> ListeningAuraStage(
                        interimText = uiState.interimText,
                        elapsedMs = uiState.elapsedMs,
                        liveAmplitude = uiState.liveAmplitude,
                        waveformHistory = uiState.waveformHistory,
                        tone = settings.activeTone
                    )

                    phase == DictationPhase.PROCESSING -> ProcessingAuraStage(
                        statusNote = uiState.statusNote ?: "Polishing your words...",
                        interimText = uiState.interimText,
                        liveAmplitude = uiState.liveAmplitude,
                        waveformHistory = uiState.waveformHistory
                    )

                    lastResult != null -> ResultGlassCard(
                        item = lastResult,
                        showRaw = showRawText,
                        onToggleRaw = { showRawText = !showRawText },
                        onCopy = { onCopyText(lastResult.polishedText) },
                        onRepolishClick = { showRepolishSheet = true },
                        onClear = onClearResult
                    )

                    else -> IdleCloudAuraStage(
                        errorMessage = uiState.errorMessage,
                        onTryDemo = onRunDemoPolish,
                        onDismissError = onDismissError
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        // 4. Bottom 3-Circle Control Row (matching rynf3j.jpg!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(26.dp, Alignment.CenterHorizontally)
        ) {
            // Left circle: Copy when result exists, otherwise Clear/Demo sparkles
            FrostedCircleIconButton(
                icon = if (lastResult != null) VaniIcons.Copy else VaniIcons.Sparkles,
                contentDescription = if (lastResult != null) "Copy transcript" else "Try demo polish",
                size = 56.dp,
                iconSize = 22.dp,
                iconTint = if (lastResult != null) palette.inkPrimary else palette.accent,
                onClick = {
                    if (lastResult != null) onCopyText(lastResult.polishedText) else onRunDemoPolish()
                }
            )

            // Center hero 76.dp Mic / Stop button
            HeroMicButton(
                phase = uiState.phase,
                hasMicPermission = hasMicPermission,
                hapticEnabled = settings.hapticFeedback,
                onTap = {
                    if (!hasMicPermission && uiState.phase == DictationPhase.IDLE) {
                        onRequestMicPermission()
                    } else {
                        onToggleDictation()
                    }
                }
            )

            // Right circle: Share when result exists, otherwise Keyboard shortcut
            FrostedCircleIconButton(
                icon = if (lastResult != null) VaniIcons.Share else VaniIcons.Keyboard,
                contentDescription = if (lastResult != null) "Share transcript" else "Open Keyboard setup",
                size = 56.dp,
                iconSize = 22.dp,
                iconTint = palette.inkPrimary,
                onClick = {
                    if (lastResult != null) onShareText(lastResult.polishedText) else onOpenKeyboard()
                }
            )
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            selectedCode = settings.languageCode,
            onSelect = {
                onSelectLanguage(it)
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showRepolishSheet && lastResult != null) {
        TonePickerSheet(
            title = "Re-polish in tone",
            selectedTone = lastResult.tone,
            onSelect = { tone ->
                showRepolishSheet = false
                onRepolish(lastResult.rawText, tone)
            },
            onDismiss = { showRepolishSheet = false }
        )
    }
}

@Composable
private fun IdleCloudAuraStage(
    errorMessage: String?,
    onTryDemo: () -> Unit,
    onDismissError: () -> Unit
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(36.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(
                elevation = if (palette.isDark) 10.dp else 18.dp,
                shape = shape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = if (palette.isDark) {
                        arrayOf(
                            0.0f to Color(0xCC1E3D66),
                            0.52f to Color(0xCC162E50),
                            1.0f to Color(0xD910213A)
                        )
                    } else {
                        arrayOf(
                            0.0f to Color(0xFFD6EEFF),
                            0.52f to Color(0xFFEAF5FF),
                            1.0f to Color(0xE8FFFFFF)
                        )
                    }
                )
            )
            .border(1.2.dp, palette.border, shape)
            .padding(horizontal = 24.dp, vertical = 28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CuteCloudMascot(
                phase = if (errorMessage != null) DictationPhase.ERROR else DictationPhase.IDLE,
                size = 114.dp
            )

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Ready when you are",
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = palette.inkPrimary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = "Speak naturally — VaniFlow removes um's,\nfixes self-corrections, and formats every word.",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = palette.inkSecondary,
                textAlign = TextAlign.Center
            )

            if (errorMessage != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.errorSoft)
                        .border(1.dp, palette.error.copy(alpha = 0.25f), RoundedCornerShape(50))
                        .clickable(onClick = onDismissError)
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = VaniIcons.AlertCircle,
                        contentDescription = null,
                        tint = palette.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(22.dp))

            // Frosted "Try demo" pill (exact 07cevq.jpg "Surprise me" pill vibe!)
            Row(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(50), ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                    .clip(RoundedCornerShape(50))
                    .background(if (palette.isDark) palette.elevated else Color.White)
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .clickable(onClick = onTryDemo)
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = VaniIcons.Sparkles,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Try demo",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.inkPrimary
                )
            }
        }
    }
}

@Composable
private fun ListeningAuraStage(
    interimText: String,
    elapsedMs: Long,
    liveAmplitude: Float,
    waveformHistory: List<Float>,
    tone: ToneMode
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(36.dp)
    val pulse = rememberInfiniteTransition(label = "liveDot")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "dotAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(
                elevation = 22.dp,
                shape = shape,
                ambientColor = palette.auraMid.copy(alpha = 0.38f),
                spotColor = palette.auraDeep.copy(alpha = 0.38f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to palette.auraTop,
                        0.48f to palette.auraMid,
                        1.0f to palette.auraDeep
                    )
                )
            )
            .border(1.2.dp, Color.White.copy(alpha = 0.38f), shape)
            .padding(horizontal = 24.dp, vertical = 22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top live status pill & elapsed timer
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.2f))
                    .border(1.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .padding(horizontal = 13.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Text(
                    text = "Listening · ${tone.shortLabel}",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Text(
                    text = formatElapsed(elapsedMs),
                    style = VaniMonoStyle.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White.copy(alpha = 0.92f)
                )
            }

            // Centered pure-white live quoted transcript (rynf3j.jpg!)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    val display = if (interimText.isBlank()) {
                        "Go ahead, I'm listening…"
                    } else {
                        "“${interimText.trim()}”"
                    }
                    Text(
                        text = display,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = if (interimText.length > 90) 19.sp else 23.sp,
                            lineHeight = if (interimText.length > 90) 27.sp else 32.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = if (interimText.isBlank()) Color.White.copy(alpha = 0.78f) else Color.White,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Glowing cyan-azure breathing sphere + 24-bar minimal white waveform
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BreathingAzureSphere(
                    phase = DictationPhase.LISTENING,
                    liveAmplitude = liveAmplitude,
                    size = 98.dp
                )
                Spacer(Modifier.height(2.dp))
                AudioWaveformStrip(
                    waveformHistory = waveformHistory,
                    phase = DictationPhase.LISTENING,
                    liveAmplitude = liveAmplitude,
                    onAzureBackground = true,
                    modifier = Modifier.fillMaxWidth(0.84f)
                )
            }
        }
    }
}

@Composable
private fun ProcessingAuraStage(
    statusNote: String,
    interimText: String,
    liveAmplitude: Float,
    waveformHistory: List<Float>
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(36.dp)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = palette.auraMid.copy(alpha = 0.30f),
                spotColor = palette.auraMid.copy(alpha = 0.30f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to palette.auraTop.copy(alpha = 0.92f),
                        0.6f to palette.auraMid,
                        1.0f to palette.auraDeep
                    )
                )
            )
            .border(1.2.dp, Color.White.copy(alpha = 0.36f), shape)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            CuteCloudMascot(
                phase = DictationPhase.PROCESSING,
                size = 104.dp
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = statusNote,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (interimText.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "“${interimText.trim()}”",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(Modifier.height(22.dp))
            AudioWaveformStrip(
                waveformHistory = waveformHistory,
                phase = DictationPhase.PROCESSING,
                liveAmplitude = liveAmplitude,
                onAzureBackground = true,
                modifier = Modifier.fillMaxWidth(0.75f)
            )
        }
    }
}

@Composable
private fun ResultGlassCard(
    item: DictationItem,
    showRaw: Boolean,
    onToggleRaw: () -> Unit,
    onCopy: () -> Unit,
    onRepolishClick: () -> Unit,
    onClear: () -> Unit
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(32.dp)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .shadow(
                elevation = if (palette.isDark) 10.dp else 18.dp,
                shape = shape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.2.dp, palette.border, shape)
            .padding(20.dp)
    ) {
        // Header row: Tone badge + Raw/Polished segmented pill toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.skyTint)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = item.tone.shortLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.liveSoft)
                        .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = shortEngineBadge(item.engineUsed.label),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.live
                    )
                }
            }

            // Polished / Raw toggle pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.skyTint)
                    .padding(3.dp)
            ) {
                SegmentChip(label = "Polished", selected = !showRaw, onClick = { if (showRaw) onToggleRaw() })
                SegmentChip(label = "Raw", selected = showRaw, onClick = { if (!showRaw) onToggleRaw() })
            }
        }

        Spacer(Modifier.height(16.dp))

        // Scrollable transcript text
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = if (showRaw) item.rawText else item.polishedText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 18.sp,
                    lineHeight = 27.sp,
                    fontWeight = if (showRaw) FontWeight.Normal else FontWeight.Medium
                ),
                color = if (showRaw) palette.inkSecondary else palette.inkPrimary
            )
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
        Spacer(Modifier.height(10.dp))

        // Compact minimal monospace telemetry line
        val parts = buildList {
            add("${item.processingMs} ms")
            if (item.wpm > 0) add("${item.wpm} WPM")
            add("${item.fillersRemoved} cut")
            add(item.tone.label)
        }
        Text(
            text = parts.joinToString("  ·  "),
            style = VaniMonoStyle.copy(fontSize = 11.5.sp),
            color = palette.inkSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Spacer(Modifier.height(12.dp))

        // Clean action bar with Navy high-contrast Copy CTA (vof7aq.jpg vibe!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.navyCta)
                    .clickable(onClick = onCopy)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = VaniIcons.Copy,
                    contentDescription = null,
                    tint = palette.onNavyCta,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Copy",
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.onNavyCta
                )
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.skyTint)
                    .clickable(onClick = onRepolishClick)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = VaniIcons.Refresh,
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Re-polish",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent
                )
            }

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(palette.elevated)
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VaniIcons.Close,
                    contentDescription = "Clear result",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
private fun SegmentChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = VaniTheme.palette
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) (if (palette.isDark) palette.accent else Color.White) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) {
                if (palette.isDark) Color.White else palette.inkPrimary
            } else {
                palette.inkSecondary
            }
        )
    }
}

@Composable
fun FrostedPillButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable () -> Unit
) {
    val palette = VaniTheme.palette
    Row(
        modifier = modifier
            .shadow(6.dp, RoundedCornerShape(50), ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(RoundedCornerShape(50))
            .background(palette.glassStrong)
            .border(1.dp, palette.border, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(contentPadding),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

@Composable
fun FrostedCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: androidx.compose.ui.unit.Dp = 48.dp,
    iconSize: androidx.compose.ui.unit.Dp = 20.dp,
    iconTint: Color = VaniTheme.palette.inkPrimary
) {
    val palette = VaniTheme.palette
    Box(
        modifier = modifier
            .size(size)
            .shadow(
                elevation = if (palette.isDark) 6.dp else 10.dp,
                shape = CircleShape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(CircleShape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LanguagePickerSheet(
    selectedCode: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VaniTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (palette.isDark) palette.elevated else Color(0xFFF9FCFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Dictation Language",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Supports Indian, Hinglish, and global languages.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
            Spacer(Modifier.height(14.dp))
            LazyColumn(
                modifier = Modifier.height(360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(SupportedLanguages.ALL, key = { it.code }) { lang: LanguageOption ->
                    val selected = lang.code == selectedCode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (selected) palette.skyTint else palette.surface)
                            .border(
                                1.dp,
                                if (selected) palette.accentBorder else palette.borderSubtle,
                                RoundedCornerShape(18.dp)
                            )
                            .clickable { onSelect(lang.code) }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = lang.label,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = lang.shortLabel,
                                style = VaniMonoStyle.copy(fontSize = 11.sp),
                                color = palette.inkSecondary
                            )
                        }
                        if (selected) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(palette.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = VaniIcons.Check,
                                    contentDescription = "Selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TonePickerSheet(
    title: String,
    selectedTone: ToneMode,
    onSelect: (ToneMode) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VaniTheme.palette
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (palette.isDark) palette.elevated else Color(0xFFF9FCFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary
            )
            Spacer(Modifier.height(4.dp))
            ToneMode.entries.forEach { tone ->
                val active = tone == selectedTone
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (active) palette.skyTint else palette.surface)
                        .border(
                            1.dp,
                            if (active) palette.accentBorder else palette.borderSubtle,
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelect(tone) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tone.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = palette.inkPrimary
                        )
                        Text(
                            text = tone.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) palette.accent else palette.elevated)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = tone.shortLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (active) Color.White else palette.inkSecondary
                        )
                    }
                }
            }
        }
    }
}

private fun formatElapsed(ms: Long): String {
    val totalTenths = (ms / 100L).coerceAtLeast(0L)
    val tenths = totalTenths % 10L
    val totalSec = totalTenths / 10L
    val sec = totalSec % 60L
    val min = totalSec / 60L
    return String.format("%02d:%02d.%d", min, sec, tenths)
}

private fun shortEngineLabel(label: String): String = when {
    label.contains("Groq", ignoreCase = true) -> "Groq"
    label.contains("Custom", ignoreCase = true) -> "Custom"
    else -> "Local"
}

private fun shortEngineBadge(label: String): String = when {
    label.contains("Groq", ignoreCase = true) -> "Groq AI"
    label.contains("Custom", ignoreCase = true) -> "Custom"
    else -> "Local"
}
