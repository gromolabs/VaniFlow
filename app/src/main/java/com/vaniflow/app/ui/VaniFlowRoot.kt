package com.vaniflow.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vaniflow.app.data.AppRepository
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.engine.DictationController
import com.vaniflow.app.ui.components.VaniIcons
import com.vaniflow.app.ui.theme.SkyAtmosphereBackground
import com.vaniflow.app.ui.theme.VaniFlowTheme
import com.vaniflow.app.ui.theme.VaniTheme
import kotlinx.coroutines.delay

private enum class VaniTab(val label: String, val icon: ImageVector) {
    STUDIO("Studio", VaniIcons.Mic),
    HISTORY("History", VaniIcons.History),
    LIBRARY("Library", VaniIcons.Library),
    KEYBOARD("Keyboard", VaniIcons.Keyboard),
    SETTINGS("Settings", VaniIcons.Settings)
}

private data class BannerToast(
    val id: Long,
    val message: String,
    val isError: Boolean
)

private const val DEMO_RAW_TEXT =
    "um so basically hey Rahul I wanted to uh ask if we can meet at 3 no wait 4 pm tomorrow comma thanks a lot you know"

@Composable
fun VaniFlowRoot(
    repository: AppRepository,
    controller: DictationController,
    hasMicPermission: Boolean,
    hasOverlayPermission: Boolean,
    isImeEnabled: Boolean,
    isImeSelected: Boolean,
    isBubbleRunning: Boolean,
    incomingProcessText: String?,
    onConsumeIncomingText: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenImeSettings: () -> Unit,
    onShowImePicker: () -> Unit,
    onRequestOverlayPermission: () -> Unit,
    onToggleFloatingPill: (Boolean) -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onExportFile: (filename: String, mimeType: String, content: String) -> Unit,
    onOpenUrl: (String) -> Unit,
    isAccessibilityEnabled: Boolean = false,
    onOpenAccessibilitySettings: () -> Unit = {}
) {
    val settings by repository.settings.collectAsState()
    val history by repository.history.collectAsState()
    val dictionary by repository.dictionary.collectAsState()
    val snippets by repository.snippets.collectAsState()
    val stats by repository.stats.collectAsState()
    val rawUiState by controller.uiState.collectAsState()

    var activeTab by remember { mutableStateOf(VaniTab.STUDIO) }
    var dismissedResultId by remember { mutableStateOf<String?>(null) }
    var activeToast by remember { mutableStateOf<BannerToast?>(null) }
    var processTextDraft by remember { mutableStateOf<String?>(null) }

    val showToast: (String, Boolean) -> Unit = remember {
        { msg, isErr ->
            activeToast = BannerToast(id = System.currentTimeMillis(), message = msg, isError = isErr)
        }
    }

    LaunchedEffect(activeToast?.id) {
        if (activeToast != null) {
            delay(2500L)
            activeToast = null
        }
    }

    // Surface Android PROCESS_TEXT shares right inside Studio
    LaunchedEffect(incomingProcessText) {
        if (!incomingProcessText.isNullOrBlank()) {
            activeTab = VaniTab.STUDIO
            processTextDraft = incomingProcessText
        }
    }

    // Reset dismissed id whenever a fresh dictation item arrives
    LaunchedEffect(rawUiState.lastResult?.id) {
        val currentId = rawUiState.lastResult?.id
        if (currentId != null && currentId != dismissedResultId) {
            dismissedResultId = null
        }
    }

    val effectiveUiState = if (rawUiState.lastResult?.id == dismissedResultId && dismissedResultId != null) {
        rawUiState.copy(lastResult = null)
    } else {
        rawUiState
    }

    VaniFlowTheme(darkTheme = settings.darkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Full-screen atmospheric luminous sky-blue & white frosted background
            SkyAtmosphereBackground()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(tween(190)) togetherWith fadeOut(tween(140))
                    },
                    modifier = Modifier.fillMaxSize(),
                    label = "tabContent"
                ) { tab ->
                    when (tab) {
                        VaniTab.STUDIO -> StudioScreen(
                            settings = settings,
                            uiState = effectiveUiState,
                            engineLabel = controller.activeEngineDisplayLabel(),
                            hasMicPermission = hasMicPermission,
                            isImeEnabled = isImeEnabled,
                            onToggleTheme = {
                                repository.updateSettings { it.copy(darkTheme = !it.darkTheme) }
                            },
                            onSelectTone = { tone ->
                                repository.updateSettings { it.copy(activeTone = tone) }
                            },
                            onSelectLanguage = { langCode ->
                                repository.updateSettings { it.copy(languageCode = langCode) }
                            },
                            onOpenSettings = { activeTab = VaniTab.SETTINGS },
                            onOpenKeyboard = { activeTab = VaniTab.KEYBOARD },
                            onToggleDictation = {
                                controller.toggleDictation(
                                    source = "studio",
                                    toneOverride = settings.activeTone,
                                    onLivePartial = {},
                                    onFinalText = { item ->
                                        dismissedResultId = null
                                        if (settings.autoCopyInStudio) {
                                            onCopyText(item.polishedText)
                                        }
                                        showToast("Polished & saved (${item.processingMs} ms)", false)
                                    },
                                    onError = { err ->
                                        showToast(err, true)
                                    }
                                )
                            },
                            onRequestMicPermission = onRequestMicPermission,
                            onRunDemoPolish = {
                                controller.repolishText(
                                    rawText = DEMO_RAW_TEXT,
                                    tone = settings.activeTone,
                                    onComplete = { item ->
                                        dismissedResultId = null
                                        if (settings.autoCopyInStudio) {
                                            onCopyText(item.polishedText)
                                        }
                                        showToast("Demo polished · ${item.fillersRemoved} fillers cut", false)
                                    }
                                )
                            },
                            onRepolish = { raw, tone ->
                                controller.repolishText(
                                    rawText = raw,
                                    tone = tone,
                                    onComplete = { item ->
                                        dismissedResultId = null
                                        showToast("Re-polished as ${item.tone.label}", false)
                                    }
                                )
                            },
                            onCopyText = { text ->
                                onCopyText(text)
                                showToast("Copied to clipboard", false)
                            },
                            onShareText = onShareText,
                            onClearResult = {
                                dismissedResultId = rawUiState.lastResult?.id
                                controller.clearError()
                            },
                            onDismissError = { controller.clearError() }
                        )

                        VaniTab.HISTORY -> HistoryScreen(
                            history = history,
                            onCopyText = { text ->
                                onCopyText(text)
                                showToast("Copied to clipboard", false)
                            },
                            onShareText = onShareText,
                            onDeleteItem = { id ->
                                repository.deleteDictation(id)
                                showToast("Deleted from history", false)
                            },
                            onClearAll = {
                                repository.clearHistory()
                                showToast("History cleared", false)
                            },
                            onExportCsv = {
                                onExportFile("vaniflow-history.csv", "text/csv", repository.exportHistoryCsv())
                            }
                        )

                        VaniTab.LIBRARY -> LibraryScreen(
                            dictionary = dictionary,
                            snippets = snippets,
                            onUpsertDictionary = { entry ->
                                repository.upsertDictionary(entry)
                                showToast("Saved “${entry.preferred}”", false)
                            },
                            onDeleteDictionary = { id ->
                                repository.deleteDictionary(id)
                                showToast("Word removed", false)
                            },
                            onToggleDictionary = { id -> repository.toggleDictionary(id) },
                            onUpsertSnippet = { snippet ->
                                repository.upsertSnippet(snippet)
                                showToast("Saved snippet", false)
                            },
                            onDeleteSnippet = { id ->
                                repository.deleteSnippet(id)
                                showToast("Snippet removed", false)
                            },
                            onToggleSnippet = { id -> repository.toggleSnippet(id) }
                        )

                        VaniTab.KEYBOARD -> KeyboardScreen(
                            settings = settings,
                            hasMicPermission = hasMicPermission,
                            isImeEnabled = isImeEnabled,
                            isImeSelected = isImeSelected,
                            hasOverlayPermission = hasOverlayPermission,
                            isBubbleRunning = isBubbleRunning,
                            isAccessibilityEnabled = isAccessibilityEnabled,
                            onRequestMicPermission = onRequestMicPermission,
                            onOpenImeSettings = onOpenImeSettings,
                            onShowImePicker = onShowImePicker,
                            onRequestOverlayPermission = onRequestOverlayPermission,
                            onOpenAccessibilitySettings = onOpenAccessibilitySettings,
                            onToggleFloatingPill = onToggleFloatingPill,
                            onUpdateSettings = { transform -> repository.updateSettings(transform) },
                            onToggleExcludedPackage = { pkg -> repository.toggleExcludedPackage(pkg) },
                            onSetAppToneOverride = { pkg, tone -> repository.setAppToneOverride(pkg, tone) },
                            onCopyText = { text ->
                                onCopyText(text)
                                showToast("Copied to clipboard", false)
                            }
                        )

                        VaniTab.SETTINGS -> SettingsScreen(
                            settings = settings,
                            stats = stats,
                            onUpdateSettings = { transform -> repository.updateSettings(transform) },
                            onTestConnection = { cb -> controller.testConnection(cb) },
                            onExportJsonBackup = {
                                onExportFile(
                                    "vaniflow-backup.json",
                                    "application/json",
                                    repository.exportBackupJson()
                                )
                            },
                            onImportJsonBackup = { json -> repository.importBackupJson(json) },
                            onResetAllData = { repository.resetAllData() },
                            onOpenUrl = onOpenUrl,
                            onShowMessage = showToast
                        )
                    }
                }

                // Sleek floating toast banner hovering right above the bottom nav dock
                AnimatedVisibility(
                    visible = activeToast != null,
                    enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
                    exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 90.dp)
                ) {
                    activeToast?.let { toast ->
                        ToastBannerPill(toast = toast)
                    }
                }

                // Floating Frosted 5-Tab Bottom Navigation Dock (inspired by 07cevq.jpg & vof7aq.jpg)
                FloatingNavDock(
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                )
            }
        }

        // One-tap Tone polish dialog for Android PROCESS_TEXT shares
        processTextDraft?.let { incoming ->
            IncomingProcessTextDialog(
                rawText = incoming,
                defaultTone = settings.activeTone,
                controller = controller,
                onCopy = { polished ->
                    onCopyText(polished)
                    showToast("Copied polished text", false)
                },
                onShare = onShareText,
                onDismiss = {
                    processTextDraft = null
                    onConsumeIncomingText()
                }
            )
        }
    }
}

