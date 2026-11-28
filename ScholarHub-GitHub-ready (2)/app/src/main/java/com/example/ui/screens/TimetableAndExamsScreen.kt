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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Examination
import com.example.data.model.Lecture
import com.example.data.model.UserProfile
import com.example.domain.ReminderScheduler
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun TimetableAndExamsScreen(
    profile: UserProfile,
    lectures: List<Lecture>,
    examinations: List<Examination>,
    onScheduleExamReminder: (Examination) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var lectureViewMode by remember { mutableStateOf("WEEKLY") } // TODAY, WEEKLY, MONTHLY
    var searchQuery by remember { mutableStateOf("") }
    var examFilter by remember { mutableStateOf("UPCOMING") } // UPCOMING, PAST
    var reminderMessage by remember { mutableStateOf<String?>(null) }

    val todayDayName = remember {
        SimpleDateFormat("EEEE", Locale.ENGLISH).format(Date())
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Lecture Timetable") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Examinations") })
        }

        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SearchInputField(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = if (selectedTab == 0) "Search course, lecturer, building, or hall..." else "Search exam code, hall, seat..."
            )
            if (selectedTab == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("TODAY" to "Today ($todayDayName)", "WEEKLY" to "Weekly", "MONTHLY" to "Monthly").forEach { (key, label) ->
                        FilterChip(
                            selected = lectureViewMode == key,
                            onClick = { lectureViewMode = key },
                            label = { Text(label) }
                        )
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = examFilter == "UPCOMING",
                        onClick = { examFilter = "UPCOMING" },
                        label = { Text("Upcoming Exams") }
                    )
                    FilterChip(
                        selected = examFilter == "PAST",
                        onClick = { examFilter = "PAST" },
                        label = { Text("Past Exams") }
                    )
                }
            }

            if (reminderMessage != null) {
                Text(
                    text = reminderMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = EmeraldSuccess
                )
            }
        }

        if (selectedTab == 0) {
            val filteredLectures = remember(lectures, lectureViewMode, searchQuery, todayDayName) {
                lectures.filter { lec ->
                    val matchesSearch = searchQuery.isBlank() ||
                        lec.courseCode.contains(searchQuery, true) ||
                        lec.courseTitle.contains(searchQuery, true) ||
                        lec.lecturerName.contains(searchQuery, true) ||
                        lec.building.contains(searchQuery, true) ||
                        lec.hall.contains(searchQuery, true)
                    val matchesMode = when (lectureViewMode) {
                        "TODAY" -> lec.dayOfWeek.equals(todayDayName, ignoreCase = true)
                        else -> true
                    }
                    matchesSearch && matchesMode
                }
            }

            val dayOrder = listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
            val grouped = remember(filteredLectures) {
                filteredLectures.groupBy { it.dayOfWeek }
                    .toSortedMap(compareBy { dayOrder.indexOf(it).let { idx -> if (idx == -1) 99 else idx } })
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredLectures.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.Schedule,
                            title = "No Lectures Found",
                            message = "Published lecture schedules with halls and times will appear here."
                        )
                    }
                } else {
                    grouped.forEach { (day, dayLectures) ->
                        item(key = "header_$day") {
                            SectionHeader(
                                title = day,
                                subtitle = "${dayLectures.size} scheduled lecture(s)"
                            )
                        }
                        items(dayLectures.sortedBy { it.startTime }, key = { it.id }) { lec ->
                            val (bg, fg) = when (lec.status) {
                                "CANCELLED" -> CrimsonContainer to CrimsonError
                                "RESCHEDULED" -> AmberContainer to AmberWarning
                                else -> EmeraldContainer to EmeraldSuccess
                            }
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    StatusBadge(lec.courseCode, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    StatusBadge(lec.status, bg, fg)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(lec.courseTitle, style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Time: ${lec.startTime} – ${lec.endTime} (${lec.lectureDate})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    "Venue: ${lec.building}, ${lec.hall} ${if (lec.roomNumber.isNotBlank()) "Room ${lec.roomNumber}" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Lecturer: ${lec.lecturerName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    OutlinedButton(onClick = {
                                        ReminderScheduler.scheduleReminder(
                                            context = context,
                                            requestCode = lec.id.hashCode(),
                                            triggerAtMillis = System.currentTimeMillis() + 60_000L,
                                            title = "Lecture Reminder: ${lec.courseCode}",
                                            message = "${lec.courseTitle} at ${lec.building}, ${lec.hall} (${lec.startTime})"
                                        )
                                        reminderMessage = "Personal lecture reminder set for ${lec.courseCode}"
                                    }) {
                                        Icon(Icons.Rounded.AlarmAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Remind Me")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val nowMs = System.currentTimeMillis()
            val filteredExams = remember(examinations, examFilter, searchQuery, nowMs) {
                examinations.filter { exam ->
                    val isUpcoming = exam.examEpochMillis == 0L || exam.examEpochMillis >= nowMs
                    val matchesTime = if (examFilter == "UPCOMING") isUpcoming else !isUpcoming
                    val matchesSearch = searchQuery.isBlank() ||
                        exam.courseCode.contains(searchQuery, true) ||
                        exam.courseTitle.contains(searchQuery, true) ||
                        exam.hall.contains(searchQuery, true) ||
                        exam.building.contains(searchQuery, true)
                    matchesTime && matchesSearch
                }.sortedBy { it.examEpochMillis }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filteredExams.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Rounded.FactCheck,
                            title = if (examFilter == "UPCOMING") "No Upcoming Exams" else "No Past Exams",
                            message = "Examination dates, halls, seat numbers, and instructions will appear here."
                        )
                    }
                } else {
                    items(filteredExams, key = { it.id }) { exam ->
                        val diffMs = (exam.examEpochMillis - nowMs).coerceAtLeast(0L)
                        val days = diffMs / (24 * 60 * 60 * 1000)
                        val hours = (diffMs / (60 * 60 * 1000)) % 24
                        ScholarCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge("${exam.courseCode} • ${exam.examinationType}", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                if (exam.examEpochMillis > nowMs) {
                                    StatusBadge("In ${days}d ${hours}h", AmberContainer, AmberWarning)
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(exam.courseTitle, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                "Date: ${exam.examDate}  |  ${exam.startTime} – ${exam.endTime}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Venue: ${exam.building}, ${exam.hall} ${if (exam.seatNumber.isNotBlank()) "• Seat ${exam.seatNumber}" else ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (exam.examinationInstructions.isNotBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Instructions: ${exam.examinationInstructions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (exam.examEpochMillis > nowMs) {
                                Spacer(Modifier.height(8.dp))
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                    FilledTonalButton(onClick = { onScheduleExamReminder(exam) }) {
                                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Arm 7d/3d/1d/1h Alerts")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
