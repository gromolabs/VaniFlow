package com.vaniflow.app.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vaniflow.app.data.DictationPhase
import com.vaniflow.app.data.DictionaryEntry
import com.vaniflow.app.data.VoiceSnippet
import com.vaniflow.app.ui.components.CuteCloudMascot
import com.vaniflow.app.ui.components.VaniIcons
import com.vaniflow.app.ui.theme.VaniMonoStyle
import com.vaniflow.app.ui.theme.VaniTheme
import java.util.Locale
import java.util.UUID

private enum class LibraryTab { DICTIONARY, SNIPPETS }

@Composable
fun LibraryScreen(
    dictionary: List<DictionaryEntry>,
    snippets: List<VoiceSnippet>,
    onUpsertDictionary: (DictionaryEntry) -> Unit,
    onDeleteDictionary: (String) -> Unit,
    onToggleDictionary: (String) -> Unit,
    onUpsertSnippet: (VoiceSnippet) -> Unit,
    onDeleteSnippet: (String) -> Unit,
    onToggleSnippet: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    var tab by remember { mutableStateOf(LibraryTab.DICTIONARY) }
    var search by remember { mutableStateOf("") }

    var editingDict by remember { mutableStateOf<DictionaryEntry?>(null) }
    var showDictSheet by remember { mutableStateOf(false) }

    var editingSnippet by remember { mutableStateOf<VoiceSnippet?>(null) }
    var showSnippetSheet by remember { mutableStateOf(false) }

    var deleteConfirmId by remember { mutableStateOf<String?>(null) }

    val q = search.trim().lowercase(Locale.getDefault())
    val filteredDict = remember(dictionary, q) {
        dictionary.filter {
            q.isEmpty() || it.spoken.lowercase(Locale.getDefault()).contains(q) ||
                it.preferred.lowercase(Locale.getDefault()).contains(q)
        }
    }
    val filteredSnippets = remember(snippets, q) {
        snippets.filter {
            q.isEmpty() || it.trigger.lowercase(Locale.getDefault()).contains(q) ||
                it.expansion.lowercase(Locale.getDefault()).contains(q)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
            .padding(top = 14.dp)
    ) {
        // Header + Add pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Library",
                    style = MaterialTheme.typography.headlineLarge,
                    color = palette.inkPrimary
                )
                val activeCount = if (tab == LibraryTab.DICTIONARY) {
                    dictionary.count { it.enabled }
                } else {
                    snippets.count { it.enabled }
                }
                Text(
                    text = if (tab == LibraryTab.DICTIONARY) {
                        "$activeCount active custom spellings"
                    } else {
                        "$activeCount active voice shortcuts"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.inkSecondary
                )
            }

            Row(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(50), ambientColor = palette.accent.copy(alpha = 0.35f), spotColor = palette.accent.copy(alpha = 0.35f))
                    .clip(RoundedCornerShape(50))
                    .background(Brush.horizontalGradient(listOf(palette.accent, palette.accentLight)))
                    .clickable {
                        if (tab == LibraryTab.DICTIONARY) {
                            editingDict = null
                            showDictSheet = true
                        } else {
                            editingSnippet = null
                            showSnippetSheet = true
                        }
                    }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = VaniIcons.Plus,
                    contentDescription = "Add",
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Add",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Crisp half-sky / half-white segmented pill switch (echoing 07cevq.jpg!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(6.dp, RoundedCornerShape(50), ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
                .clip(RoundedCornerShape(50))
                .background(palette.glassStrong)
                .border(1.dp, palette.border, RoundedCornerShape(50))
                .padding(4.dp)
        ) {
            LibrarySegmentButton(
                label = "Dictionary",
                count = dictionary.size,
                selected = tab == LibraryTab.DICTIONARY,
                onClick = { tab = LibraryTab.DICTIONARY },
                modifier = Modifier.weight(1f)
            )
            LibrarySegmentButton(
                label = "Snippets",
                count = snippets.size,
                selected = tab == LibraryTab.SNIPPETS,
                onClick = { tab = LibraryTab.SNIPPETS },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(12.dp))

        GlassSearchField(
            value = search,
            onValueChange = { search = it },
            placeholder = if (tab == LibraryTab.DICTIONARY) "Search custom words…" else "Search snippet triggers…"
        )

        Spacer(Modifier.height(14.dp))

        val isEmpty = if (tab == LibraryTab.DICTIONARY) filteredDict.isEmpty() else filteredSnippets.isEmpty()
        if (isEmpty) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(bottom = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CuteCloudMascot(phase = DictationPhase.IDLE, size = 88.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = if (tab == LibraryTab.DICTIONARY) "No words yet" else "No snippets yet",
                        style = MaterialTheme.typography.titleLarge,
                        color = palette.inkPrimary
                    )
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = if (tab == LibraryTab.DICTIONARY) {
                            "Teach VaniFlow names, acronyms, and tech terms."
                        } else {
                            "Say a short trigger to expand full emails or addresses."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.inkSecondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 2.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (tab == LibraryTab.DICTIONARY) {
                    items(filteredDict, key = { it.id }) { entry ->
                        DictionaryCard(
                            entry = entry,
                            onToggle = { onToggleDictionary(entry.id) },
                            onEdit = {
                                editingDict = entry
                                showDictSheet = true
                            },
                            onDelete = { deleteConfirmId = entry.id }
                        )
                    }
                } else {
                    items(filteredSnippets, key = { it.id }) { snippet ->
                        SnippetCard(
                            snippet = snippet,
                            onToggle = { onToggleSnippet(snippet.id) },
                            onEdit = {
                                editingSnippet = snippet
                                showSnippetSheet = true
                            },
                            onDelete = { deleteConfirmId = snippet.id }
                        )
                    }
                }
            }
        }
    }

    if (showDictSheet) {
        DictionaryEditorSheet(
            initial = editingDict,
            onSave = { spoken, preferred ->
                val item = DictionaryEntry(
                    id = editingDict?.id ?: UUID.randomUUID().toString(),
                    spoken = spoken.trim(),
                    preferred = preferred.trim(),
                    enabled = editingDict?.enabled ?: true
                )
                onUpsertDictionary(item)
                showDictSheet = false
            },
            onDismiss = { showDictSheet = false }
        )
    }

    if (showSnippetSheet) {
        SnippetEditorSheet(
            initial = editingSnippet,
            onSave = { trigger, expansion ->
                val item = VoiceSnippet(
                    id = editingSnippet?.id ?: UUID.randomUUID().toString(),
                    trigger = trigger.trim(),
                    expansion = expansion.trim(),
                    enabled = editingSnippet?.enabled ?: true
                )
                onUpsertSnippet(item)
                showSnippetSheet = false
            },
            onDismiss = { showSnippetSheet = false }
        )
    }

    deleteConfirmId?.let { id ->
        AlertDialog(
            onDismissRequest = { deleteConfirmId = null },
            containerColor = if (palette.isDark) palette.elevated else Color.White,
            title = {
                Text(
                    if (tab == LibraryTab.DICTIONARY) "Remove word?" else "Remove snippet?",
                    color = palette.inkPrimary
                )
            },
            text = {
                Text("This item will be removed from your local library.", color = palette.inkSecondary)
            },
            confirmButton = {
                TextButton(onClick = {
                    if (tab == LibraryTab.DICTIONARY) onDeleteDictionary(id) else onDeleteSnippet(id)
                    deleteConfirmId = null
                }) {
                    Text("Delete", color = palette.error, fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmId = null }) {
                    Text("Cancel", color = palette.inkSecondary)
                }
            }
        )
    }
}

