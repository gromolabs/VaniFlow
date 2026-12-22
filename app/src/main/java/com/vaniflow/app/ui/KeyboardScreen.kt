package com.vaniflow.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaniflow.app.data.AppRulePreset
import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.CommonApps
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.ui.components.VaniIcons
import com.vaniflow.app.ui.theme.VaniTheme

private val APP_TONE_CYCLE = listOf(
    ToneMode.NATURAL,
    ToneMode.CHAT,
    ToneMode.EMAIL,
    ToneMode.NOTES,
    ToneMode.CODE,
    ToneMode.FORMAL
)

@Composable
fun KeyboardScreen(
    settings: AppSettings,
    hasMicPermission: Boolean,
    isImeEnabled: Boolean,
    isImeSelected: Boolean,
    hasOverlayPermission: Boolean,
    isBubbleRunning: Boolean,
    isAccessibilityEnabled: Boolean = false,
    onRequestMicPermission: () -> Unit,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit = {},
    onToggleFloatingPill: (Boolean) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onToggleExcludedPackage: (String) -> Unit,
    onSetAppToneOverride: (String, ToneMode) -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    var scratchText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header
        item {
            Column(modifier = Modifier.padding(bottom = 2.dp)) {
                Text(
                    text = "Flow Bubble & Keyboard",
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontSize = 25.sp,
                        lineHeight = 31.sp
                    ),
                    color = palette.inkPrimary
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Use Gboard with Wispr-style auto-paste, or switch to our voice keyboard with unlimited clipboard.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary
                )
            }
        }

        // Section 1: Floating Bubble Setup (Wispr Flow Mode)
        item {
            KeyboardSectionHeader(
                title = "Floating Bubble Setup",
                badge = "Wispr Mode"
            )
        }

        item {
            SetupStepCard(
                stepNumber = 1,
                title = "Microphone Permission",
                description = "Needed to hear your voice when you tap the floating bubble.",
                done = hasMicPermission,
                doneLabel = "Granted",
                actionLabel = "Allow Mic",
                useNavyAction = true,
                onAction = onRequestMicPermission
            )
        }

        item {
            SetupStepCard(
                stepNumber = 2,
                title = "Appear Over Other Apps",
                description = "Lets the minimal VaniFlow bubble float over WhatsApp, Gmail, and more.",
                done = hasOverlayPermission,
                doneLabel = "Allowed",
                actionLabel = "Grant Overlay",
                useNavyAction = true,
                onAction = onRequestOverlayPermission
            )
        }

        item {
            SetupStepCard(
                stepNumber = 3,
                title = "Auto-Paste Accessibility",
                description = "Auto-shows the bubble when typing and inserts text into any app. Never reads passwords.",
                helperTip = "Samsung: Installed apps · Xiaomi/Vivo: Downloaded apps · Leave shortcut toggle OFF",
                done = isAccessibilityEnabled,
                doneLabel = "Active",
                actionLabel = "Open Accessibility",
                useNavyAction = false,
                onAction = onOpenAccessibilitySettings
            )
        }

        // Section 2: Smart Bubble Controls
        item {
            Spacer(Modifier.height(2.dp))
            KeyboardSectionHeader(title = "Smart Bubble Controls")
        }

        item {
            FrostedGlassGroup {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(11.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.skyTint),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = VaniIcons.Bubble,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Floating Bubble",
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                color = palette.inkPrimary
                            )
                            Text(
                                text = if (isBubbleRunning) "Ready over your apps" else "Paused — turn on to float",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isBubbleRunning) palette.live else palette.inkSecondary
                            )
                        }
                    }

                    Spacer(Modifier.width(8.dp))

                    SkySwitch(
                        checked = isBubbleRunning,
                        onCheckedChange = { enabled ->
                            when {
                                enabled && !hasMicPermission -> onRequestMicPermission()
                                enabled && !hasOverlayPermission -> onRequestOverlayPermission()
                                else -> onToggleFloatingPill(enabled)
                            }
                        }
                    )
                }

                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                BubbleToggleRow(
                    title = "Auto-show when keyboard opens",
                    subtitle = "Appears smoothly while typing, tucks away after",
                    checked = settings.autoShowBubbleOnKeyboard,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoShowBubbleOnKeyboard = v) } }
                )
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                BubbleToggleRow(
                    title = "Auto-paste into any app",
                    subtitle = "Drops polished text right into your focused box",
                    checked = settings.autoPasteViaAccessibility,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(autoPasteViaAccessibility = v) } }
                )
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                BubbleToggleRow(
                    title = "Auto-switch tone per app",
                    subtitle = "Chat for WhatsApp, Email for Gmail, Code for GitHub",
                    checked = settings.perAppAutoTone,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(perAppAutoTone = v) } }
                )
            }
        }

        // Section 3: Per-App Rules
        item {
            Spacer(Modifier.height(2.dp))
            KeyboardSectionHeader(
                title = "Per-App Rules",
                badge = "Beats Wispr Flow"
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Tap any tone pill to cycle its override. Toggle off to hide the bubble in that app.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item {
            FrostedGlassGroup {
                CommonApps.PRESETS.forEachIndexed { idx, preset ->
                    val enabled = preset.packageName !in settings.excludedPackages
                    val activeTone = settings.appToneOverrides[preset.packageName] ?: preset.defaultTone
                    AppRuleRow(
                        preset = preset,
                        enabled = enabled,
                        tone = activeTone,
                        isOverridden = settings.appToneOverrides.containsKey(preset.packageName),
                        onToggleEnabled = { onToggleExcludedPackage(preset.packageName) },
                        onCycleTone = {
                            val currentIdx = APP_TONE_CYCLE.indexOf(activeTone)
                            val nextTone = APP_TONE_CYCLE[(currentIdx + 1) % APP_TONE_CYCLE.size]
                            onSetAppToneOverride(preset.packageName, nextTone)
                        }
                    )
                    if (idx < CommonApps.PRESETS.lastIndex) {
                        HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                    }
                }
            }
        }

        // Section 4: VaniFlow Voice Keyboard (+ Unlimited Clipboard)
        item {
            Spacer(Modifier.height(2.dp))
            KeyboardSectionHeader(
                title = "VaniFlow Voice Keyboard",
                badge = "Unlimited Clipboard"
            )
        }

        item {
            SetupStepCard(
                stepNumber = 1,
                title = "Enable Keyboard",
                description = "Turn on VaniFlow Voice in Android keyboard settings.",
                done = isImeEnabled,
                doneLabel = "Enabled",
                actionLabel = "Open Settings",
                useNavyAction = true,
                onAction = onOpenImeSettings
            )
        }

        item {
            SetupStepCard(
                stepNumber = 2,
                title = "Choose Keyboard",
                description = "Switch to VaniFlow Voice for built-in voice + clipboard vault.",
                done = isImeSelected,
                doneLabel = "Active",
                actionLabel = "Choose Keyboard",
                useNavyAction = false,
                onAction = onShowImePicker
            )
        }

        item {
            FrostedGlassGroup {
                BubbleToggleRow(
                    title = "Unlimited Clipboard Vault",
                    subtitle = "Save, pin, and paste clips inside the VaniFlow keyboard.",
                    checked = settings.clipboardHistoryEnabled,
                    onCheckedChange = { v -> onUpdateSettings { it.copy(clipboardHistoryEnabled = v) } }
                )
            }
        }

        // Live Test Scratchpad
        item {
            val shape = RoundedCornerShape(26.dp)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(if (palette.isDark) 4.dp else 12.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                    .clip(shape)
                    .background(palette.glassStrong)
                    .border(1.dp, palette.border, shape)
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (scratchText.isNotBlank()) palette.live else palette.skyTint),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (scratchText.isNotBlank()) VaniIcons.Check else VaniIcons.Keyboard,
                            contentDescription = null,
                            tint = if (scratchText.isNotBlank()) Color.White else palette.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Test Right Here",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = "Tap below and test Flow Bubble or VaniFlow Keyboard.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkSecondary
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = scratchText,
                    onValueChange = { scratchText = it },
                    placeholder = {
                        Text(
                            "Tap here to dictate or auto-paste…",
                            color = palette.inkTertiary
                        )
                    },
                    minLines = 3,
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedContainerColor = palette.surface,
                        unfocusedContainerColor = palette.surface,
                        focusedTextColor = palette.inkPrimary,
                        unfocusedTextColor = palette.inkPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                if (scratchText.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.skyTint)
                                .clickable { onCopyText(scratchText) }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Copy",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.elevated)
                                .clickable { scratchText = "" }
                                .padding(horizontal = 13.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.inkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Compact Tone Mode Guide
        item {
            Spacer(Modifier.height(2.dp))
            KeyboardSectionHeader(title = "Tone Mode Guide")
        }

        item {
            FrostedGlassGroup {
                ToneMode.entries.forEachIndexed { idx, tone ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .clip(RoundedCornerShape(50))
                                .background(palette.skyTint)
                                .padding(vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tone.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tone.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.inkPrimary
                            )
                            Text(
                                text = tone.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.inkSecondary
                            )
                        }
                    }
                    if (idx < ToneMode.entries.lastIndex) {
                        HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun KeyboardSectionHeader(
    title: String,
    badge: String? = null
) {
    val palette = VaniTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = palette.inkPrimary
        )
        if (!badge.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.skyTint)
                    .border(1.dp, palette.border, RoundedCornerShape(50))
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = palette.accent
                )
            }
        }
    }
}

@Composable
private fun FrostedGlassGroup(content: @Composable () -> Unit) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (palette.isDark) 4.dp else 10.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        content()
    }
}