@Composable
private fun FloatingNavDock(
    activeTab: VaniTab,
    onSelectTab: (VaniTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val dockShape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (palette.isDark) 14.dp else 20.dp,
                shape = dockShape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(dockShape)
            .background(palette.dockBg)
            .border(1.2.dp, palette.dockBorder, dockShape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        VaniTab.entries.forEach { tab ->
            val selected = tab == activeTab
            val pillWidth by animateDpAsState(
                targetValue = if (selected) 56.dp else 44.dp,
                animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
                label = "dockPillWidth"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onSelectTab(tab) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(pillWidth)
                        .height(44.dp)
                        .clip(RoundedCornerShape(50))
                        .then(
                            if (selected) {
                                Modifier
                                    .shadow(
                                        elevation = 8.dp,
                                        shape = RoundedCornerShape(50),
                                        ambientColor = palette.accent.copy(alpha = 0.35f),
                                        spotColor = palette.accent.copy(alpha = 0.42f)
                                    )
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xFF3E9AFF), Color(0xFF72C5FF))
                                        )
                                    )
                            } else {
                                Modifier
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) Color.White else palette.inkSecondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ToastBannerPill(toast: BannerToast) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .shadow(14.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(if (toast.isError) palette.error else palette.navyCta)
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (toast.isError) VaniIcons.AlertCircle else VaniIcons.CheckCircle,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = toast.message,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun IncomingProcessTextDialog(
    rawText: String,
    defaultTone: ToneMode,
    controller: DictationController,
    onCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VaniTheme.palette
    var selectedTone by remember { mutableStateOf(defaultTone) }
    var polishing by remember { mutableStateOf(false) }
    var polishedResult by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = if (palette.isDark) palette.elevated else Color(0xFFF9FCFF),
        shape = RoundedCornerShape(28.dp),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(palette.skyTint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VaniIcons.Sparkles,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text("Polish Shared Text", color = palette.inkPrimary, style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(palette.surface)
                        .border(1.dp, palette.borderSubtle, RoundedCornerShape(18.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = polishedResult ?: rawText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkPrimary
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ToneMode.entries.forEach { tone ->
                        val active = tone == selectedTone
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (active) palette.accent else palette.skyTint)
                                .clickable { selectedTone = tone }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = tone.shortLabel,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (active) Color.White else palette.accent
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            polishing = true
                            controller.repolishText(rawText, selectedTone) { item ->
                                polishing = false
                                polishedResult = item.polishedText
                            }
                        },
                        enabled = !polishing,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent, contentColor = Color.White),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (polishing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = Color.White
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (polishing) "Polishing…" else "Polish")
                    }

                    if (polishedResult != null) {
                        Button(
                            onClick = { onCopy(polishedResult.orEmpty()) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.navyCta,
                                contentColor = palette.onNavyCta
                            )
                        ) {
                            Text("Copy")
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (polishedResult != null) {
                TextButton(onClick = { onShare(polishedResult.orEmpty()) }) {
                    Text("Share", color = palette.accent)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = palette.inkSecondary)
            }
        }
    )
}
