package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun CalendarAndAttendanceScreen(
    lectures: List<Lecture>,
    examinations: List<Examination>,
    assignments: List<Assignment>,
    calendarEvents: List<CalendarEvent>,
    attendanceRecords: List<AttendanceRecord>,
    onSaveCalendarEvent: (CalendarEvent) -> Unit,
    onDeleteCalendarEvent: (String) -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddEventDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Academic Calendar") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Attendance Tracker") })
        }

        if (selectedTab == 0) {
            val combinedEvents = remember(lectures, examinations, assignments, calendarEvents) {
                buildList {
                    examinations.forEach {
                        add(Triple("${it.examDate} ${it.startTime}", "EXAM: ${it.courseCode} — ${it.courseTitle}", "${it.building} ${it.hall}"))
                    }
                    assignments.forEach {
                        add(Triple(it.deadline, "ASSIGNMENT DUE: ${it.courseCode} — ${it.title}", "Max ${it.maximumScore} marks"))
                    }
                    lectures.forEach {
                        add(Triple("${it.lectureDate} (${it.dayOfWeek}) ${it.startTime}", "LECTURE: ${it.courseCode}", "${it.building} ${it.hall}"))
                    }
                }
            }

            Scaffold(
                floatingActionButton = {
                    FloatingActionButton(onClick = { showAddEventDialog = true }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add personal event")
                    }
                }
            ) { padding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item { SectionHeader("Personal & School Events", "${calendarEvents.size} custom events") }
                    if (calendarEvents.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.EventNote,
                                title = "No Personal Events",
                                message = "Tap + to add study sessions, registration deadlines, or personal events.",
                                actionLabel = "Add Event",
                                onAction = { showAddEventDialog = true }
                            )
                        }
                    } else {
                        items(calendarEvents, key = { it.id }) { ev ->
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(ev.eventType, MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                    IconButton(onClick = { onDeleteCalendarEvent(ev.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete event")
                                    }
                                }
                                Text(ev.title, style = MaterialTheme.typography.titleMedium)
                                Text("${ev.eventDate} • ${ev.startTime}–${ev.endTime}", style = MaterialTheme.typography.bodySmall)
                                if (ev.description.isNotBlank()) {
                                    Text(ev.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }

                    item { SectionHeader("Unified Academic Timeline", "Exams, deadlines & lectures") }
                    items(combinedEvents) { (whenStr, title, meta) ->
                        ScholarCard {
                            Text(title, style = MaterialTheme.typography.titleSmall)
                            Text("$whenStr • $meta", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            val byCourse = remember(attendanceRecords) { attendanceRecords.groupBy { it.courseCode } }
            val totalClasses = attendanceRecords.size
            val presentCount = attendanceRecords.count { it.attendanceStatus == "PRESENT" || it.attendanceStatus == "EXCUSED" }
            val overallPct = if (totalClasses == 0) 100 else (presentCount * 100) / totalClasses

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    ScholarCard(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)) {
                        Text("Overall Attendance", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "$overallPct% ($presentCount / $totalClasses classes)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(progress = { overallPct / 100f }, modifier = Modifier.fillMaxWidth())
                    }
                }

                if (byCourse.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.HowToReg,
                            title = "No Attendance Logs Yet",
                            message = "Attendance marked by your lecturers will appear here by course."
                        )
                    }
                } else {
                    byCourse.forEach { (code, logs) ->
                        val attended = logs.count { it.attendanceStatus == "PRESENT" || it.attendanceStatus == "EXCUSED" }
                        val missed = logs.count { it.attendanceStatus == "ABSENT" }
                        val pct = (attended * 100) / logs.size
                        item(key = "summary_$code") {
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(code, style = MaterialTheme.typography.titleMedium)
                                    StatusBadge(
                                        "$pct%",
                                        if (pct >= 75) EmeraldContainer else CrimsonContainer,
                                        if (pct >= 75) EmeraldSuccess else CrimsonError
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(4.dp))
                                Text("Attended: $attended • Missed: $missed • Total: ${logs.size}", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }

                    item { SectionHeader("Attendance History") }
                    items(attendanceRecords, key = { it.id }) { rec ->
                        ScholarCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rec.courseCode, style = MaterialTheme.typography.titleSmall)
                                    Text(rec.attendanceDate, style = MaterialTheme.typography.bodySmall)
                                }
                                StatusBadge(
                                    rec.attendanceStatus,
                                    if (rec.attendanceStatus == "ABSENT") CrimsonContainer else EmeraldContainer,
                                    if (rec.attendanceStatus == "ABSENT") CrimsonError else EmeraldSuccess
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddEventDialog) {
        var title by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var date by remember { mutableStateOf("2026-12-01") }
        var start by remember { mutableStateOf("10:00") }
        var end by remember { mutableStateOf("11:30") }
        var type by remember { mutableStateOf("PERSONAL") }
        AlertDialog(
            onDismissRequest = { showAddEventDialog = false },
            title = { Text("Add Calendar Event") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Event Title") }, singleLine = true)
                    OutlinedTextField(date, { date = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(start, { start = it }, label = { Text("Start") }, modifier = Modifier.weight(1f), singleLine = true)
                        OutlinedTextField(end, { end = it }, label = { Text("End") }, modifier = Modifier.weight(1f), singleLine = true)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("PERSONAL", "REGISTRATION", "SCHOOL_EVENT").forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.replace("_", " ")) })
                        }
                    }
                    OutlinedTextField(desc, { desc = it }, label = { Text("Notes") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        onSaveCalendarEvent(
                            CalendarEvent(
                                title = title,
                                description = desc,
                                eventDate = date,
                                startTime = start,
                                endTime = end,
                                eventType = type
                            )
                        )
                        showAddEventDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddEventDialog = false }) { Text("Cancel") } }
        )
    }
}
