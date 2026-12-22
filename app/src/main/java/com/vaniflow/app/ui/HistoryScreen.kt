package com.vaniflow.app.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaniflow.app.data.DictationItem
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.data.EngineType
import com.vaniflow.app.data.ToneMode
import com.vaniflow.app.ui.components.CuteCloudMascot
import com.vaniflow.app.ui.components.VaniIcons
import com.vaniflow.app.ui.theme.VaniMonoStyle
import com.vaniflow.app.ui.theme.VaniTheme
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    history: List<DictationItem>,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onDeleteItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onExportCsv: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    var searchQuery by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf<ToneMode?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }

    val filtered = remember(history, searchQuery, selectedTone) {
        val q = searchQuery.trim().lowercase(Locale.getDefault())
        history.filter { item ->
            val toneMatch = selectedTone == null || item.tone == selectedTone
            val queryMatch = q.isEmpty() ||
                item.polishedText.lowercase(Locale.getDefault()).contains(q) ||
                item.rawText.lowercase(Locale.getDefault()).contains(q)
            toneMatch && queryMatch
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "History",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.inkPrimary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.glassStrong)
                        .border(1.dp, palette.border, RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${history.size}",
                        style = VaniMonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FrostedPillButton(
                    onClick = onExportCsv,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = VaniIcons.Download,
                        contentDescription = "Export CSV",
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "CSV",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.inkPrimary
                    )
                }

                if (history.isNotEmpty()) {
                    FrostedCircleIconButton(
                        icon = VaniIcons.Trash,
                        contentDescription = "Clear history",
                        size = 36.dp,
                        iconSize = 16.dp,
                        iconTint = palette.error,
                        onClick = { showClearDialog = true }
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Rounded frosted search pill
        GlassSearchField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = "Search transcripts…"
        )

        Spacer(Modifier.height(12.dp))

        // Tone filter chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterTonePill(
                label = "All",
                selected = selectedTone == null,
                onClick = { selectedTone = null }
            )
            ToneMode.entries.forEach { tone ->
                FilterTonePill(
                    label = tone.shortLabel,
                    selected = selectedTone == tone,
                    onClick = { selectedTone = tone }
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CuteCloudMascot(phase = DictationPhase.IDLE, size = 94.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (history.isEmpty()) "No dictations yet" else "No matching transcripts",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (history.isEmpty()) {
                            "Every voice note you polish appears here safely on your device."
                        } else {
                            "Try another keyword or clear your tone filter."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    if (history.isNotEmpty()) {
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(palette.skyTint)
                                .clickable {
                                    searchQuery = ""
                                    selectedTone = null
                                }
                                .padding(horizontal = 16.dp, vertical = 9.dp)
                        ) {
                            Text(
                                text = "Reset filters",
                                style = MaterialTheme.typography.labelLarge,
                                color = palette.accent
                            )
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 2.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { item ->
                    HistoryCard(
                        item = item,
                        onCopy = { onCopyText(item.polishedText) },
                        onShare = { onShareText(item.polishedText) },
                        onDelete = { onDeleteItem(item.id) }
                    )
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = if (palette.isDark) palette.elevated else Color.White,
            title = { Text("Clear all history?", color = palette.inkPrimary) },
            text = {
                Text(
                    "This permanently removes all ${history.size} saved dictations from this device.",
                    color = palette.inkSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    }
                ) {
                    Text("Clear All", color = palette.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun HistoryCard(
    item: DictationItem,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = VaniTheme.palette
    var showRaw by remember(item.id) { mutableStateOf(false) }
    val shape = RoundedCornerShape(24.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (palette.isDark) 4.dp else 10.dp,
                shape = shape,
                ambientColor = palette.shadowColor,
                spotColor = palette.shadowColor
            )
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .padding(16.dp)
    ) {
        // Metadata row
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
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = item.tone.shortLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.accent
                    )
                }

                val engineShort = when (item.engineUsed) {
                    EngineType.ON_DEVICE -> "Local"
                    EngineType.GROQ_TURBO -> "Groq"
                    EngineType.CUSTOM_OPENAI -> "Custom"
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(palette.elevated)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = engineShort,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkSecondary
                    )
                }

                if (item.source != "studio" && item.source.isNotBlank()) {
                    val srcLabel = when (item.source.lowercase(Locale.ROOT)) {
                        "keyboard", "ime" -> "KB"
                        "bubble", "overlay" -> "Bubble"
                        "share", "process_text" -> "Share"
                        else -> item.source.replaceFirstChar { it.uppercase() }
                    }
                    Text(
                        text = srcLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.inkTertiary
                    )
                }
            }

            Text(
                text = formatRelativeTime(item.timestampMs),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = palette.inkTertiary
            )
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = item.polishedText,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.5.sp,
                lineHeight = 22.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = palette.inkPrimary
        )

        // Expandable Raw transcript diff
        AnimatedVisibility(visible = showRaw) {
            Row(
                modifier = Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.elevated)
                    .padding(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(3.dp)
                        .height(34.dp)
                        .clip(RoundedCornerShape(50))
                        .background(palette.accentLight)
                )
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "Raw speech",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.accent
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = item.rawText,
                        style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                        color = palette.inkSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = palette.borderSubtle, thickness = 1.dp)
        Spacer(Modifier.height(9.dp))

        // Compact telemetry + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val durSec = String.format(Locale.US, "%.1fs", (item.durationMs / 1000.0).coerceAtLeast(0.0))
            Text(
                text = "$durSec · ${item.processingMs}ms · ${item.wpm} WPM · ${item.fillersRemoved} cut",
                style = VaniMonoStyle.copy(fontSize = 10.5.sp),
                color = palette.inkTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = if (showRaw) "Hide raw" else "Raw",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { showRaw = !showRaw }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                )

                SmallIconAction(
                    icon = VaniIcons.Copy,
                    contentDescription = "Copy",
                    tint = palette.inkSecondary,
                    onClick = onCopy
                )
                SmallIconAction(
                    icon = VaniIcons.Share,
                    contentDescription = "Share",
                    tint = palette.inkSecondary,
                    onClick = onShare
                )
                SmallIconAction(
                    icon = VaniIcons.Trash,
                    contentDescription = "Delete",
                    tint = palette.inkTertiary,
                    onClick = onDelete
                )
            }
        }
    }
}

@Composable
fun GlassSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .shadow(6.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .padding(horizontal = 15.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = VaniIcons.Search,
            contentDescription = null,
            tint = palette.inkTertiary,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(10.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    text = placeholder,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkTertiary
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.inkPrimary),
                cursorBrush = SolidColor(palette.accent),
                modifier = Modifier.fillMaxWidth()
            )
        }
        if (value.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(palette.elevated)
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VaniIcons.Close,
                    contentDescription = "Clear search",
                    tint = palette.inkSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}

@Composable
private fun FilterTonePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = VaniTheme.palette
    Box(
        modifier = Modifier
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
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else palette.inkPrimary
        )
    }
}

