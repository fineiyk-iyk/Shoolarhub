package com.example.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.*
import com.example.data.repository.*
import com.example.domain.ReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val academicRepo: AcademicRepository,
    private val studentRepo: StudentLifeRepository,
    private val prefsRepo: PreferencesRepository,
    private val currentUserId: String,
    private val currentUserEmail: String
) : ViewModel() {

    private val _feedbackMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val feedbackMessage: SharedFlow<String> = _feedbackMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _bootstrapClaimed = MutableStateFlow<Boolean?>(null)
    val bootstrapClaimed: StateFlow<Boolean?> = _bootstrapClaimed.asStateFlow()

    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPreferences())

    val userProfileState: StateFlow<UiState<UserProfile?>> = academicRepo.observeUserProfile(currentUserId)
        .asUiState("MainVM", "Failed to load user profile")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val institutions: StateFlow<List<Institution>> = academicRepo.observeInstitutions()
        .catchFirestore("institutions")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val activeInstitutionId: Flow<String> = userProfileState
        .map { (it as? UiState.Success)?.data?.institutionId.orEmpty() }
        .distinctUntilChanged()

    private val activeInstitution: Flow<Institution?> = combine(activeInstitutionId, institutions) { id, list ->
        list.firstOrNull { it.id == id }
    }

    val currentAdminUids: StateFlow<List<String>> = activeInstitution
        .map { it?.adminUids ?: emptyList() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val faculties: StateFlow<List<Faculty>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeFaculties(instId).catchFirestore("faculties")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val departments: StateFlow<List<Department>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeDepartments(instId).catchFirestore("departments")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val courses: StateFlow<List<Course>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeCourses(instId).catchFirestore("courses")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val courseRegistrations: StateFlow<List<CourseRegistration>> = academicRepo.observeCourseRegistrations(currentUserId)
        .catchFirestore("registrations")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lecturers: StateFlow<List<Lecturer>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeLecturers(instId).catchFirestore("lecturers")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lectures: StateFlow<List<Lecture>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeLectures(instId).catchFirestore("lectures")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val examinations: StateFlow<List<Examination>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeExaminations(instId).catchFirestore("examinations")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val systemSettings: StateFlow<SystemSettings?> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else academicRepo.observeSystemSettings(instId).catchFirestore("system_settings")
        }
        .map { it.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val assessments: StateFlow<List<Assessment>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else studentRepo.observeAssessments(instId).catchFirestore("assessments")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studentAssessmentSubmissions: StateFlow<List<AssessmentSubmission>> =
        studentRepo.observeStudentAssessmentSubmissions(currentUserId)
            .catchFirestore("assessment_submissions")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lecturerAssessmentSubmissions: StateFlow<List<AssessmentSubmission>> =
        userProfileState.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            if (profile != null && profile.parsedRole in listOf(UserRole.LECTURER, UserRole.INSTITUTION_ADMIN, UserRole.SUPER_ADMIN)) {
                studentRepo.observeLecturerAssessmentSubmissions(currentUserId).catchFirestore("lecturer_assessment_subs")
            } else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val results: StateFlow<List<ResultRecord>> = studentRepo.observeStudentResults(currentUserId)
        .catchFirestore("results")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val handouts: StateFlow<List<Handout>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else studentRepo.observeHandouts(instId).catchFirestore("handouts")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val favoriteMaterials: StateFlow<List<FavoriteMaterial>> = studentRepo.observeFavoriteMaterials(currentUserId)
        .catchFirestore("favorites")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studentPayments: StateFlow<List<PaymentRecord>> = studentRepo.observeStudentPayments(currentUserId)
        .catchFirestore("payments")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val assignments: StateFlow<List<Assignment>> = activeInstitutionId
        .flatMapLatest { instId ->
            if (instId.isBlank()) flowOf(emptyList())
            else studentRepo.observeAssignments(instId).catchFirestore("assignments")
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studentAssignmentSubmissions: StateFlow<List<AssignmentSubmission>> =
        studentRepo.observeStudentAssignmentSubmissions(currentUserId)
            .catchFirestore("assignment_submissions")
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lecturerAssignmentSubmissions: StateFlow<List<AssignmentSubmission>> =
        userProfileState.flatMapLatest { state ->
            val profile = (state as? UiState.Success)?.data
            if (profile != null && profile.parsedRole in listOf(UserRole.LECTURER, UserRole.INSTITUTION_ADMIN, UserRole.SUPER_ADMIN)) {
                studentRepo.observeLecturerAssignmentSubmissions(currentUserId).catchFirestore("lecturer_assign_subs")
            } else flowOf(emptyList())
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val attendanceRecords: StateFlow<List<AttendanceRecord>> = studentRepo.observeStudentAttendance(currentUserId)
        .catchFirestore("attendance")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val notifications: StateFlow<List<AppNotification>> = studentRepo.observeNotifications(currentUserId)
        .catchFirestore("notifications")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val readingTrackers: StateFlow<List<ReadingTracker>> = studentRepo.observeReadingTrackers(currentUserId)
        .catchFirestore("reading_trackers")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val personalNotes: StateFlow<List<PersonalNote>> = studentRepo.observePersonalNotes(currentUserId)
        .catchFirestore("personal_notes")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val calendarEvents: StateFlow<List<CalendarEvent>> = studentRepo.observeCalendarEvents(currentUserId)
        .catchFirestore("calendar_events")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val importantDocuments: StateFlow<List<ImportantDocument>> = studentRepo.observeImportantDocuments(currentUserId)
        .catchFirestore("important_documents")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val supportTickets: StateFlow<List<SupportTicket>> = studentRepo.observeStudentSupportTickets(currentUserId)
        .catchFirestore("support_tickets")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Admin-only streams
    private val isBootstrapUser: Boolean
        get() = currentUserEmail.equals("iykjoseph220@gmail.com", ignoreCase = true)

    val managedUsers: StateFlow<List<UserProfile>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile != null && profile.institutionId.isNotBlank() &&
            profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN)
        ) {
            academicRepo.observeManagedUsers(currentUserId, isBootstrapUser, profile.institutionId)
                .catchFirestore("managed_users")
        } else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminPayments: StateFlow<List<PaymentRecord>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile != null && profile.institutionId.isNotBlank() &&
            profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN)
        ) {
            studentRepo.observeAdminPayments(currentUserId, isBootstrapUser, profile.institutionId)
                .catchFirestore("admin_payments")
        } else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminSupportTickets: StateFlow<List<SupportTicket>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile != null && profile.institutionId.isNotBlank() &&
            profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN)
        ) {
            studentRepo.observeAdminSupportTickets(currentUserId, isBootstrapUser, profile.institutionId)
                .catchFirestore("admin_tickets")
        } else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val auditLogs: StateFlow<List<AuditLog>> = userProfileState.flatMapLatest { state ->
        val profile = (state as? UiState.Success)?.data
        if (profile != null && profile.institutionId.isNotBlank() &&
            profile.parsedRole in listOf(UserRole.SUPER_ADMIN, UserRole.INSTITUTION_ADMIN)
        ) {
            academicRepo.observeAuditLogs(currentUserId, isBootstrapUser, profile.institutionId)
                .catchFirestore("audit_logs")
        } else flowOf(emptyList())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            academicRepo.isBootstrapClaimed().onSuccess { _bootstrapClaimed.value = it }
        }
    }

    private fun <T> Flow<List<T>>.catchFirestore(label: String): Flow<List<T>> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        emit(emptyList())
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<Any?>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val res = block()
                res.fold(
                    onSuccess = { _feedbackMessage.tryEmit(successMessage) },
                    onFailure = { err -> _feedbackMessage.tryEmit(err.localizedMessage ?: "Operation failed") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    // ==================== ACTIONS ====================
    fun claimFirstSuperAdmin(fullName: String, instName: String, instCode: String) =
        runMutation("Super Administrator & institution initialized") {
            academicRepo.claimFirstSuperAdmin(fullName, instName, instCode).also {
                if (it.isSuccess) _bootstrapClaimed.value = true
            }
        }

    fun saveStudentProfile(
        fullName: String,
        phoneNumber: String,
        matricNumber: String,
        institutionId: String,
        facultyId: String,
        departmentId: String,
        programme: String,
        level: String,
        academicSession: String,
        semester: String,
        isExisting: Boolean
    ) {
        val admins = institutions.value.firstOrNull { it.id == institutionId }?.adminUids ?: emptyList()
        runMutation("Profile saved successfully") {
            academicRepo.saveStudentProfile(
                fullName, phoneNumber, matricNumber, institutionId, facultyId, departmentId,
                programme, level, academicSession, semester, admins, isExisting
            )
        }
    }

    fun registerCourse(course: Course) =
        runMutation("Registered for ${course.courseCode}") {
            academicRepo.registerForCourse(course, currentAdminUids.value)
        }

    fun dropCourse(registrationId: String, courseCode: String) =
        runMutation("Dropped $courseCode") {
            academicRepo.dropCourseRegistration(registrationId)
        }

    fun createInstitution(name: String, code: String, address: String, contactEmail: String, session: String, semester: String) =
        runMutation("Institution $code created") {
            academicRepo.createInstitution(name, code, address, contactEmail, session, semester)
        }

    fun createFaculty(institutionId: String, name: String, building: String, dean: String) =
        runMutation("Faculty $name created") {
            academicRepo.createFaculty(institutionId, name, building, dean, currentAdminUids.value)
        }

    fun createDepartment(institutionId: String, facultyId: String, name: String, hod: String, office: String) =
        runMutation("Department $name created") {
            academicRepo.createDepartment(institutionId, facultyId, name, hod, office, currentAdminUids.value)
        }

    fun createCourse(course: Course) =
        runMutation("Course ${course.courseCode} created") {
            academicRepo.createCourse(course, currentAdminUids.value)
        }

    fun deleteCourse(courseId: String, institutionId: String) =
        runMutation("Course removed") {
            academicRepo.deleteCourse(courseId, institutionId, currentAdminUids.value)
        }

    fun createLecturer(lecturer: Lecturer) =
        runMutation("Lecturer ${lecturer.fullName} added") {
            academicRepo.createLecturer(lecturer, currentAdminUids.value)
        }

    fun createLecture(lecture: Lecture) =
        runMutation("Lecture scheduled for ${lecture.courseCode}") {
            academicRepo.createLecture(lecture, currentAdminUids.value)
        }

    fun updateLectureStatus(lecture: Lecture, newStatus: String) =
        runMutation("Lecture marked $newStatus") {
            academicRepo.updateLectureStatus(lecture.id, newStatus, lecture.institutionId, currentAdminUids.value)
        }

    fun createExamination(exam: Examination, context: Context) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                academicRepo.createExamination(exam, currentAdminUids.value).fold(
                    onSuccess = {
                        val prefs = preferences.value
                        if (prefs.examReminders && exam.examEpochMillis > System.currentTimeMillis()) {
                            ReminderScheduler.scheduleExamReminders(
                                context = context,
                                examId = exam.courseId + exam.examDate,
                                courseCode = exam.courseCode,
                                examEpochMillis = exam.examEpochMillis,
                                location = "${exam.building} • ${exam.hall}",
                                enable7d = prefs.examReminder7d,
                                enable3d = prefs.examReminder3d,
                                enable1d = prefs.examReminder1d,
                                enable1h = prefs.examReminder1h
                            )
                        }
                        _feedbackMessage.tryEmit("Exam timetable published for ${exam.courseCode}")
                    },
                    onFailure = { _feedbackMessage.tryEmit(it.localizedMessage ?: "Failed to publish exam") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun scheduleExamReminderForStudent(exam: Examination, context: Context) {
        val prefs = preferences.value
        if (exam.examEpochMillis <= System.currentTimeMillis()) {
            _feedbackMessage.tryEmit("Exam date is in the past")
            return
        }
        ReminderScheduler.scheduleExamReminders(
            context = context,
            examId = exam.id,
            courseCode = exam.courseCode,
            examEpochMillis = exam.examEpochMillis,
            location = "${exam.building} • ${exam.hall}",
            enable7d = prefs.examReminder7d,
            enable3d = prefs.examReminder3d,
            enable1d = prefs.examReminder1d,
            enable1h = prefs.examReminder1h
        )
        _feedbackMessage.tryEmit("Reminders armed (7d, 3d, 1d, 1h) for ${exam.courseCode}")
    }

    fun createAssessment(assessment: Assessment, answerKey: Map<String, String>) =
        runMutation("Assessment '${assessment.assessmentTitle}' published") {
            studentRepo.createAssessment(assessment, answerKey)
        }

    fun releaseAssessmentAnswers(assessmentId: String, release: Boolean) =
        runMutation(if (release) "Answers released to students" else "Answers hidden") {
            studentRepo.releaseAssessmentAnswers(assessmentId, release)
        }

    fun submitAssessment(assessment: Assessment, studentName: String, answers: Map<String, String>) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                studentRepo.submitAssessment(assessment, studentName, answers, currentAdminUids.value).fold(
                    onSuccess = { autoScore ->
                        val note = if (assessment.answersReleased) "Submitted! Objective score: $autoScore/${assessment.totalMarks}"
                        else "Assessment submitted successfully! Awaiting release."
                        _feedbackMessage.tryEmit(note)
                    },
                    onFailure = { _feedbackMessage.tryEmit(it.localizedMessage ?: "Submission failed") }
                )
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun gradeAssessmentSubmission(submissionId: String, marks: Int, feedback: String) =
        runMutation("Assessment graded") {
            studentRepo.gradeAssessmentSubmission(submissionId, marks, feedback)
        }

    fun savePersonalResultEstimate(result: ResultRecord) =
        runMutation("Personal score estimate saved") {
            studentRepo.savePersonalResultEstimate(result, currentAdminUids.value)
        }

    fun publishOfficialResult(result: ResultRecord) =
        runMutation("Official result published for ${result.courseCode}") {
            studentRepo.publishOfficialResult(result, currentAdminUids.value)
        }

    fun deletePersonalResult(resultId: String) =
        runMutation("Personal estimate deleted") {
            studentRepo.deletePersonalResult(resultId)
        }

    fun createHandout(handout: Handout) =
        runMutation("Handout '${handout.title}' uploaded") {
            studentRepo.createHandout(handout)
        }

    fun deleteHandout(materialId: String) =
        runMutation("Handout deleted") {
            studentRepo.deleteHandout(materialId)
        }

    fun toggleFavoriteHandout(handout: Handout, isFav: Boolean) =
        runMutation(if (isFav) "Removed from favorites" else "Saved to favorites") {
            studentRepo.toggleFavoriteMaterial(handout, isFav)
        }

    fun createFeeObligation(payment: PaymentRecord) =
        runMutation("Fee record created for ${payment.studentName}") {
            studentRepo.createFeeObligation(payment, currentAdminUids.value)
        }

    fun submitPaymentReference(paymentId: String, reference: String, dateStr: String) =
        runMutation("Payment reference submitted for admin verification") {
            studentRepo.submitPaymentReference(paymentId, reference, dateStr)
        }

    fun verifyPayment(paymentId: String, approved: Boolean) =
        runMutation(if (approved) "Payment verified & receipt issued" else "Payment rejected") {
            studentRepo.verifyPayment(paymentId, approved)
        }

    fun createAssignment(assignment: Assignment) =
        runMutation("Assignment '${assignment.title}' created") {
            studentRepo.createAssignment(assignment)
        }

    fun submitAssignment(assignment: Assignment, studentName: String, text: String, fileUrl: String, fileName: String) =
        runMutation("Assignment submitted") {
            studentRepo.submitAssignment(assignment, studentName, text, fileUrl, fileName, currentAdminUids.value)
        }

    fun gradeAssignmentSubmission(submissionId: String, score: Int, feedback: String) =
        runMutation("Assignment graded") {
            studentRepo.gradeAssignmentSubmission(submissionId, score, feedback)
        }

    fun recordAttendance(record: AttendanceRecord) =
        runMutation("Attendance marked ${record.attendanceStatus}") {
            studentRepo.recordAttendance(record, currentAdminUids.value)
        }

    fun sendNotification(notification: AppNotification) =
        runMutation("Notification sent") {
            studentRepo.createNotification(notification, currentAdminUids.value)
        }

    fun markNotificationRead(id: String) {
        viewModelScope.launch { studentRepo.markNotificationRead(id) }
    }

    fun saveReadingTracker(tracker: ReadingTracker) =
        runMutation("Reading goal created") {
            studentRepo.saveReadingTracker(tracker)
        }

    fun updateReadingProgress(tracker: ReadingTracker, completedPages: Int, addedMinutes: Int, chapters: Int) =
        runMutation("Reading progress updated") {
            studentRepo.updateReadingProgress(tracker, completedPages, addedMinutes, chapters)
        }

    fun deleteReadingTracker(trackerId: String) =
        runMutation("Reading goal removed") {
            studentRepo.deleteReadingTracker(trackerId)
        }

    fun savePersonalNote(note: PersonalNote) =
        runMutation("Note saved") {
            studentRepo.savePersonalNote(note)
        }

    fun deletePersonalNote(noteId: String) =
        runMutation("Note deleted") {
            studentRepo.deletePersonalNote(noteId)
        }

    fun saveCalendarEvent(event: CalendarEvent) =
        runMutation("Calendar event added") {
            studentRepo.saveCalendarEvent(event)
        }

    fun deleteCalendarEvent(eventId: String) =
        runMutation("Calendar event deleted") {
            studentRepo.deleteCalendarEvent(eventId)
        }

    fun saveImportantDocument(doc: ImportantDocument) =
        runMutation("Document added to vault") {
            studentRepo.saveImportantDocument(doc)
        }

    fun deleteImportantDocument(docId: String) =
        runMutation("Document deleted") {
            studentRepo.deleteImportantDocument(docId)
        }

    fun submitSupportTicket(ticket: SupportTicket) =
        runMutation("Support ticket submitted") {
            studentRepo.submitSupportTicket(ticket, currentAdminUids.value)
        }

    fun resolveSupportTicket(ticketId: String, status: String, response: String) =
        runMutation("Support ticket updated") {
            studentRepo.resolveSupportTicket(ticketId, status, response)
        }

    fun updateUserRoleAndStatus(targetUser: UserProfile, role: UserRole, status: AccountStatus) =
        runMutation("Updated ${targetUser.fullName} to ${role.name}") {
            academicRepo.updateUserRoleAndStatus(targetUser, role, status, currentAdminUids.value)
        }

    fun updateSystemSettings(institutionId: String, session: String, semester: String, maxGpaScale: Double) =
        runMutation("System settings updated") {
            academicRepo.updateSystemSettings(institutionId, session, semester, maxGpaScale, currentAdminUids.value)
        }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun updateReminderToggle(key: String, enabled: Boolean) {
        viewModelScope.launch { prefsRepo.updateReminderToggle(key, enabled) }
    }

    fun saveCalculatorState(memory: Double, degreeMode: Boolean, history: List<String>) {
        viewModelScope.launch { prefsRepo.saveCalculatorState(memory, degreeMode, history) }
    }
}