@Composable
private fun BubbleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = VaniTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        SkySwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun AppRuleRow(
    preset: AppRulePreset,
    enabled: Boolean,
    tone: ToneMode,
    isOverridden: Boolean,
    onToggleEnabled: () -> Unit,
    onCycleTone: () -> Unit
) {
    val palette = VaniTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.52f)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (enabled) palette.skyTint else palette.elevated),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = preset.label.firstOrNull()?.uppercase() ?: "A",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (enabled) palette.accent else palette.inkTertiary
                )
            }
            Text(
                text = preset.label,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tiny tone override cycling pill
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (isOverridden) palette.accent else palette.skyTint)
                    .border(
                        1.dp,
                        if (isOverridden) palette.accent else palette.accentBorder,
                        RoundedCornerShape(50)
                    )
                    .clickable(enabled = enabled, onClick = onCycleTone)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tone.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isOverridden) Color.White else palette.accent
                )
            }

            SkySwitch(
                checked = enabled,
                onCheckedChange = { onToggleEnabled() }
            )
        }
    }
}

@Composable
private fun SkySwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = VaniTheme.palette
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = palette.accent,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = palette.borderSubtle,
            uncheckedBorderColor = Color.Transparent
        )
    )
}

@Composable
private fun SetupStepCard(
    stepNumber: Int,
    title: String,
    description: String,
    done: Boolean,
    doneLabel: String,
    actionLabel: String,
    useNavyAction: Boolean,
    onAction: () -> Unit,
    helperTip: String? = null
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(26.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (palette.isDark) 4.dp else 12.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, if (done) palette.live.copy(alpha = 0.45f) else palette.border, shape)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StepBadge(number = stepNumber, done = done)
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                }
            }

            if (done) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.liveSoft)
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = doneLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = palette.live
                    )
                }
            }
        }

        if (!helperTip.isNullOrBlank()) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.skyTint)
                    .padding(horizontal = 11.dp, vertical = 8.dp)
            ) {
                Text(
                    text = helperTip,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.5.sp,
                        lineHeight = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = palette.inkSecondary
                )
            }
        }

        if (!done) {
            Spacer(Modifier.height(13.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (useNavyAction) palette.navyCta else palette.accent)
                    .clickable(onClick = onAction)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (useNavyAction) palette.onNavyCta else Color.White
                )
            }
        }
    }
}

@Composable
private fun StepBadge(number: Int, done: Boolean) {
    val palette = VaniTheme.palette
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(if (done) palette.live else palette.skyTint),
        contentAlignment = Alignment.Center
    ) {
        if (done) {
            Icon(
                imageVector = VaniIcons.Check,
                contentDescription = "Completed",
                tint = Color.White,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Text(
                text = "$number",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 14.sp),
                color = palette.accent
            )
        }
    }
}