@Composable
private fun SmallIconAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tint: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(15.dp)
        )
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val now = System.currentTimeMillis()
    val diff = (now - timestampMs).coerceAtLeast(0L)
    val mins = diff / 60_000L
    val hours = mins / 60L

    return when {
        mins < 1L -> "Just now"
        mins < 60L -> "${mins}m ago"
        isSameDay(now, timestampMs) -> {
            val fmt = SimpleDateFormat("h:mm a", Locale.getDefault())
            "Today ${fmt.format(Date(timestampMs))}"
        }
        hours < 48L && isYesterday(now, timestampMs) -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(timestampMs))
    }
}

private fun isSameDay(a: Long, b: Long): Boolean {
    val ca = Calendar.getInstance().apply { timeInMillis = a }
    val cb = Calendar.getInstance().apply { timeInMillis = b }
    return ca.get(Calendar.YEAR) == cb.get(Calendar.YEAR) &&
        ca.get(Calendar.DAY_OF_YEAR) == cb.get(Calendar.DAY_OF_YEAR)
}

private fun isYesterday(now: Long, target: Long): Boolean {
    val c = Calendar.getInstance().apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -1)
    }
    val ct = Calendar.getInstance().apply { timeInMillis = target }
    return c.get(Calendar.YEAR) == ct.get(Calendar.YEAR) &&
        c.get(Calendar.DAY_OF_YEAR) == ct.get(Calendar.DAY_OF_YEAR)
}
