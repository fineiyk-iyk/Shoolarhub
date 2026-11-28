package com.example.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.model.AccountStatus
import com.example.data.model.UserProfile
import com.example.data.model.UserRole
import com.example.data.repository.*
import com.example.ui.components.EmptyStateCard
import com.example.ui.screens.*
import com.example.ui.viewmodel.MainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class AppRoute(val title: String) {
    DASHBOARD("Home"),
    COURSES("Courses"),
    SCHEDULE("Schedule"),
    TASKS("Tasks & Study"),
    CALCULATOR("Calculator"),
    READING("Reading Tracker"),
    CALENDAR_ATTENDANCE("Calendar & Attendance"),
    NOTES_DOCS("Notes & Vault"),
    RECORDS("Results & Fees"),
    ADMIN("Admin Console"),
    PROFILE("Alerts & Settings")
}

private data class NavItem(
    val route: AppRoute,
    val label: String,
    val icon: ImageVector
)

@Composable
fun AppNavigation(
    onThemeModeChanged: (ThemeMode) -> Unit
) {
    val authUser by Firebase.auth.authStateFlow().collectAsStateWithLifecycle(
        initialValue = Firebase.auth.currentUser
    )
    val user = authUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
        return
    }

    val context = LocalContext.current
    val appContext = context.applicationContext
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    key(user.uid) {
        val viewModel: MainViewModel = viewModel(
            key = user.uid,
            factory = viewModelFactory {
                initializer {
                    val db = FirebaseFirestore.getInstance(
                        appContext.getString(R.string.firestore_database_id)
                    )
                    MainViewModel(
                        academicRepo = AcademicRepository(db),
                        studentRepo = StudentLifeRepository(db),
                        prefsRepo = PreferencesRepository(appContext),
                        currentUserId = user.uid,
                        currentUserEmail = user.email.orEmpty()
                    )
                }
            }
        )

        val preferences by viewModel.preferences.collectAsStateWithLifecycle()
        val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
        val institutions by viewModel.institutions.collectAsStateWithLifecycle()
        val bootstrapClaimed by viewModel.bootstrapClaimed.collectAsStateWithLifecycle()
        val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

        LaunchedEffect(preferences.themeMode) {
            onThemeModeChanged(preferences.themeMode)
        }

        val onSignOut = {
            AuthManager.signOut(credentialManager, scope)
        }

        when (val state = userProfileState) {
            is UiState.Loading -> {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Loading your academic workspace...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            is UiState.Error -> {
                Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(padding)
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        EmptyStateCard(
                            icon = Icons.Rounded.CloudOff,
                            title = "Could Not Load Profile",
                            message = state.message,
                            actionLabel = "Sign Out",
                            onAction = onSignOut
                        )
                    }
                }
            }

            is UiState.Success -> {
                val profile = state.data
                if (profile == null) {
                    OnboardingScreen(
                        defaultName = user.displayName.orEmpty(),
                        defaultEmail = user.email.orEmpty(),
                        institutions = institutions,
                        bootstrapClaimed = bootstrapClaimed,
                        isBusy = isBusy,
                        onClaimSuperAdmin = { name, instName, instCode ->
                            viewModel.claimFirstSuperAdmin(name, instName, instCode)
                        },
                        onSaveStudentProfile = { name, phone, matric, instId, facId, deptId, prog, level, sess, sem ->
                            viewModel.saveStudentProfile(
                                fullName = name,
                                phoneNumber = phone,
                                matricNumber = matric,
                                institutionId = instId,
                                facultyId = facId,
                                departmentId = deptId,
                                programme = prog,
                                level = level,
                                academicSession = sess,
                                semester = sem,
                                isExisting = false
                            )
                        },
                        onSignOut = onSignOut
                    )
                } else if (profile.parsedStatus == AccountStatus.SUSPENDED) {
                    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(padding)
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                icon = Icons.Rounded.Block,
                                title = "Account Suspended",
                                message = "Your ScholarHub account (${profile.email}) is currently suspended. Contact your institution administrator for assistance.",
                                actionLabel = "Sign Out",
                                onAction = onSignOut
                            )
                        }
                    }
                } else {
                    AuthenticatedShell(
                        profile = profile,
                        viewModel = viewModel,
                        onSignOut = onSignOut
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedShell(
    profile: UserProfile,
    viewModel: MainViewModel,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var currentRoute by rememberSaveable { mutableStateOf(AppRoute.DASHBOARD) }
    var showToolsMenu by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessage.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    BackHandler(enabled = currentRoute != AppRoute.DASHBOARD) {
        currentRoute = AppRoute.DASHBOARD
    }

    val isStaff = profile.parsedRole in listOf(
        UserRole.SUPER_ADMIN,
        UserRole.INSTITUTION_ADMIN,
        UserRole.LECTURER
    )

    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val institutions by viewModel.institutions.collectAsStateWithLifecycle()
    val faculties by viewModel.faculties.collectAsStateWithLifecycle()
    val departments by viewModel.departments.collectAsStateWithLifecycle()
    val courses by viewModel.courses.collectAsStateWithLifecycle()
    val registrations by viewModel.courseRegistrations.collectAsStateWithLifecycle()
    val lecturers by viewModel.lecturers.collectAsStateWithLifecycle()
    val lectures by viewModel.lectures.collectAsStateWithLifecycle()
    val examinations by viewModel.examinations.collectAsStateWithLifecycle()
    val systemSettings by viewModel.systemSettings.collectAsStateWithLifecycle()
    val assessments by viewModel.assessments.collectAsStateWithLifecycle()
    val studentAssessmentSubs by viewModel.studentAssessmentSubmissions.collectAsStateWithLifecycle()
    val lecturerAssessmentSubs by viewModel.lecturerAssessmentSubmissions.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val handouts by viewModel.handouts.collectAsStateWithLifecycle()
    val favoriteMaterials by viewModel.favoriteMaterials.collectAsStateWithLifecycle()
    val studentPayments by viewModel.studentPayments.collectAsStateWithLifecycle()
    val assignments by viewModel.assignments.collectAsStateWithLifecycle()
    val studentAssignmentSubs by viewModel.studentAssignmentSubmissions.collectAsStateWithLifecycle()
    val lecturerAssignmentSubs by viewModel.lecturerAssignmentSubmissions.collectAsStateWithLifecycle()
    val attendanceRecords by viewModel.attendanceRecords.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val readingTrackers by viewModel.readingTrackers.collectAsStateWithLifecycle()
    val personalNotes by viewModel.personalNotes.collectAsStateWithLifecycle()
    val calendarEvents by viewModel.calendarEvents.collectAsStateWithLifecycle()
    val importantDocuments by viewModel.importantDocuments.collectAsStateWithLifecycle()
    val supportTickets by viewModel.supportTickets.collectAsStateWithLifecycle()
    val managedUsers by viewModel.managedUsers.collectAsStateWithLifecycle()
    val adminPayments by viewModel.adminPayments.collectAsStateWithLifecycle()
    val adminSupportTickets by viewModel.adminSupportTickets.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()

    val unreadCount = remember(notifications) { notifications.count { !it.readStatus } }
    val activeInstitution = remember(institutions, profile.institutionId) {
        institutions.firstOrNull { it.id == profile.institutionId }
    }
    val facultyName = remember(faculties, profile.facultyId) {
        faculties.firstOrNull { it.id == profile.facultyId }?.facultyName.orEmpty()
    }
    val departmentName = remember(departments, profile.departmentId) {
        departments.firstOrNull { it.id == profile.departmentId }?.departmentName.orEmpty()
    }

    val primaryBottomItems = remember {
        listOf(
            NavItem(AppRoute.DASHBOARD, "Home", Icons.Rounded.Home),
            NavItem(AppRoute.COURSES, "Courses", Icons.Rounded.MenuBook),
            NavItem(AppRoute.SCHEDULE, "Schedule", Icons.Rounded.EventNote),
            NavItem(AppRoute.TASKS, "Tasks", Icons.Rounded.Assignment),
            NavItem(AppRoute.RECORDS, "Records", Icons.Rounded.Grade)
        )
    }

    val railItems = remember(isStaff) {
        buildList {
            add(NavItem(AppRoute.DASHBOARD, "Home", Icons.Rounded.Home))
            add(NavItem(AppRoute.COURSES, "Courses", Icons.Rounded.MenuBook))
            add(NavItem(AppRoute.SCHEDULE, "Schedule", Icons.Rounded.EventNote))
            add(NavItem(AppRoute.TASKS, "Tasks", Icons.Rounded.Assignment))
            add(NavItem(AppRoute.CALCULATOR, "Calc", Icons.Rounded.Calculate))
            add(NavItem(AppRoute.READING, "Reading", Icons.Rounded.AutoStories))
            add(NavItem(AppRoute.CALENDAR_ATTENDANCE, "Calendar", Icons.Rounded.CalendarMonth))
            add(NavItem(AppRoute.NOTES_DOCS, "Vault", Icons.Rounded.EditNote))
            add(NavItem(AppRoute.RECORDS, "Records", Icons.Rounded.Grade))
            if (isStaff) {
                add(NavItem(AppRoute.ADMIN, "Admin", Icons.Rounded.AdminPanelSettings))
            }
            add(NavItem(AppRoute.PROFILE, "Profile", Icons.Rounded.Person))
        }
    }

    val toolRoutes = remember {
        listOf(
            NavItem(AppRoute.CALCULATOR, "Scientific Calculator", Icons.Rounded.Calculate),
            NavItem(AppRoute.READING, "Reading Tracker", Icons.Rounded.AutoStories),
            NavItem(AppRoute.CALENDAR_ATTENDANCE, "Calendar & Attendance", Icons.Rounded.CalendarMonth),
            NavItem(AppRoute.NOTES_DOCS, "Notes & Document Vault", Icons.Rounded.EditNote)
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        railItems.forEach { item ->
                            NavigationRailItem(
                                selected = currentRoute == item.route,
                                onClick = { currentRoute = item.route },
                                icon = {
                                    if (item.route == AppRoute.PROFILE && unreadCount > 0) {
                                        BadgedBox(badge = { Badge { Text("$unreadCount") } }) {
                                            Icon(item.icon, contentDescription = item.label)
                                        }
                                    } else {
                                        Icon(item.icon, contentDescription = item.label)
                                    }
                                },
                                label = {
                                    Text(
                                        item.label,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = currentRoute.title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        navigationIcon = {
                            if (currentRoute != AppRoute.DASHBOARD) {
                                IconButton(
                                    onClick = { currentRoute = AppRoute.DASHBOARD },
                                    modifier = Modifier.testTag("nav_back_home")
                                ) {
                                    Icon(Icons.Rounded.Home, contentDescription = "Back to Home")
                                }
                            }
                        },
                        actions = {
                            if (!isWideScreen) {
                                Box {
                                    IconButton(
                                        onClick = { showToolsMenu = true },
                                        modifier = Modifier.testTag("tools_menu_button")
                                    ) {
                                        Icon(Icons.Rounded.Apps, contentDescription = "Academic Tools")
                                    }
                                    DropdownMenu(
                                        expanded = showToolsMenu,
                                        onDismissRequest = { showToolsMenu = false }
                                    ) {
                                        toolRoutes.forEach { tool ->
                                            DropdownMenuItem(
                                                text = { Text(tool.label) },
                                                leadingIcon = {
                                                    Icon(tool.icon, contentDescription = null)
                                                },
                                                onClick = {
                                                    currentRoute = tool.route
                                                    showToolsMenu = false
                                                }
                                            )
                                        }
                                        if (isStaff) {
                                            HorizontalDivider()
                                            DropdownMenuItem(
                                                text = { Text("Staff & Admin Console") },
                                                leadingIcon = {
                                                    Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null)
                                                },
                                                onClick = {
                                                    currentRoute = AppRoute.ADMIN
                                                    showToolsMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            if (isStaff && !isWideScreen) {
                                IconButton(
                                    onClick = { currentRoute = AppRoute.ADMIN },
                                    modifier = Modifier.testTag("top_admin_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.AdminPanelSettings,
                                        contentDescription = "Staff Console"
                                    )
                                }
                            }
                            IconButton(
                                onClick = { currentRoute = AppRoute.PROFILE },
                                modifier = Modifier.testTag("top_profile_alerts_button")
                            ) {
                                if (unreadCount > 0) {
                                    BadgedBox(badge = { Badge { Text("$unreadCount") } }) {
                                        Icon(
                                            Icons.Rounded.Notifications,
                                            contentDescription = "Alerts & Profile"
                                        )
                                    }
                                } else {
                                    Icon(
                                        Icons.Rounded.Person,
                                        contentDescription = "Alerts & Profile"
                                    )
                                }
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar {
                            primaryBottomItems.forEach { item ->
                                NavigationBarItem(
                                    selected = currentRoute == item.route,
                                    onClick = { currentRoute = item.route },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = {
                                        Text(
                                            item.label,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("bottom_nav_${item.route.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 960.dp)
                        ) {
                            when (currentRoute) {
                                AppRoute.DASHBOARD -> DashboardScreen(
                                    profile = profile,
                                    institution = activeInstitution,
                                    facultyName = facultyName,
                                    departmentName = departmentName,
                                    registrations = registrations,
                                    lectures = lectures,
                                    examinations = examinations,
                                    assignments = assignments,
                                    assignmentSubmissions = studentAssignmentSubs,
                                    payments = studentPayments,
                                    readingTrackers = readingTrackers,
                                    attendanceRecords = attendanceRecords,
                                    results = results,
                                    notifications = notifications,
                                    onNavigate = { currentRoute = it }
                                )

                                AppRoute.COURSES -> CoursesAndDirectoryScreen(
                                    profile = profile,
                                    courses = courses,
                                    registrations = registrations,
                                    faculties = faculties,
                                    departments = departments,
                                    lecturers = lecturers,
                                    lectures = lectures,
                                    onRegisterCourse = viewModel::registerCourse,
                                    onDropCourse = viewModel::dropCourse
                                )

                                AppRoute.SCHEDULE -> TimetableAndExamsScreen(
                                    profile = profile,
                                    lectures = lectures,
                                    examinations = examinations,
                                    onScheduleExamReminder = { exam ->
                                        viewModel.scheduleExamReminderForStudent(exam, context)
                                    }
                                )

                                AppRoute.TASKS -> TasksAndMaterialsScreen(
                                    profile = profile,
                                    courses = courses,
                                    assessments = assessments,
                                    studentAssessmentSubs = studentAssessmentSubs,
                                    lecturerAssessmentSubs = lecturerAssessmentSubs,
                                    assignments = assignments,
                                    studentAssignmentSubs = studentAssignmentSubs,
                                    lecturerAssignmentSubs = lecturerAssignmentSubs,
                                    handouts = handouts,
                                    favoriteMaterials = favoriteMaterials,
                                    onCreateAssessment = viewModel::createAssessment,
                                    onReleaseAnswers = viewModel::releaseAssessmentAnswers,
                                    onSubmitAssessment = viewModel::submitAssessment,
                                    onGradeAssessment = viewModel::gradeAssessmentSubmission,
                                    onCreateAssignment = viewModel::createAssignment,
                                    onSubmitAssignment = viewModel::submitAssignment,
                                    onGradeAssignment = viewModel::gradeAssignmentSubmission,
                                    onCreateHandout = viewModel::createHandout,
                                    onDeleteHandout = viewModel::deleteHandout,
                                    onToggleFavoriteHandout = viewModel::toggleFavoriteHandout
                                )

                                AppRoute.CALCULATOR -> CalculatorScreen(
                                    savedMemory = preferences.calculatorMemory,
                                    savedDegreeMode = preferences.calculatorDegreeMode,
                                    savedHistory = preferences.calculatorHistory,
                                    onSaveState = viewModel::saveCalculatorState
                                )

                                AppRoute.READING -> ReadingTrackerScreen(
                                    courses = courses,
                                    trackers = readingTrackers,
                                    onSaveTracker = viewModel::saveReadingTracker,
                                    onUpdateProgress = viewModel::updateReadingProgress,
                                    onDeleteTracker = viewModel::deleteReadingTracker
                                )

                                AppRoute.CALENDAR_ATTENDANCE -> CalendarAndAttendanceScreen(
                                    lectures = lectures,
                                    examinations = examinations,
                                    assignments = assignments,
                                    calendarEvents = calendarEvents,
                                    attendanceRecords = attendanceRecords,
                                    onSaveCalendarEvent = viewModel::saveCalendarEvent,
                                    onDeleteCalendarEvent = viewModel::deleteCalendarEvent
                                )

                                AppRoute.NOTES_DOCS -> NotesAndDocsScreen(
                                    courses = courses,
                                    notes = personalNotes,
                                    documents = importantDocuments,
                                    onSaveNote = viewModel::savePersonalNote,
                                    onDeleteNote = viewModel::deletePersonalNote,
                                    onSaveDocument = viewModel::saveImportantDocument,
                                    onDeleteDocument = viewModel::deleteImportantDocument
                                )

                                AppRoute.RECORDS -> ResultsAndFinanceScreen(
                                    profile = profile,
                                    systemSettings = systemSettings,
                                    courses = courses,
                                    results = results,
                                    payments = studentPayments,
                                    onSavePersonalEstimate = viewModel::savePersonalResultEstimate,
                                    onDeletePersonalEstimate = viewModel::deletePersonalResult,
                                    onSubmitPaymentRef = viewModel::submitPaymentReference
                                )

                                AppRoute.ADMIN -> AdminPortalScreen(
                                    profile = profile,
                                    institutions = institutions,
                                    faculties = faculties,
                                    departments = departments,
                                    courses = courses,
                                    lecturers = lecturers,
                                    lectures = lectures,
                                    examinations = examinations,
                                    managedUsers = managedUsers,
                                    adminPayments = adminPayments,
                                    adminSupportTickets = adminSupportTickets,
                                    auditLogs = auditLogs,
                                    systemSettings = systemSettings,
                                    onCreateInstitution = viewModel::createInstitution,
                                    onCreateFaculty = viewModel::createFaculty,
                                    onCreateDepartment = viewModel::createDepartment,
                                    onUpdateSettings = viewModel::updateSystemSettings,
                                    onUpdateUserAccess = viewModel::updateUserRoleAndStatus,
                                    onCreateCourse = viewModel::createCourse,
                                    onDeleteCourse = viewModel::deleteCourse,
                                    onCreateLecturer = viewModel::createLecturer,
                                    onCreateLecture = viewModel::createLecture,
                                    onUpdateLectureStatus = viewModel::updateLectureStatus,
                                    onCreateExam = viewModel::createExamination,
                                    onPublishResult = viewModel::publishOfficialResult,
                                    onCreateFee = viewModel::createFeeObligation,
                                    onVerifyPayment = viewModel::verifyPayment,
                                    onSendNotification = viewModel::sendNotification,
                                    onResolveTicket = viewModel::resolveSupportTicket,
                                    onRecordAttendance = viewModel::recordAttendance
                                )

                                AppRoute.PROFILE -> ProfileAndSettingsScreen(
                                    profile = profile,
                                    preferences = preferences,
                                    notifications = notifications,
                                    supportTickets = supportTickets,
                                    onMarkNotificationRead = viewModel::markNotificationRead,
                                    onUpdateProfile = { name, phone, matric, prog, level ->
                                        viewModel.saveStudentProfile(
                                            fullName = name,
                                            phoneNumber = phone,
                                            matricNumber = matric,
                                            institutionId = profile.institutionId,
                                            facultyId = profile.facultyId,
                                            departmentId = profile.departmentId,
                                            programme = prog,
                                            level = level,
                                            academicSession = profile.academicSession,
                                            semester = profile.semester,
                                            isExisting = true
                                        )
                                    },
                                    onSetThemeMode = viewModel::setThemeMode,
                                    onToggleReminder = viewModel::updateReminderToggle,
                                    onSubmitTicket = viewModel::submitSupportTicket,
                                    onSignOut = onSignOut
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
