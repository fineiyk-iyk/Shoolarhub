package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Course
import com.example.data.model.ReadingTracker
import com.example.domain.ReminderScheduler
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun ReadingTrackerScreen(
    courses: List<Course>,
    trackers: List<ReadingTracker>,
    onSaveTracker: (ReadingTracker) -> Unit,
    onUpdateProgress: (ReadingTracker, Int, Int, Int) -> Unit,
    onDeleteTracker: (String) -> Unit
) {
    val context = LocalContext.current
    var showCreateDialog by remember { mutableStateOf(false) }
    var goalFilter by remember { mutableStateOf("ALL") } // ALL, DAILY, WEEKLY
    var logTarget by remember { mutableStateOf<ReadingTracker?>(null) }

    val totalPagesRead = remember(trackers) { trackers.sumOf { it.completedPages } }
    val totalMinutes = remember(trackers) { trackers.sumOf { it.minutesSpent } }
    val completedGoals = remember(trackers) { trackers.count { it.status == "COMPLETED" } }

    val filtered = trackers.filter { goalFilter == "ALL" || it.goalType == goalFilter }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Rounded.Add, contentDescription = "New reading goal")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader("Reading & Study Tracker", "Track pages, chapters, study minutes & goals")
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ScholarCard(modifier = Modifier.weight(1f)) {
                        Text("Pages Read", style = MaterialTheme.typography.labelMedium)
                        Text("$totalPagesRead", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    ScholarCard(modifier = Modifier.weight(1f)) {
                        Text("Study Mins", style = MaterialTheme.typography.labelMedium)
                        Text("$totalMinutes", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    }
                    ScholarCard(modifier = Modifier.weight(1f)) {
                        Text("Completed", style = MaterialTheme.typography.labelMedium)
                        Text("$completedGoals/${trackers.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = EmeraldSuccess)
                    }
                }
            }

            if (trackers.isNotEmpty()) {
                item {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    val goldColor = AcademicGold
                    ScholarCard {
                        Text("Goal Completion Overview", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(10.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        ) {
                            val itemsToPlot = trackers.take(6)
                            val barWidth = (size.width / (itemsToPlot.size * 2f)).coerceAtMost(48f)
                            val spacing = size.width / itemsToPlot.size
                            itemsToPlot.forEachIndexed { idx, tr ->
                                val ratio = (tr.progressPercentage / 100f).coerceIn(0.04f, 1f)
                                val barHeight = size.height * ratio
                                val x = idx * spacing + (spacing - barWidth) / 2f
                                drawRoundRect(
                                    color = if (tr.status == "COMPLETED") goldColor else primaryColor,
                                    topLeft = Offset(x, size.height - barHeight),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = CornerRadius(10f, 10f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("ALL" to "All", "DAILY" to "Daily", "WEEKLY" to "Weekly").forEach { (key, label) ->
                        FilterChip(
                            selected = goalFilter == key,
                            onClick = { goalFilter = key },
                            label = { Text(label) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoStories,
                        title = "No Reading Goals Yet",
                        message = "Create a daily or weekly reading target to build consistent study habits.",
                        actionLabel = "Add Reading Goal",
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { tr ->
                    ScholarCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(
                                "${tr.courseCode.ifBlank { "GENERAL" }} • ${tr.goalType}",
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            StatusBadge(
                                tr.status,
                                if (tr.status == "COMPLETED") EmeraldContainer else AmberContainer,
                                if (tr.status == "COMPLETED") EmeraldSuccess else AmberWarning
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(tr.readingTitle, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { tr.progressPercentage / 100f },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${tr.completedPages}/${tr.targetPages} pages (${tr.progressPercentage}%) • ${tr.completedChapters} chapters • ${tr.minutesSpent} mins • Due ${tr.targetDate}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                            IconButton(onClick = {
                                ReminderScheduler.scheduleReminder(
                                    context = context,
                                    requestCode = tr.id.hashCode(),
                                    triggerAtMillis = System.currentTimeMillis() + 60_000L,
                                    title = "Study Reminder: ${tr.readingTitle}",
                                    message = "Target: ${tr.targetPages} pages (${tr.completedPages} done)."
                                )
                            }) {
                                Icon(Icons.Rounded.AlarmAdd, contentDescription = "Set study reminder")
                            }
                            IconButton(onClick = { onDeleteTracker(tr.id) }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete goal")
                            }
                            if (tr.status != "COMPLETED") {
                                OutlinedButton(onClick = {
                                    onUpdateProgress(tr, tr.targetPages, 15, tr.completedChapters + 1)
                                }) {
                                    Text("Complete")
                                }
                            }
                            Button(onClick = { logTarget = tr }) {
                                Text("Log Progress")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var targetPages by remember { mutableStateOf("30") }
        var targetDate by remember { mutableStateOf("2026-12-05") }
        var goalType by remember { mutableStateOf("DAILY") }
        val selectedCourse = courses.firstOrNull()

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Reading Goal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Topic / Book Chapter") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = goalType == "DAILY", onClick = { goalType = "DAILY" }, label = { Text("Daily") })
                        FilterChip(selected = goalType == "WEEKLY", onClick = { goalType = "WEEKLY" }, label = { Text("Weekly") })
                    }
                    OutlinedTextField(targetPages, { targetPages = it }, label = { Text("Target Pages") }, singleLine = true)
                    OutlinedTextField(targetDate, { targetDate = it }, label = { Text("Target Date (YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val pages = targetPages.toIntOrNull() ?: 20
                    if (title.isNotBlank() && pages > 0) {
                        onSaveTracker(
                            ReadingTracker(
                                courseId = selectedCourse?.id.orEmpty(),
                                courseCode = selectedCourse?.courseCode.orEmpty(),
                                readingTitle = title,
                                goalType = goalType,
                                targetPages = pages,
                                targetDate = targetDate
                            )
                        )
                        showCreateDialog = false
                    }
                }) { Text("Save Goal") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") } }
        )
    }

    logTarget?.let { tr ->
        var pagesStr by remember(tr.id) { mutableStateOf(tr.completedPages.toString()) }
        var minsStr by remember(tr.id) { mutableStateOf("30") }
        var chaptersStr by remember(tr.id) { mutableStateOf(tr.completedChapters.toString()) }
        AlertDialog(
            onDismissRequest = { logTarget = null },
            title = { Text("Log Reading: ${tr.readingTitle}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(pagesStr, { pagesStr = it }, label = { Text("Total Completed Pages (/${tr.targetPages})") }, singleLine = true)
                    OutlinedTextField(minsStr, { minsStr = it }, label = { Text("Minutes Read This Session") }, singleLine = true)
                    OutlinedTextField(chaptersStr, { chaptersStr = it }, label = { Text("Completed Chapters") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateProgress(
                        tr,
                        pagesStr.toIntOrNull() ?: tr.completedPages,
                        minsStr.toIntOrNull() ?: 0,
                        chaptersStr.toIntOrNull() ?: tr.completedChapters
                    )
                    logTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { logTarget = null }) { Text("Cancel") } }
        )
    }
}
