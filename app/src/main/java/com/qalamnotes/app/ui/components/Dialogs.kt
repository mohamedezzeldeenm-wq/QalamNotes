package com.qalamnotes.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.qalamnotes.app.core.i18n.LocalStrings
import com.qalamnotes.app.core.theme.FolderColors
import com.qalamnotes.app.data.local.FolderEntity
import com.qalamnotes.app.data.local.NoteEntity
import com.qalamnotes.app.data.local.TagEntity
import com.qalamnotes.app.data.model.PageTemplate
import com.qalamnotes.app.data.model.PaperColor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CreateFolderDialog(
    onConfirm: (name: String, colorHex: String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var name by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(FolderColors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.newFolder) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(s.folderName) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FolderColors.forEach { hex ->
                        val c = Color(android.graphics.Color.parseColor(hex))
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (selectedColor == hex) 3.dp else 0.dp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onConfirm(name.trim(), selectedColor) },
                enabled = name.isNotBlank()
            ) { Text(s.create) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TemplateAndPaperDialog(
    currentTemplate: PageTemplate,
    currentPaperHex: String,
    onSelectTemplate: (PageTemplate) -> Unit,
    onSelectPaperColor: (PaperColor) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.pageStyle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(s.paperColor, style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    PaperColor.entries.forEach { pc ->
                        val color = Color(android.graphics.Color.parseColor(pc.hex))
                        val isSelected = currentPaperHex.equals(pc.hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(color)
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline,
                                    shape = CircleShape
                                )
                                .clickable { onSelectPaperColor(pc) }
                        )
                    }
                }

                Text(s.templates, style = MaterialTheme.typography.titleMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PageTemplate.entries.forEach { tpl ->
                        val label = when (tpl) {
                            PageTemplate.BLANK -> if (s.isRtl) "فارغ" else "Blank"
                            PageTemplate.LINED -> if (s.isRtl) "مسطر" else "Lined"
                            PageTemplate.WIDE_LINED -> if (s.isRtl) "مسطر واسع" else "Wide"
                            PageTemplate.GRID -> if (s.isRtl) "مربعات" else "Grid"
                            PageTemplate.DOTTED -> if (s.isRtl) "منقط" else "Dotted"
                            PageTemplate.CORNELL -> if (s.isRtl) "كورنيل" else "Cornell"
                            PageTemplate.WEEKLY_PLANNER -> if (s.isRtl) "أسبوعي" else "Weekly"
                            PageTemplate.TO_DO -> if (s.isRtl) "مهام" else "To-Do"
                            PageTemplate.MUSIC -> if (s.isRtl) "موسيقى" else "Music"
                        }
                        FilterChip(
                            selected = tpl == currentTemplate,
                            onClick = { onSelectTemplate(tpl) },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.done) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ManageTagsDialog(
    currentTags: List<TagEntity>,
    allTags: List<TagEntity>,
    onAddTag: (String) -> Unit,
    onRemoveTag: (TagEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    var input by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.manageTags) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        placeholder = { Text(s.addTag) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (input.isNotBlank()) {
                            onAddTag(input.trim())
                            input = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, s.addTag)
                    }
                }
                if (currentTags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        currentTags.forEach { tag ->
                            InputChip(
                                selected = true,
                                onClick = { onRemoveTag(tag) },
                                label = { Text("#${tag.name}") },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Close, null, modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }
                val suggestions = allTags.filterNot { a -> currentTags.any { it.id == a.id } }
                if (suggestions.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        suggestions.take(10).forEach { sug ->
                            FilterChip(
                                selected = false,
                                onClick = { onAddTag(sug.name) },
                                label = { Text("+ #${sug.name}") }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.done) }
        }
    )
}

@Composable
fun MoveToFolderDialog(
    folders: List<FolderEntity>,
    currentFolderId: String?,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.moveToFolder) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = { onSelect(null) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (currentFolderId == null) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Folder, null)
                        Spacer(Modifier.width(10.dp))
                        Text(s.uncategorized)
                    }
                }
                folders.forEach { folder ->
                    val tint = runCatching {
                        Color(android.graphics.Color.parseColor(folder.colorHex))
                    }.getOrDefault(MaterialTheme.colorScheme.primary)
                    Surface(
                        onClick = { onSelect(folder.id) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (currentFolderId == folder.id) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, null, tint = tint)
                            Spacer(Modifier.width(10.dp))
                            Text(folder.name)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun OcrResultDialog(
    text: String,
    isLoading: Boolean,
    onInsert: (String) -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.ocrResultTitle) },
        text = {
            when {
                isLoading -> Text(s.ocrProcessing)
                text.isBlank() -> Text(s.ocrNoText)
                else -> Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodyLarge)
                }
            }
        },
        confirmButton = {
            if (!isLoading && text.isNotBlank()) {
                Button(onClick = { onInsert(text) }) { Text(s.insertToNote) }
            } else {
                TextButton(onClick = onDismiss) { Text(s.ok) }
            }
        },
        dismissButton = {
            if (!isLoading && text.isNotBlank()) {
                OutlinedButton(onClick = { onCopy(text) }) { Text(s.copyText) }
            } else {
                TextButton(onClick = onDismiss) { Text(s.close) }
            }
        }
    )
}

@Composable
fun NoteInfoDialog(
    note: NoteEntity,
    strokeCount: Int,
    onDismiss: () -> Unit
) {
    val s = LocalStrings.current
    val sdf = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()) }
    val wordCount = note.bodyText.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(s.noteInfo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoRow(s.createdAt, sdf.format(Date(note.createdAt)))
                InfoRow(s.updatedAt, sdf.format(Date(note.updatedAt)))
                InfoRow(s.words, wordCount.toString())
                InfoRow(s.strokes, strokeCount.toString())
                InfoRow("Pages", note.pageCount.toString())
                InfoRow("Sync", note.syncStatus)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(s.ok) } }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
