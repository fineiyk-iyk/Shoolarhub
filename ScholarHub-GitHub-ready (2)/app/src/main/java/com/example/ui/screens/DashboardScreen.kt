package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.*
import com.example.domain.GpaCalculator
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ScholarCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.*
import java.util.Locale

@Composable
fun DashboardScreen(
    profile: UserProfile,
    institution: Institution?,
    facultyName: String,
    departmentName: String,
    registrations: List<CourseRegistration>,
    lectures: List<Lecture>,
    examinations: List<Examination>,
    assignments: List<Assignment>,
    assignmentSubmissions: List<AssignmentSubmission>,
    payments: List<PaymentRecord>,
    readingTrackers: List<ReadingTracker>,
    attendanceRecords: List<AttendanceRecord>,
    results: List<ResultRecord>,
    notifications: List<AppNotification>,
    onNavigate: (AppRoute) -> Unit
) {
    val officialResults = remember(results) {
        results.filter { it.recordSource == "OFFICIAL" && it.publicationStatus == "PUBLISHED" }
    }
    val gpaSummary = remember(officialResults, results) {
        GpaCalculator.calculateGpa(officialResults.ifEmpty { results })
    }
    val outstandingDues = remember(payments) {
        payments.filter { it.paymentStatus != "VERIFIED" }.sumOf { it.amount }
    }
    val currency = payments.firstOrNull()?.currency ?: "NGN"
    val attendancePct = remember(attendanceRecords) {
        if (attendanceRecords.isEmpty()) 100
        else {
            val present = attendanceRecords.count { it.attendanceStatus == "PRESENT" || it.attendanceStatus == "EXCUSED" }
            (present * 100) / attendanceRecords.size
        }
    }
    val activeReadingPct = remember(readingTrackers) {
        if (readingTrackers.isEmpty()) 0
        else readingTrackers.sumOf { it.progressPercentage } / readingTrackers.size
    }
    val nextLecture = remember(lectures) {
        lectures.firstOrNull { it.status != "CANCELLED" }
    }
    val nowMs = System.currentTimeMillis()
    val nextExam = remember(examinations, nowMs) {
        examinations.filter { it.examEpochMillis >= nowMs }.minByOrNull { it.examEpochMillis }
            ?: examinations.firstOrNull()
    }
    val pendingAssignments = remember(assignments, assignmentSubmissions) {
        val submittedIds = assignmentSubmissions.map { it.assignmentId }.toSet()
        assignments.filter { it.id !in submittedIds }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Academic Identity Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
            ) {
                AsyncImage(
                    model = R.drawable.img_campus_banner,
                    contentDescription = "Campus header",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    OxfordNavy.copy(alpha = 0.94f),
                                    RoyalNavy.copy(alpha = 0.85f)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (profile.profilePhoto.isNotBlank()) {
                            AsyncImage(
                                model = profile.profilePhoto,
                                contentDescription = "Student profile photo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = AcademicGold,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = profile.fullName.take(2).uppercase(),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = OxfordNavy,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Welcome back,",
                                style = MaterialTheme.typography.bodySmall,
                                color = AcademicGold
                            )
                            Text(
                                text = profile.fullName,
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${profile.matricNumber.ifBlank { "ID Pending" }} • ${profile.level}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        StatusBadge(
                            text = profile.parsedRole.name.replace('_', ' '),
                            containerColor = AcademicGold,
                            contentColor = OxfordNavy
                        )
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.16f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = institution?.institutionName ?: "Institution",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOf(facultyName, departmentName, profile.programme)
                                    .filter { it.isNotBlank() }
                                    .joinToString(" • ")
                                    .ifBlank { "Academic Profile Active" },
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = profile.academicSession,
                                style = MaterialTheme.typography.labelSmall,
                                color = AcademicGold
                            )
                            Text(
                                text = profile.semester,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        // Key Academic Metrics Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardMetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Grade,
                        label = if (officialResults.isNotEmpty()) "Official CGPA" else "Est. CGPA",
                        value = String.format(Locale.US, "%.2f", gpaSummary.gpa),
                        accentColor = AcademicGold,
                        onClick = { onNavigate(AppRoute.RECORDS) }
                    )
                    DashboardMetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.MenuBook,
                        label = "Registered Courses",
                        value = "${registrations.count { it.status == "REGISTERED" }}",
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = { onNavigate(AppRoute.COURSES) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    DashboardMetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.CheckCircle,
                        label = "Attendance",
                        value = "$attendancePct%",
                        accentColor = EmeraldSuccess,
                        onClick = { onNavigate(AppRoute.CALENDAR_ATTENDANCE) }
                    )
                    DashboardMetricCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.AccountBalanceWallet,
                        label = "Outstanding Dues",
                        value = "$currency ${String.format(Locale.US, "%.0f", outstandingDues)}",
                        accentColor = if (outstandingDues > 0) AmberWarning else EmeraldSuccess,
                        onClick = { onNavigate(AppRoute.RECORDS) }
                    )
                }
            }
        }

        // Staff / Admin Portal Banner for authorized roles
        if (profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN, UserRole.LECTURER)) {
            item {
                ScholarCard(
                    onClick = { onNavigate(AppRoute.ADMIN) },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.testTag("open_admin_portal_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AdminPanelSettings,
                            contentDescription = "Admin Portal",
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Staff & Administrator Console",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Text(
                                text = "Manage students, lecturers, courses, timetables, exams, results & payment verification.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Next Lecture & Next Exam
        item {
            SectionHeader(
                title = "Up Next",
                actionText = "Full Schedule",
                onActionClick = { onNavigate(AppRoute.SCHEDULE) }
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (nextLecture != null) {
                    ScholarCard(onClick = { onNavigate(AppRoute.SCHEDULE) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(
                                text = "NEXT LECTURE • ${nextLecture.courseCode}",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${nextLecture.dayOfWeek} ${nextLecture.startTime}–${nextLecture.endTime}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(nextLecture.courseTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${nextLecture.lecturerName} • ${nextLecture.building}, ${nextLecture.hall} ${nextLecture.roomNumber}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    EmptyStateCard(
                        icon = Icons.Rounded.EventAvailable,
                        title = "No Scheduled Lectures",
                        message = "Lectures published for your institution will appear here."
                    )
                }

                if (nextExam != null) {
                    val diffMs = (nextExam.examEpochMillis - nowMs).coerceAtLeast(0L)
                    val days = diffMs / (24 * 60 * 60 * 1000)
                    val hours = (diffMs / (60 * 60 * 1000)) % 24
                    ScholarCard(onClick = { onNavigate(AppRoute.SCHEDULE) }) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusBadge(
                                text = "EXAM COUNTDOWN • ${nextExam.courseCode}",
                                containerColor = AmberContainer,
                                contentColor = AmberWarning
                            )
                            Text(
                                text = if (nextExam.examEpochMillis > nowMs) "${days}d ${hours}h left" else nextExam.examDate,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = AmberWarning
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(nextExam.courseTitle, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${nextExam.examDate} (${nextExam.startTime}–${nextExam.endTime}) • ${nextExam.building} ${nextExam.hall}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Reading Progress & Pending Assignments
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ScholarCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoute.READING) }
                ) {
                    Text("Reading Progress", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "$activeReadingPct%",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { activeReadingPct / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${readingTrackers.size} active goals",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                ScholarCard(
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigate(AppRoute.TASKS) }
                ) {
                    Text("Assignments Due", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "${pendingAssignments.size}",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (pendingAssignments.isNotEmpty()) AmberWarning else EmeraldSuccess
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        pendingAssignments.firstOrNull()?.let { "${it.courseCode}: ${it.deadline}" }
                            ?: "All caught up!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Quick Access Academic Shortcuts
        item {
            SectionHeader(title = "Quick Tools", subtitle = "Jump directly to productivity & academic modules")
            Spacer(Modifier.height(10.dp))
            val shortcuts = listOf(
                Triple("Calculator", Icons.Rounded.Calculate, AppRoute.CALCULATOR),
                Triple("Reading", Icons.Rounded.AutoStories, AppRoute.READING),
                Triple("Notes & Docs", Icons.Rounded.EditNote, AppRoute.NOTES_DOCS),
                Triple("Calendar", Icons.Rounded.CalendarMonth, AppRoute.CALENDAR_ATTENDANCE),
                Triple("Handouts", Icons.Rounded.FolderCopy, AppRoute.TASKS),
                Triple("Support", Icons.Rounded.SupportAgent, AppRoute.PROFILE)
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                shortcuts.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowItems.forEach { (label, icon, route) ->
                            ScholarCard(
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(route) }
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = label,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Notifications
        item {
            SectionHeader(
                title = "Recent Notifications",
                actionText = "View All",
                onActionClick = { onNavigate(AppRoute.PROFILE) }
            )
            Spacer(Modifier.height(8.dp))
            if (notifications.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.NotificationsNone,
                    title = "No Notifications Yet",
                    message = "Lecture updates, exam alerts, and new handouts will appear here."
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    notifications.take(3).forEach { item ->
                        ScholarCard(onClick = { onNavigate(AppRoute.PROFILE) }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                if (!item.readStatus) {
                                    StatusBadge("NEW", MaterialTheme.colorScheme.secondaryContainer, MaterialTheme.colorScheme.onSecondaryContainer)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                item.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardMetricCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    label: String,
    value: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    ScholarCard(modifier = modifier, onClick = onClick) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accentColor.copy(alpha = 0.14f),
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = accentColor, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
