package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.NoteCategory
import com.example.data.NoteEntry
import com.example.data.UiState
import com.example.ui.theme.AquaAmber
import com.example.ui.theme.AquaCyan
import com.example.ui.theme.AquaIndigo
import com.example.ui.theme.AquaMint
import com.example.ui.underwater.UnderwaterActionPill
import com.example.ui.underwater.UnderwaterCard
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private fun formatNoteDate(epochDay: Long): String {
    val today = LocalDate.now().toEpochDay()
    return when (epochDay) {
        today -> "Today"
        today - 1 -> "Yesterday"
        today + 1 -> "Tomorrow"
        else -> LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy"))
    }
}

@Composable
fun NotebookScreen(
    notesState: UiState<List<NoteEntry>>,
    onSaveNote: (String?, String, String, NoteCategory, Long, Boolean, Boolean) -> Unit,
    onToggleReminder: (NoteEntry) -> Unit,
    onDeleteNote: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by remember { mutableStateOf("") }
    var categoryFilter by remember { mutableStateOf<NoteCategory?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<NoteEntry?>(null) }

    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(allNotes, searchQuery, categoryFilter) {
        val q = searchQuery.trim().lowercase()
        allNotes.filter { note ->
            val catOk = categoryFilter == null || note.categoryEnum() == categoryFilter
            val queryOk = q.isEmpty() ||
                note.title.lowercase().contains(q) ||
                note.content.lowercase().contains(q)
            catOk && queryOk
        }
    }
    val groupedByDate = remember(filtered) {
        filtered.groupBy { it.dateEpochDay }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Personal Notebook",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Daily notes, workout logs & reminders",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                UnderwaterActionPill(
                    label = "New Note",
                    icon = Icons.Rounded.Add,
                    selected = true,
                    accentColor = AquaIndigo,
                    testTag = "add_note_button",
                    onClick = {
                        editingNote = null
                        showNoteDialog = true
                    }
                )
            }
        }

        item {
            Box(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notes & reminders...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth().testTag("notebook_search_input")
                )
            }
        }

        item {
            LazyRow(
                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    UnderwaterActionPill(
                        label = "All",
                        selected = categoryFilter == null,
                        accentColor = AquaIndigo,
                        onClick = { categoryFilter = null }
                    )
                }
                items(NoteCategory.entries) { cat ->
                    UnderwaterActionPill(
                        label = cat.label,
                        selected = categoryFilter == cat,
                        accentColor = AquaIndigo,
                        onClick = { categoryFilter = cat }
                    )
                }
            }
        }

        when (notesState) {
            is UiState.Loading -> {
                item { CircularProgressIndicator() }
            }
            is UiState.Error -> {
                item {
                    UnderwaterCard(modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()) {
                        Text(notesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    item {
                        UnderwaterCard(
                            onClick = {
                                editingNote = null
                                showNoteDialog = true
                            },
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Rounded.EditNote, contentDescription = null, tint = AquaIndigo, modifier = Modifier.size(38.dp))
                                Spacer(modifier = Modifier.height(8.dp))
                                Text("No matching entries", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap New Note to write a daily reflection, workout note, or reminder.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    groupedByDate.forEach { (epochDay, dayNotes) ->
                        item(key = "header_$epochDay") {
                            Text(
                                text = formatNoteDate(epochDay),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .widthIn(max = 680.dp)
                                    .fillMaxWidth()
                                    .padding(top = 4.dp)
                            )
                        }
                        items(dayNotes, key = { it.id }) { note ->
                            val badgeColor = when (note.categoryEnum()) {
                                NoteCategory.DAILY -> AquaIndigo
                                NoteCategory.WORKOUT -> AquaCyan
                                NoteCategory.REMINDER -> AquaAmber
                            }
                            UnderwaterCard(
                                onClick = {
                                    editingNote = note
                                    showNoteDialog = true
                                },
                                testTag = "note_card_${note.id}",
                                modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        if (note.categoryEnum() == NoteCategory.REMINDER) {
                                            IconButton(onClick = { onToggleReminder(note) }) {
                                                Icon(
                                                    imageVector = if (note.reminderCompleted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                    contentDescription = "Toggle reminder",
                                                    tint = if (note.reminderCompleted) AquaMint else AquaAmber
                                                )
                                            }
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = note.categoryEnum().label.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = badgeColor
                                                )
                                                if (note.pinned) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Icon(
                                                        imageVector = Icons.Rounded.PushPin,
                                                        contentDescription = "Pinned",
                                                        tint = badgeColor,
                                                        modifier = Modifier.size(14.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = note.title,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                            if (note.content.isNotBlank()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = note.content,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    IconButton(onClick = { onDeleteNote(note.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        NoteEditorDialog(
            initial = editingNote,
            onDismiss = { showNoteDialog = false },
            onSave = { title, content, cat, day, pinned ->
                onSaveNote(
                    editingNote?.id,
                    title,
                    content,
                    cat,
                    day,
                    pinned,
                    editingNote?.reminderCompleted ?: false
                )
                showNoteDialog = false
            }
        )
    }
}

@Composable
private fun NoteEditorDialog(
    initial: NoteEntry?,
    onDismiss: () -> Unit,
    onSave: (String, String, NoteCategory, Long, Boolean) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var content by remember { mutableStateOf(initial?.content ?: "") }
    var category by remember { mutableStateOf(initial?.categoryEnum() ?: NoteCategory.DAILY) }
    var epochDay by remember { mutableLongStateOf(initial?.dateEpochDay ?: LocalDate.now().toEpochDay()) }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "New Notebook Entry" else "Edit Note") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                    NoteCategory.entries.forEach { cat ->
                        UnderwaterActionPill(
                            label = cat.label,
                            selected = category == cat,
                            accentColor = AquaIndigo,
                            onClick = { category = cat },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title") },
                    placeholder = { Text("Entry title...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("note_title_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = { epochDay -= 1 }) { Text("< Prev") }
                    Text(formatNoteDate(epochDay), style = MaterialTheme.typography.labelLarge)
                    TextButton(onClick = { epochDay += 1 }) { Text("Next >") }
                }
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Content") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth().testTag("note_content_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Pin to top")
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title.ifBlank { "${category.label} Note" }, content, category, epochDay, pinned) },
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