@Composable
private fun LibrarySegmentButton(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = VaniTheme.palette
    val textColor by animateColorAsState(
        targetValue = if (selected) Color.White else palette.inkSecondary,
        animationSpec = tween(200),
        label = "segText"
    )
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .then(
                if (selected) {
                    Modifier.background(Brush.horizontalGradient(listOf(palette.accent, palette.accentLight)))
                } else {
                    Modifier.background(Color.Transparent)
                }
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                ),
                color = textColor
            )
            Text(
                text = "$count",
                style = VaniMonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White.copy(alpha = 0.85f) else palette.inkTertiary
            )
        }
    }
}

@Composable
private fun DictionaryCard(
    entry: DictionaryEntry,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(22.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (entry.enabled) 1f else 0.6f)
            .shadow(if (palette.isDark) 3.dp else 8.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    text = entry.spoken,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Icon(
                    imageVector = VaniIcons.ArrowRight,
                    contentDescription = "becomes",
                    tint = palette.accent,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.preferred,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = VaniIcons.Trash,
                    contentDescription = "Delete word",
                    tint = palette.inkTertiary,
                    modifier = Modifier.size(15.dp)
                )
            }
            Switch(
                checked = entry.enabled,
                onCheckedChange = { onToggle() },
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
}

@Composable
private fun SnippetCard(
    snippet: VoiceSnippet,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = VaniTheme.palette
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (snippet.enabled) 1f else 0.6f)
            .shadow(if (palette.isDark) 3.dp else 8.dp, shape, ambientColor = palette.shadowColor, spotColor = palette.shadowColor)
            .clip(shape)
            .background(palette.glassStrong)
            .border(1.dp, palette.border, shape)
            .clickable(onClick = onEdit)
            .padding(horizontal = 16.dp, vertical = 13.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(palette.skyTint)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "“${snippet.trigger}”",
                    style = VaniMonoStyle.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                    color = palette.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onDelete),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = VaniIcons.Trash,
                        contentDescription = "Delete snippet",
                        tint = palette.inkTertiary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Switch(
                    checked = snippet.enabled,
                    onCheckedChange = { onToggle() },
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
        Spacer(Modifier.height(6.dp))
        Text(
            text = snippet.expansion,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkPrimary,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DictionaryEditorSheet(
    initial: DictionaryEntry?,
    onSave: (spoken: String, preferred: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VaniTheme.palette
    var spoken by remember { mutableStateOf(initial?.spoken ?: "") }
    var preferred by remember { mutableStateOf(initial?.preferred ?: "") }
    val valid = spoken.isNotBlank() && preferred.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (palette.isDark) palette.elevated else Color(0xFFF9FCFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Add custom word" else "Edit custom word",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary
            )
            OutlinedTextField(
                value = spoken,
                onValueChange = { spoken = it },
                label = { Text("Spoken phrase") },
                placeholder = { Text("e.g. vani flow") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = preferred,
                onValueChange = { preferred = it },
                label = { Text("Preferred form") },
                placeholder = { Text("e.g. VaniFlow") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onSave(spoken, preferred) },
                enabled = valid,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.navyCta,
                    contentColor = palette.onNavyCta
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save word", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SnippetEditorSheet(
    initial: VoiceSnippet?,
    onSave: (trigger: String, expansion: String) -> Unit,
    onDismiss: () -> Unit
) {
    val palette = VaniTheme.palette
    var trigger by remember { mutableStateOf(initial?.trigger ?: "") }
    var expansion by remember { mutableStateOf(initial?.expansion ?: "") }
    val valid = trigger.isNotBlank() && expansion.isNotBlank()

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = if (palette.isDark) palette.elevated else Color(0xFFF9FCFF),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (initial == null) "Add voice snippet" else "Edit voice snippet",
                style = MaterialTheme.typography.titleLarge,
                color = palette.inkPrimary
            )
            OutlinedTextField(
                value = trigger,
                onValueChange = { trigger = it },
                label = { Text("Trigger phrase") },
                placeholder = { Text("e.g. my email") },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = expansion,
                onValueChange = { expansion = it },
                label = { Text("Expands to") },
                placeholder = { Text("Type the full text or link…") },
                minLines = 3,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedContainerColor = palette.surface,
                    unfocusedContainerColor = palette.surface
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
            Button(
                onClick = { onSave(trigger, expansion) },
                enabled = valid,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.navyCta,
                    contentColor = palette.onNavyCta
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
            ) {
                Text("Save snippet", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
