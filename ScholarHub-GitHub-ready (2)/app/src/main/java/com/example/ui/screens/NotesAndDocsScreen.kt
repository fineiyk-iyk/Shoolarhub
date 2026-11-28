package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.ImportantDocument
import com.example.data.model.PersonalNote
import com.example.ui.components.*

@Composable
fun NotesAndDocsScreen(
    courses: List<Course>,
    notes: List<PersonalNote>,
    documents: List<ImportantDocument>,
    onSaveNote: (PersonalNote) -> Unit,
    onDeleteNote: (String) -> Unit,
    onSaveDocument: (ImportantDocument) -> Unit,
    onDeleteDocument: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var editingNote by remember { mutableStateOf<PersonalNote?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }
    var showDocDialog by remember { mutableStateOf(false) }

    var pickedDocUri by remember { mutableStateOf("") }
    var pickedDocName by remember { mutableStateOf("") }

    val docPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {}
            pickedDocUri = uri.toString()
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0 && cursor.moveToFirst()) pickedDocName = cursor.getString(idx)
            }
            if (pickedDocName.isBlank()) pickedDocName = uri.lastPathSegment ?: "document"
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Study Notes") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Document Vault") })
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    SearchInputField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = if (selectedTab == 0) "Search notes by title, course or content..." else "Search documents..."
                    )
                }
                FilledIconButton(onClick = {
                    if (selectedTab == 0) {
                        editingNote = null
                        showNoteDialog = true
                    } else {
                        pickedDocUri = ""
                        pickedDocName = ""
                        showDocDialog = true
                    }
                }) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add item")
                }
            }
        }

        if (selectedTab == 0) {
            val filteredNotes = notes.filter {
                searchQuery.isBlank() || it.title.contains(searchQuery, true) ||
                    it.content.contains(searchQuery, true) || it.courseCode.contains(searchQuery, true)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredNotes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.EditNote,
                            title = "No Study Notes Yet",
                            message = "Create personal notes organized by course to review before exams.",
                            actionLabel = "Create Note",
                            onAction = { editingNote = null; showNoteDialog = true }
                        )
                    }
                } else {
                    items(filteredNotes, key = { it.id }) { note ->
                        ScholarCard(onClick = { editingNote = note; showNoteDialog = true }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(
                                    note.courseCode.ifBlank { "GENERAL" },
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Row {
                                    IconButton(onClick = { editingNote = note; showNoteDialog = true }) {
                                        Icon(Icons.Rounded.Edit, contentDescription = "Edit note")
                                    }
                                    IconButton(onClick = { onDeleteNote(note.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete note")
                                    }
                                }
                            }
                            Text(note.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(note.content, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            val filteredDocs = documents.filter {
                searchQuery.isBlank() || it.title.contains(searchQuery, true) || it.category.contains(searchQuery, true)
            }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredDocs.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.FolderSpecial,
                            title = "No Academic Documents Stored",
                            message = "Keep admission letters, fee receipts, and course forms organized safely.",
                            actionLabel = "Add Document",
                            onAction = { showDocDialog = true }
                        )
                    }
                } else {
                    items(filteredDocs, key = { it.id }) { doc ->
                        ScholarCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(doc.category, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                IconButton(onClick = { onDeleteDocument(doc.id) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete document")
                                }
                            }
                            Text(doc.title, style = MaterialTheme.typography.titleMedium)
                            Text(doc.fileName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (doc.notes.isNotBlank()) Text(doc.notes, style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                OutlinedButton(onClick = {
                                    try {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            data = Uri.parse(doc.fileUri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(intent)
                                    } catch (_: Exception) {}
                                }) {
                                    Text("Open File")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        var title by remember(editingNote) { mutableStateOf(editingNote?.title.orEmpty()) }
        var content by remember(editingNote) { mutableStateOf(editingNote?.content.orEmpty()) }
        var courseCode by remember(editingNote) { mutableStateOf(editingNote?.courseCode ?: courses.firstOrNull()?.courseCode.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text(if (editingNote == null) "New Study Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(courseCode, { courseCode = it }, label = { Text("Course Code (optional)") }, singleLine = true)
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(content, { content = it }, label = { Text("Note Content") }, minLines = 4)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSaveNote(
                            (editingNote ?: PersonalNote()).copy(
                                courseCode = courseCode.uppercase(),
                                title = title,
                                content = content
                            )
                        )
                        showNoteDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } }
        )
    }

    if (showDocDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Admission") }
        var notesTxt by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showDocDialog = false },
            title = { Text("Store Important Document") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Document Title") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Admission", "Receipt", "Transcript").forEach { cat ->
                            FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                        }
                    }
                    OutlinedButton(onClick = { docPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.AttachFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(pickedDocName.ifBlank { "Select File from Device" })
                    }
                    OutlinedTextField(notesTxt, { notesTxt = it }, label = { Text("Notes") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank() && pickedDocUri.isNotBlank()) {
                        onSaveDocument(
                            ImportantDocument(
                                title = title,
                                category = category,
                                fileName = pickedDocName,
                                fileUri = pickedDocUri,
                                notes = notesTxt
                            )
                        )
                        showDocDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showDocDialog = false }) { Text("Cancel") } }
        )
    }
}
