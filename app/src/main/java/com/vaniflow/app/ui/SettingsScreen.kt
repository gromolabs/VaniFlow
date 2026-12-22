package com.vaniflow.app.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaniflow.app.data.AppSettings
import com.vaniflow.app.data.EngineType
import com.vaniflow.app.data.GroqModels
import com.vaniflow.app.data.SupportedLanguages
import com.vaniflow.app.data.UsageStats
import com.vaniflow.app.ui.components.VaniIcons
import com.vaniflow.app.ui.theme.VaniMonoStyle
import com.vaniflow.app.ui.theme.VaniTheme
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SettingsScreen(
    settings: AppSettings,
    stats: UsageStats,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onTestConnection: ((Result<String>) -> Unit) -> Unit,
    onExportJsonBackup: () -> Unit,
    onImportJsonBackup: (String) -> Result<Int>,
    onResetAllData: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onShowMessage: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showGroqKey by remember { mutableStateOf(false) }
    var showCustomKey by remember { mutableStateOf(false) }

    var isTesting by remember { mutableStateOf(false) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var testResultOk by remember { mutableStateOf(true) }

    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonText by remember { mutableStateOf("") }
    var showResetDialog by remember { mutableStateOf(false) }

    val selectedLang = SupportedLanguages.byCode(settings.languageCode)

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header + Streak badge
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.inkPrimary
                )
                FrostedPillButton(
                    onClick = {},
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = VaniIcons.Flame,
                        contentDescription = "Streak",
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "${stats.streakDays}d streak",
                        style = VaniMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                }
            }
        }

        // 2x2 Frosted White Stats Grid (clean crisp bold numbers like vof7aq.jpg!)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Words",
                        value = formatNumber(stats.totalWords),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Avg WPM",
                        value = "${stats.avgWpm}",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile(
                        label = "Time Saved",
                        value = formatTimeSaved(stats.timeSavedSeconds),
                        modifier = Modifier.weight(1f)
                    )
                    StatTile(
                        label = "Fillers Cut",
                        value = formatNumber(stats.totalFillersRemoved),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Voice Engine Selector
        item {
            SectionTitle("Voice Engine")
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                EngineType.entries.forEach { engine ->
                    EngineChoiceCard(
                        engine = engine,
                        selected = settings.engineType == engine,
                        onClick = {
                            testResultText = null
                            onUpdateSettings { it.copy(engineType = engine) }
                        }
                    )
                }
            }
        }

        // Inline Groq Turbo configuration
        item {
            AnimatedVisibility(visible = settings.engineType == EngineType.GROQ_TURBO) {
                GlassCard {
                    Text(
                        text = "Groq Turbo Setup",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = settings.groqApiKey,
                        onValueChange = { k -> onUpdateSettings { it.copy(groqApiKey = k) } },
                        label = { Text("Groq API Key") },
                        placeholder = { Text("gsk_...") },
                        singleLine = true,
                        visualTransformation = if (showGroqKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showGroqKey = !showGroqKey }
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (showGroqKey) VaniIcons.EyeOff else VaniIcons.Eye,
                                    contentDescription = "Toggle key visibility",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.skyTint)
                                .clickable { onOpenUrl("https://console.groq.com/keys") }
                                .padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = VaniIcons.ExternalLink,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Get Free Key",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.accent
                            )
                        }

                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.navyCta)
                                .clickable(enabled = !isTesting) {
                                    isTesting = true
                                    testResultText = null
                                    onTestConnection { res ->
                                        isTesting = false
                                        res.onSuccess { msg ->
                                            testResultOk = true
                                            testResultText = msg
                                        }.onFailure { err ->
                                            testResultOk = false
                                            testResultText = err.message ?: "Connection failed"
                                        }
                                    }
                                }
                                .padding(horizontal = 15.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (isTesting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = palette.onNavyCta
                                )
                            }
                            Text(
                                text = if (isTesting) "Testing…" else "Test Connection",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.onNavyCta
                            )
                        }
                    }

                    TestStatusBanner(text = testResultText, ok = testResultOk)

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "STT Model",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    ModelOptionList(
                        options = GroqModels.STT_MODELS,
                        selectedId = settings.sttModel,
                        onSelect = { id -> onUpdateSettings { it.copy(sttModel = id) } }
                    )

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "AI Polish Model",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkSecondary
                    )
                    Spacer(Modifier.height(6.dp))
                    ModelOptionList(
                        options = GroqModels.LLM_MODELS,
                        selectedId = settings.llmModel,
                        onSelect = { id -> onUpdateSettings { it.copy(llmModel = id) } }
                    )
                }
            }
        }

        // Inline Custom OpenAI-compatible configuration
        item {
            AnimatedVisibility(visible = settings.engineType == EngineType.CUSTOM_OPENAI) {
                GlassCard {
                    Text(
                        text = "Custom Endpoint",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.inkPrimary
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = settings.customBaseUrl,
                        onValueChange = { url -> onUpdateSettings { it.copy(customBaseUrl = url) } },
                        label = { Text("Base URL") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.customApiKey,
                        onValueChange = { k -> onUpdateSettings { it.copy(customApiKey = k) } },
                        label = { Text("API Key") },
                        singleLine = true,
                        visualTransformation = if (showCustomKey) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable { showCustomKey = !showCustomKey }
                                    .padding(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (showCustomKey) VaniIcons.EyeOff else VaniIcons.Eye,
                                    contentDescription = "Toggle key visibility",
                                    tint = palette.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        },
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.customSttModel,
                        onValueChange = { m -> onUpdateSettings { it.copy(customSttModel = m) } },
                        label = { Text("STT Model") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = settings.customLlmModel,
                        onValueChange = { m -> onUpdateSettings { it.copy(customLlmModel = m) } },
                        label = { Text("AI Polish Model") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(palette.navyCta)
                            .clickable(enabled = !isTesting) {
                                isTesting = true
                                testResultText = null
                                onTestConnection { res ->
                                    isTesting = false
                                    res.onSuccess { msg ->
                                        testResultOk = true
                                        testResultText = msg
                                    }.onFailure { err ->
                                        testResultOk = false
                                        testResultText = err.message ?: "Connection failed"
                                    }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = palette.onNavyCta
                            )
                        }
                        Text(
                            text = if (isTesting) "Testing…" else "Test Connection",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.onNavyCta
                        )
                    }
                    TestStatusBanner(text = testResultText, ok = testResultOk)
                }
            }
        }

        // Language & Cleanup toggles
        item {
            SectionTitle("Language & Cleanup")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showLanguageSheet = true }
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Dictation Language",
                            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                            color = palette.inkPrimary
                        )
                        Text(
                            text = selectedLang.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.accent
                        )
                    }
                    Icon(
                        imageVector = VaniIcons.ChevronRight,
                        contentDescription = null,
                        tint = palette.inkTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Remove filler words", settings.removeFillers) { v ->
                    onUpdateSettings { it.copy(removeFillers = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Hinglish filler cleanup", settings.removeHinglishFillers) { v ->
                    onUpdateSettings { it.copy(removeHinglishFillers = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Resolve self-corrections", settings.resolveSelfCorrections) { v ->
                    onUpdateSettings { it.copy(resolveSelfCorrections = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Spoken punctuation", settings.spokenPunctuation) { v ->
                    onUpdateSettings { it.copy(spokenPunctuation = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Auto-capitalize", settings.autoCapitalize) { v ->
                    onUpdateSettings { it.copy(autoCapitalize = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Haptic feedback", settings.hapticFeedback) { v ->
                    onUpdateSettings { it.copy(hapticFeedback = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Auto-copy in Studio", settings.autoCopyInStudio) { v ->
                    onUpdateSettings { it.copy(autoCopyInStudio = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Auto-fallback to local", settings.autoFallbackToLocal) { v ->
                    onUpdateSettings { it.copy(autoFallbackToLocal = v) }
                }
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ToggleRow("Night Sky theme", settings.darkTheme) { v ->
                    onUpdateSettings { it.copy(darkTheme = v) }
                }
            }
        }

        // Data & Backup
        item {
            SectionTitle("Data & Backup")
            Spacer(Modifier.height(8.dp))
            GlassCard {
                ActionRow(
                    icon = VaniIcons.Download,
                    title = "Export JSON Backup",
                    tint = palette.accent,
                    onClick = onExportJsonBackup
                )
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ActionRow(
                    icon = VaniIcons.Upload,
                    title = "Import JSON Backup",
                    tint = palette.accent,
                    onClick = {
                        importJsonText = ""
                        showImportDialog = true
                    }
                )
                HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
                ActionRow(
                    icon = VaniIcons.Trash,
                    title = "Reset All Data",
                    tint = palette.error,
                    onClick = { showResetDialog = true }
                )
            }
        }

        // Editorial footer
        item {
            Text(
                text = "VaniFlow v1.0 · 100% Free & Local-First · Zero tracking",
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkTertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            )
        }
    }

    if (showLanguageSheet) {
        LanguagePickerSheet(
            selectedCode = settings.languageCode,
            onSelect = { code ->
                onUpdateSettings { it.copy(languageCode = code) }
                showLanguageSheet = false
            },
            onDismiss = { showLanguageSheet = false }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = if (palette.isDark) palette.elevated else Color.White,
            title = { Text("Import JSON Backup", color = palette.inkPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Paste your exported VaniFlow JSON below to restore words, snippets, and history.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.inkSecondary
                    )
                    OutlinedTextField(
                        value = importJsonText,
                        onValueChange = { importJsonText = it },
                        placeholder = { Text("{ \"dictionary\": [...] }") },
                        minLines = 4,
                        maxLines = 7,
                        shape = RoundedCornerShape(16.dp),
                        colors = fieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val res = onImportJsonBackup(importJsonText.trim())
                        showImportDialog = false
                        res.onSuccess { count ->
                            onShowMessage("Imported $count items", false)
                        }.onFailure { err ->
                            onShowMessage(err.message ?: "Invalid backup JSON", true)
                        }
                    },
                    enabled = importJsonText.isNotBlank(),
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.navyCta, contentColor = palette.onNavyCta)
                ) {
                    Text("Import")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = if (palette.isDark) palette.elevated else Color.White,
            title = { Text("Reset all VaniFlow data?", color = palette.inkPrimary) },
            text = {
                Text(
                    "Clears your history, dictionary, snippets, and restores default settings.",
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    showResetDialog = false
                    onResetAllData()
                    onShowMessage("All data reset", false)
                }) {
                    Text("Reset", color = palette.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(24.dp)
    Column(
        modifier = modifier
            .shadow(if (palette.isDark) 4.dp else 10.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = palette.inkSecondary
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = VaniMonoStyle.copy(
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            ),
            color = palette.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun EngineChoiceCard(
    engine: EngineType,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(24.dp)
    val icon = when (engine) {
        EngineType.ON_DEVICE -> VaniIcons.Cpu
        EngineType.GROQ_TURBO -> VaniIcons.Bolt
        EngineType.CUSTOM_OPENAI -> VaniIcons.Server
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (palette.isDark) 4.dp else 10.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(if (selected) palette.skyTint else palette.glassStrong)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) palette.accent else palette.border,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (selected) palette.accent else palette.elevated),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) Color.White else palette.inkSecondary,
                modifier = Modifier.size(19.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = engine.label,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = palette.inkPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) palette.accent.copy(alpha = 0.16f) else palette.elevated)
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = engine.badge,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.5.sp),
                        color = if (selected) palette.accent else palette.inkSecondary
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = engine.summary,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkSecondary
            )
        }
    }
}

@Composable
private fun ModelOptionList(
    options: List<Pair<String, String>>,
    selectedId: String,
    onSelect: (String) -> Unit
) {
    val palette = VaniTheme.palette
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (id, desc) ->
            val selected = id == selectedId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (selected) palette.skyTint else palette.surface)
                    .border(
                        1.dp,
                        if (selected) palette.accentBorder else palette.borderSubtle,
                        RoundedCornerShape(16.dp)
                    )
                    .clickable { onSelect(id) }
                    .padding(horizontal = 13.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = desc,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = palette.inkPrimary
                    )
                    Text(
                        text = id,
                        style = VaniMonoStyle.copy(fontSize = 10.5.sp),
                        color = palette.inkTertiary
                    )
                }
                if (selected) {
                    Icon(
                        imageVector = VaniIcons.Check,
                        contentDescription = "Selected",
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TestStatusBanner(text: String?, ok: Boolean) {
    val palette = VaniTheme.palette
    AnimatedVisibility(visible = !text.isNullOrBlank()) {
        Row(
            modifier = Modifier
                .padding(top = 10.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (ok) palette.liveSoft else palette.errorSoft)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = if (ok) VaniIcons.CheckCircle else VaniIcons.AlertCircle,
                contentDescription = null,
                tint = if (ok) palette.live else palette.error,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text.orEmpty(),
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = if (ok) palette.live else palette.error
            )
        }
    }
}

@Composable
private fun GlassCard(content: @Composable () -> Unit) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(if (palette.isDark) 4.dp else 10.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        content()
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
        color = VaniTheme.palette.inkPrimary,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val palette = VaniTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = palette.inkPrimary,
            modifier = Modifier.weight(1f)
        )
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
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    tint: Color,
    onClick: () -> Unit
) {
    val palette = VaniTheme.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (tint == palette.error) palette.error else palette.inkPrimary
            )
        }
        Icon(
            imageVector = VaniIcons.ChevronRight,
            contentDescription = null,
            tint = palette.inkTertiary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = VaniTheme.palette.accent,
    unfocusedBorderColor = VaniTheme.palette.borderSubtle,
    focusedContainerColor = VaniTheme.palette.surface,
    unfocusedContainerColor = VaniTheme.palette.surface,
    focusedTextColor = VaniTheme.palette.inkPrimary,
    unfocusedTextColor = VaniTheme.palette.inkPrimary
)

private fun formatNumber(n: Int): String =
    NumberFormat.getIntegerInstance(Locale.US).format(n)

private fun formatTimeSaved(seconds: Long): String = when {
    seconds < 60L -> "${seconds}s"
    seconds < 3600L -> "${seconds / 60L}m"
    else -> "${seconds / 3600L}h ${(seconds % 3600L) / 60L}m"
}
