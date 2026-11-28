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
import com.example.data.model.*
import com.example.domain.GpaCalculator
import com.example.ui.components.*
import com.example.ui.theme.*
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AdminPortalScreen(
    profile: UserProfile,
    institutions: List<Institution>,
    faculties: List<Faculty>,
    departments: List<Department>,
    courses: List<Course>,
    lecturers: List<Lecturer>,
    lectures: List<Lecture>,
    examinations: List<Examination>,
    managedUsers: List<UserProfile>,
    adminPayments: List<PaymentRecord>,
    adminSupportTickets: List<SupportTicket>,
    auditLogs: List<AuditLog>,
    systemSettings: SystemSettings?,
    onCreateInstitution: (String, String, String, String, String, String) -> Unit,
    onCreateFaculty: (String, String, String, String) -> Unit,
    onCreateDepartment: (String, String, String, String, String) -> Unit,
    onUpdateSettings: (String, String, String, Double) -> Unit,
    onUpdateUserAccess: (UserProfile, UserRole, AccountStatus) -> Unit,
    onCreateCourse: (Course) -> Unit,
    onDeleteCourse: (String, String) -> Unit,
    onCreateLecturer: (Lecturer) -> Unit,
    onCreateLecture: (Lecture) -> Unit,
    onUpdateLectureStatus: (Lecture, String) -> Unit,
    onCreateExam: (Examination, android.content.Context) -> Unit,
    onPublishResult: (ResultRecord) -> Unit,
    onCreateFee: (PaymentRecord) -> Unit,
    onVerifyPayment: (String, Boolean) -> Unit,
    onSendNotification: (AppNotification) -> Unit,
    onResolveTicket: (String, String, String) -> Unit,
    onRecordAttendance: (AttendanceRecord) -> Unit
) {
    val context = LocalContext.current
    val isSuperAdmin = profile.parsedRole == UserRole.SUPER_ADMIN
    val isAdmin = profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN)

    if (profile.parsedRole == UserRole.STUDENT) {
        EmptyStateCard(
            icon = Icons.Rounded.Lock,
            title = "Restricted Access",
            message = "This console is reserved for Lecturers, Institution Administrators, and Super Administrators."
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Overview & Logs") })
            if (isAdmin) {
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Org & Users") })
            }
            Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Courses & Timetable") })
            Tab(selected = selectedTab == 3, onClick = { selectedTab = 3 }, text = { Text("Exams & Results") })
            if (isAdmin) {
                Tab(selected = selectedTab == 4, onClick = { selectedTab = 4 }, text = { Text("Fees, Alerts & Help") })
            }
        }

        // Normalize tab index if lecturer switches tabs
        val effectiveTab = when {
            isAdmin -> selectedTab
            selectedTab == 0 -> 0
            selectedTab == 1 -> 2
            selectedTab == 2 -> 3
            else -> 0
        }

        when (effectiveTab) {
            0 -> {
                val pendingPayments = adminPayments.count { it.paymentStatus == "AWAITING_VERIFICATION" }
                val openTickets = adminSupportTickets.count { it.status != "RESOLVED" }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        SectionHeader("Administrative Overview", "Live database metrics for ${profile.academicSession}")
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Users", style = MaterialTheme.typography.labelMedium)
                                Text("${managedUsers.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Courses", style = MaterialTheme.typography.labelMedium)
                                Text("${courses.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Fee Review", style = MaterialTheme.typography.labelMedium)
                                Text("$pendingPayments", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = AmberWarning)
                            }
                        }
                    }
                    item {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Lectures", style = MaterialTheme.typography.labelMedium)
                                Text("${lectures.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Exams", style = MaterialTheme.typography.labelMedium)
                                Text("${examinations.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            ScholarCard(modifier = Modifier.weight(1f)) {
                                Text("Open Tickets", style = MaterialTheme.typography.labelMedium)
                                Text("$openTickets", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    item { SectionHeader("Audit Logs", "Recent administrative actions") }
                    if (auditLogs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Rounded.History,
                                title = "No Audit Entries Yet",
                                message = "Administrative changes are automatically recorded here."
                            )
                        }
                    } else {
                        items(auditLogs.take(30), key = { it.id }) { log ->
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    StatusBadge(log.action, MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                                    Text(log.targetCollection, style = MaterialTheme.typography.labelSmall)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                                Text("By ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }

            1 -> {
                var facName by remember { mutableStateOf("") }
                var facBuilding by remember { mutableStateOf("") }
                var deptName by remember { mutableStateOf("") }
                var deptOffice by remember { mutableStateOf("") }
                var instName by remember { mutableStateOf("") }
                var instCode by remember { mutableStateOf("") }
                var sessionInput by remember { mutableStateOf(systemSettings?.academicSession ?: "2026/2027") }
                var semesterInput by remember { mutableStateOf(systemSettings?.activeSemester ?: "First Semester") }
                var gpaScale by remember { mutableStateOf(systemSettings?.maxGpaScale ?: 5.0) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScholarCard {
                            Text("Session & Grading Settings", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(sessionInput, { sessionInput = it }, label = { Text("Active Session") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("First Semester", "Second Semester").forEach { sem ->
                                    FilterChip(selected = semesterInput == sem, onClick = { semesterInput = sem }, label = { Text(sem) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(selected = gpaScale == 5.0, onClick = { gpaScale = 5.0 }, label = { Text("5.0 GPA Scale") })
                                FilterChip(selected = gpaScale == 4.0, onClick = { gpaScale = 4.0 }, label = { Text("4.0 GPA Scale") })
                            }
                            Button(
                                onClick = { onUpdateSettings(profile.institutionId, sessionInput, semesterInput, gpaScale) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Save Institutional Settings") }
                        }
                    }

                    if (isSuperAdmin) {
                        item {
                            ScholarCard {
                                Text("Create New Institution (Super Admin)", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(instName, { instName = it }, label = { Text("Institution Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(instCode, { instCode = it }, label = { Text("Code (e.g. MTU)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    if (instName.isNotBlank() && instCode.isNotBlank()) {
                                        onCreateInstitution(instName, instCode, "", profile.email, sessionInput, semesterInput)
                                        instName = ""; instCode = ""
                                    }
                                }) { Text("Create Institution") }
                            }
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Add Faculty & Department", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(facName, { facName = it }, label = { Text("Faculty Name") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(facBuilding, { facBuilding = it }, label = { Text("Building") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Spacer(Modifier.height(6.dp))
                            Button(onClick = {
                                if (facName.isNotBlank()) {
                                    onCreateFaculty(profile.institutionId, facName, facBuilding, "")
                                    facName = ""; facBuilding = ""
                                }
                            }) { Text("Add Faculty") }

                            HorizontalDivider(Modifier.padding(vertical = 10.dp))
                            val targetFacultyId = faculties.firstOrNull()?.id.orEmpty()
                            Text("Target Faculty: ${faculties.firstOrNull()?.facultyName ?: "Create a faculty first"}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(deptName, { deptName = it }, label = { Text("Department Name") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(deptOffice, { deptOffice = it }, label = { Text("Office") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Spacer(Modifier.height(6.dp))
                            Button(
                                enabled = targetFacultyId.isNotBlank(),
                                onClick = {
                                    if (deptName.isNotBlank()) {
                                        onCreateDepartment(profile.institutionId, targetFacultyId, deptName, "", deptOffice)
                                        deptName = ""; deptOffice = ""
                                    }
                                }
                            ) { Text("Add Department") }
                        }
                    }

                    item {
                        SectionHeader("Manage Accounts", "${managedUsers.size} registered users")
                        Spacer(Modifier.height(6.dp))
                        SearchInputField(searchQuery, { searchQuery = it }, "Search student or staff by name, email, matric...")
                    }
                    items(
                        managedUsers.filter {
                            searchQuery.isBlank() || it.fullName.contains(searchQuery, true) ||
                                it.email.contains(searchQuery, true) || it.matricNumber.contains(searchQuery, true)
                        },
                        key = { it.userId }
                    ) { user ->
                        ScholarCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(user.fullName, style = MaterialTheme.typography.titleSmall)
                                    Text("${user.email} • ${user.matricNumber}", style = MaterialTheme.typography.bodySmall)
                                }
                                StatusBadge(
                                    user.accountStatus,
                                    if (user.accountStatus == "ACTIVE") EmeraldContainer else CrimsonContainer,
                                    if (user.accountStatus == "ACTIVE") EmeraldSuccess else CrimsonError
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(UserRole.STUDENT, UserRole.LECTURER, UserRole.INSTITUTION_ADMIN).forEach { r ->
                                    FilterChip(
                                        selected = user.parsedRole == r,
                                        onClick = { onUpdateUserAccess(user, r, user.parsedStatus) },
                                        label = { Text(r.name.take(4)) }
                                    )
                                }
                                OutlinedButton(onClick = {
                                    val nextStatus = if (user.parsedStatus == AccountStatus.ACTIVE) AccountStatus.SUSPENDED else AccountStatus.ACTIVE
                                    onUpdateUserAccess(user, user.parsedRole, nextStatus)
                                }) {
                                    Text(if (user.parsedStatus == AccountStatus.ACTIVE) "Suspend" else "Activate")
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var cCode by remember { mutableStateOf("") }
                var cTitle by remember { mutableStateOf("") }
                var cUnits by remember { mutableStateOf("3") }
                var lecName by remember { mutableStateOf("") }
                var lecEmail by remember { mutableStateOf("") }
                var lecOffice by remember { mutableStateOf("") }

                var ttCourseIdx by remember { mutableIntStateOf(0) }
                var ttDay by remember { mutableStateOf("Monday") }
                var ttDate by remember { mutableStateOf("2026-12-01") }
                var ttStart by remember { mutableStateOf("09:00") }
                var ttEnd by remember { mutableStateOf("11:00") }
                var ttBuilding by remember { mutableStateOf("") }
                var ttHall by remember { mutableStateOf("") }
                var ttLecturerName by remember { mutableStateOf(profile.fullName) }

                val conflictWarning = remember(lectures, ttDay, ttStart, ttHall) {
                    lectures.any {
                        it.dayOfWeek == ttDay && it.startTime == ttStart && it.hall.equals(ttHall, ignoreCase = true) && ttHall.isNotBlank() && it.status != "CANCELLED"
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isAdmin) {
                        item {
                            ScholarCard {
                                Text("Create Course", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(cCode, { cCode = it }, label = { Text("Code (CSC 201)") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(cUnits, { cUnits = it }, label = { Text("Units") }, modifier = Modifier.width(84.dp), singleLine = true)
                                }
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(cTitle, { cTitle = it }, label = { Text("Course Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    if (cCode.isNotBlank() && cTitle.isNotBlank()) {
                                        onCreateCourse(
                                            Course(
                                                courseCode = cCode,
                                                courseTitle = cTitle,
                                                creditUnit = cUnits.toIntOrNull() ?: 3,
                                                institutionId = profile.institutionId,
                                                departmentId = departments.firstOrNull()?.id ?: "general",
                                                facultyId = faculties.firstOrNull()?.id ?: "general",
                                                level = profile.level,
                                                semester = systemSettings?.activeSemester ?: profile.semester,
                                                academicSession = systemSettings?.academicSession ?: profile.academicSession
                                            )
                                        )
                                        cCode = ""; cTitle = ""
                                    }
                                }) { Text("Create Course") }
                            }
                        }

                        item {
                            ScholarCard {
                                Text("Add Lecturer to Directory", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                OutlinedTextField(lecName, { lecName = it }, label = { Text("Full Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(lecEmail, { lecEmail = it }, label = { Text("Email") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(lecOffice, { lecOffice = it }, label = { Text("Office") }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(onClick = {
                                    if (lecName.isNotBlank() && lecEmail.isNotBlank()) {
                                        onCreateLecturer(
                                            Lecturer(
                                                fullName = lecName,
                                                email = lecEmail,
                                                departmentId = departments.firstOrNull()?.id ?: "general",
                                                institutionId = profile.institutionId,
                                                officeLocation = lecOffice,
                                                officeHours = "Mon & Wed 14:00–16:00"
                                            )
                                        )
                                        lecName = ""; lecEmail = ""; lecOffice = ""
                                    }
                                }) { Text("Add Lecturer") }
                            }
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Publish Lecture Timetable", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            if (courses.isEmpty()) {
                                Text("Create at least one course first.", style = MaterialTheme.typography.bodySmall)
                            } else {
                                val selectedCourse = courses.getOrElse(ttCourseIdx) { courses.first() }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    courses.take(4).forEachIndexed { idx, c ->
                                        FilterChip(selected = ttCourseIdx == idx, onClick = { ttCourseIdx = idx }, label = { Text(c.courseCode) })
                                    }
                                }
                                OutlinedTextField(ttLecturerName, { ttLecturerName = it }, label = { Text("Lecturer Name") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday").forEach { d ->
                                        FilterChip(selected = ttDay == d, onClick = { ttDay = d }, label = { Text(d.take(3)) })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(ttStart, { ttStart = it }, label = { Text("Start") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(ttEnd, { ttEnd = it }, label = { Text("End") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(ttDate, { ttDate = it }, label = { Text("Date") }, modifier = Modifier.weight(1.3f), singleLine = true)
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(ttBuilding, { ttBuilding = it }, label = { Text("Building") }, modifier = Modifier.weight(1f), singleLine = true)
                                    OutlinedTextField(ttHall, { ttHall = it }, label = { Text("Hall / Room") }, modifier = Modifier.weight(1f), singleLine = true)
                                }
                                if (conflictWarning) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        "Schedule conflict detected: $ttHall is already booked on $ttDay at $ttStart!",
                                        color = CrimsonError,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Button(
                                    enabled = !conflictWarning,
                                    onClick = {
                                        if (ttBuilding.isNotBlank() && ttHall.isNotBlank()) {
                                            onCreateLecture(
                                                Lecture(
                                                    courseId = selectedCourse.id,
                                                    courseCode = selectedCourse.courseCode,
                                                    courseTitle = selectedCourse.courseTitle,
                                                    lecturerId = profile.userId,
                                                    lecturerName = ttLecturerName,
                                                    institutionId = profile.institutionId,
                                                    dayOfWeek = ttDay,
                                                    lectureDate = ttDate,
                                                    startTime = ttStart,
                                                    endTime = ttEnd,
                                                    building = ttBuilding,
                                                    hall = ttHall,
                                                    departmentId = selectedCourse.departmentId,
                                                    level = selectedCourse.level,
                                                    semester = selectedCourse.semester,
                                                    academicSession = selectedCourse.academicSession,
                                                    status = "SCHEDULED"
                                                )
                                            )
                                        }
                                    }
                                ) { Text("Schedule Lecture") }
                            }
                        }
                    }

                    item { SectionHeader("Manage Scheduled Lectures", "${lectures.size} entries") }
                    items(lectures, key = { it.id }) { lec ->
                        ScholarCard {
                            Text("${lec.courseCode} • ${lec.dayOfWeek} ${lec.startTime} (${lec.hall})", style = MaterialTheme.typography.titleSmall)
                            Text("Status: ${lec.status}", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("SCHEDULED", "RESCHEDULED", "CANCELLED").forEach { st ->
                                    FilterChip(
                                        selected = lec.status == st,
                                        onClick = { onUpdateLectureStatus(lec, st) },
                                        label = { Text(st) }
                                    )
                                }
                            }
                        }
                    }

                    if (isAdmin && courses.isNotEmpty()) {
                        item { SectionHeader("Course Catalog Management") }
                        items(courses, key = { it.id }) { c ->
                            ScholarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("${c.courseCode} — ${c.courseTitle} (${c.creditUnit}u)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteCourse(c.id, c.institutionId) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete course")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            3 -> {
                var exCourseIdx by remember { mutableIntStateOf(0) }
                var exDate by remember { mutableStateOf("2026-12-18") }
                var exStart by remember { mutableStateOf("09:00") }
                var exEnd by remember { mutableStateOf("12:00") }
                var exBuilding by remember { mutableStateOf("") }
                var exHall by remember { mutableStateOf("") }
                var exSeat by remember { mutableStateOf("A-12") }
                var exInst by remember { mutableStateOf("Bring student ID card and non-programmable calculator.") }

                var resStudentIdx by remember { mutableIntStateOf(0) }
                var resCourseIdx by remember { mutableIntStateOf(0) }
                var resCa by remember { mutableStateOf("25") }
                var resExam by remember { mutableStateOf("55") }

                var attStudentIdx by remember { mutableIntStateOf(0) }
                var attCourseIdx by remember { mutableIntStateOf(0) }
                var attStatus by remember { mutableStateOf("PRESENT") }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (isAdmin) {
                        item {
                            ScholarCard {
                                Text("Publish Examination Timetable", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                val course = courses.getOrNull(exCourseIdx)
                                if (course != null) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        courses.take(4).forEachIndexed { idx, c ->
                                            FilterChip(selected = exCourseIdx == idx, onClick = { exCourseIdx = idx }, label = { Text(c.courseCode) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(exDate, { exDate = it }, label = { Text("Date YYYY-MM-DD") }, modifier = Modifier.weight(1.3f), singleLine = true)
                                        OutlinedTextField(exStart, { exStart = it }, label = { Text("Start") }, modifier = Modifier.weight(1f), singleLine = true)
                                        OutlinedTextField(exEnd, { exEnd = it }, label = { Text("End") }, modifier = Modifier.weight(1f), singleLine = true)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(exBuilding, { exBuilding = it }, label = { Text("Building") }, modifier = Modifier.weight(1f), singleLine = true)
                                        OutlinedTextField(exHall, { exHall = it }, label = { Text("Hall") }, modifier = Modifier.weight(1f), singleLine = true)
                                        OutlinedTextField(exSeat, { exSeat = it }, label = { Text("Seat") }, modifier = Modifier.width(80.dp), singleLine = true)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    OutlinedTextField(exInst, { exInst = it }, label = { Text("Instructions") }, modifier = Modifier.fillMaxWidth())
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = {
                                        val epoch = try {
                                            SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).parse("$exDate $exStart")?.time
                                                ?: (System.currentTimeMillis() + 86_400_000L * 7)
                                        } catch (_: Exception) {
                                            System.currentTimeMillis() + 86_400_000L * 7
                                        }
                                        if (exBuilding.isNotBlank() && exHall.isNotBlank()) {
                                            onCreateExam(
                                                Examination(
                                                    courseId = course.id,
                                                    courseCode = course.courseCode,
                                                    courseTitle = course.courseTitle,
                                                    institutionId = profile.institutionId,
                                                    examDate = exDate,
                                                    examEpochMillis = epoch,
                                                    startTime = exStart,
                                                    endTime = exEnd,
                                                    building = exBuilding,
                                                    hall = exHall,
                                                    seatNumber = exSeat,
                                                    examinationInstructions = exInst,
                                                    academicSession = course.academicSession,
                                                    semester = course.semester
                                                ),
                                                context
                                            )
                                        }
                                    }) { Text("Publish Exam") }
                                } else {
                                    Text("Create courses first.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }

                        item {
                            ScholarCard {
                                Text("Publish Official Student Result", style = MaterialTheme.typography.titleMedium)
                                Spacer(Modifier.height(8.dp))
                                val targetStudent = managedUsers.getOrNull(resStudentIdx)
                                val targetCourse = courses.getOrNull(resCourseIdx)
                                if (targetStudent != null && targetCourse != null) {
                                    Text("Student: ${targetStudent.fullName} (${targetStudent.matricNumber})", style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        managedUsers.take(4).forEachIndexed { idx, u ->
                                            FilterChip(selected = resStudentIdx == idx, onClick = { resStudentIdx = idx }, label = { Text(u.fullName.substringBefore(" ")) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        courses.take(4).forEachIndexed { idx, c ->
                                            FilterChip(selected = resCourseIdx == idx, onClick = { resCourseIdx = idx }, label = { Text(c.courseCode) })
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(resCa, { resCa = it }, label = { Text("CA Score") }, modifier = Modifier.weight(1f), singleLine = true)
                                        OutlinedTextField(resExam, { resExam = it }, label = { Text("Exam Score") }, modifier = Modifier.weight(1f), singleLine = true)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = {
                                        val ca = resCa.toDoubleOrNull() ?: 0.0
                                        val ex = resExam.toDoubleOrNull() ?: 0.0
                                        val total = (ca + ex).coerceIn(0.0, 100.0)
                                        val scale = systemSettings?.gradingScale ?: SystemSettings.defaultGradingScale5()
                                        val g = GpaCalculator.gradeFromScore(total, scale)
                                        onPublishResult(
                                            ResultRecord(
                                                studentId = targetStudent.userId,
                                                institutionId = profile.institutionId,
                                                courseId = targetCourse.id,
                                                courseCode = targetCourse.courseCode,
                                                courseTitle = targetCourse.courseTitle,
                                                continuousAssessmentScore = ca,
                                                examinationScore = ex,
                                                totalScore = total,
                                                grade = g.grade,
                                                gradePoint = g.gradePoint,
                                                creditUnit = targetCourse.creditUnit,
                                                academicSession = targetCourse.academicSession,
                                                semester = targetCourse.semester,
                                                recordSource = "OFFICIAL",
                                                publicationStatus = "PUBLISHED"
                                            )
                                        )
                                    }) { Text("Publish Official Result") }
                                } else {
                                    Text("Requires at least one student and one course.", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Record Lecture Attendance", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            val stu = managedUsers.getOrNull(attStudentIdx) ?: profile
                            val crs = courses.getOrNull(attCourseIdx)
                            if (crs != null) {
                                Text("Student: ${stu.fullName}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    courses.take(4).forEachIndexed { idx, c ->
                                        FilterChip(selected = attCourseIdx == idx, onClick = { attCourseIdx = idx }, label = { Text(c.courseCode) })
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("PRESENT", "ABSENT", "EXCUSED").forEach { st ->
                                        FilterChip(selected = attStatus == st, onClick = { attStatus = st }, label = { Text(st) })
                                    }
                                }
                                Button(onClick = {
                                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                                    onRecordAttendance(
                                        AttendanceRecord(
                                            studentId = stu.userId,
                                            institutionId = profile.institutionId,
                                            courseId = crs.id,
                                            courseCode = crs.courseCode,
                                            lectureId = lectures.firstOrNull { it.courseId == crs.id }?.id ?: "lec_general",
                                            attendanceDate = today,
                                            attendanceStatus = attStatus
                                        )
                                    )
                                }) { Text("Save Attendance") }
                            }
                        }
                    }
                }
            }

            else -> {
                var feeStudentIdx by remember { mutableIntStateOf(0) }
                var feeType by remember { mutableStateOf("TUITION") }
                var feeDesc by remember { mutableStateOf("First Semester Tuition Fee") }
                var feeAmount by remember { mutableStateOf("120000") }
                var feeDeadline by remember { mutableStateOf("2026-12-20") }

                var notifTitle by remember { mutableStateOf("") }
                var notifMsg by remember { mutableStateOf("") }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ScholarCard {
                            Text("Assign Fee / Departmental Due", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            val targetStu = managedUsers.getOrNull(feeStudentIdx) ?: profile
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                managedUsers.take(4).forEachIndexed { idx, u ->
                                    FilterChip(selected = feeStudentIdx == idx, onClick = { feeStudentIdx = idx }, label = { Text(u.fullName.substringBefore(" ")) })
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("TUITION", "FACULTY_DUE", "DEPT_DUE", "ASSOC_DUE").forEach { t ->
                                    FilterChip(selected = feeType == t, onClick = { feeType = t }, label = { Text(t.replace("_", " ")) })
                                }
                            }
                            OutlinedTextField(feeDesc, { feeDesc = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(feeAmount, { feeAmount = it }, label = { Text("Amount (NGN)") }, modifier = Modifier.weight(1f), singleLine = true)
                                OutlinedTextField(feeDeadline, { feeDeadline = it }, label = { Text("Deadline") }, modifier = Modifier.weight(1f), singleLine = true)
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                onCreateFee(
                                    PaymentRecord(
                                        studentId = targetStu.userId,
                                        studentName = targetStu.fullName,
                                        institutionId = profile.institutionId,
                                        paymentType = feeType,
                                        paymentDescription = feeDesc,
                                        amount = feeAmount.toDoubleOrNull() ?: 0.0,
                                        currency = "NGN",
                                        academicSession = profile.academicSession,
                                        semester = profile.semester,
                                        paymentStatus = "PENDING",
                                        deadline = feeDeadline
                                    )
                                )
                            }) { Text("Assign Fee Record") }
                        }
                    }

                    item { SectionHeader("Payment Verification Queue", "${adminPayments.size} records") }
                    items(adminPayments, key = { it.id }) { pay ->
                        ScholarCard {
                            Text("${pay.studentName} • ${pay.paymentDescription}", style = MaterialTheme.typography.titleSmall)
                            Text("${pay.currency} ${pay.amount} • Status: ${pay.paymentStatus}", style = MaterialTheme.typography.bodySmall)
                            if (pay.paymentReference.isNotBlank()) {
                                Text("Submitted Ref: ${pay.paymentReference}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            if (pay.paymentStatus != "VERIFIED") {
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onVerifyPayment(pay.id, true) }) { Text("Verify & Issue Receipt") }
                                    OutlinedButton(onClick = { onVerifyPayment(pay.id, false) }) { Text("Reject") }
                                }
                            }
                        }
                    }

                    item {
                        ScholarCard {
                            Text("Broadcast Academic Announcement", style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(notifTitle, { notifTitle = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                            Spacer(Modifier.height(6.dp))
                            OutlinedTextField(notifMsg, { notifMsg = it }, label = { Text("Message") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                if (notifTitle.isNotBlank() && notifMsg.isNotBlank()) {
                                    val targets = managedUsers.ifEmpty { listOf(profile) }
                                    targets.forEach { u ->
                                        onSendNotification(
                                            AppNotification(
                                                userId = u.userId,
                                                institutionId = profile.institutionId,
                                                title = notifTitle,
                                                message = notifMsg,
                                                notificationType = "ANNOUNCEMENT",
                                                deliveryStatus = "DELIVERED"
                                            )
                                        )
                                    }
                                    notifTitle = ""; notifMsg = ""
                                }
                            }) { Text("Send to All Institution Users") }
                        }
                    }

                    if (adminSupportTickets.isNotEmpty()) {
                        item { SectionHeader("Student Support Tickets") }
                        items(adminSupportTickets, key = { it.id }) { tk ->
                            var resp by remember(tk.id) { mutableStateOf(tk.adminResponse) }
                            ScholarCard {
                                Text("${tk.studentName}: ${tk.subject} [${tk.status}]", style = MaterialTheme.typography.titleSmall)
                                Text(tk.message, style = MaterialTheme.typography.bodySmall)
                                Spacer(Modifier.height(6.dp))
                                OutlinedTextField(resp, { resp = it }, label = { Text("Admin Response") }, modifier = Modifier.fillMaxWidth())
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onResolveTicket(tk.id, "RESOLVED", resp) }) { Text("Mark Resolved") }
                                    OutlinedButton(onClick = { onResolveTicket(tk.id, "IN_REVIEW", resp) }) { Text("In Review") }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
