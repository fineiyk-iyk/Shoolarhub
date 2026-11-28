package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.*
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StudentLifeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("User must be signed in with Google.")

    // ==================== ASSESSMENTS & SUBMISSIONS ====================
    fun observeAssessments(institutionId: String): Flow<List<Assessment>> =
        db.collection("assessments")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { it.toObjects(Assessment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeStudentAssessmentSubmissions(studentId: String): Flow<List<AssessmentSubmission>> =
        db.collection("assessment_submissions")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { it.toObjects(AssessmentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeLecturerAssessmentSubmissions(lecturerId: String): Flow<List<AssessmentSubmission>> =
        db.collection("assessment_submissions")
            .whereEqualTo("lecturerId", lecturerId)
            .snapshots()
            .map { it.toObjects(AssessmentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun createAssessment(
        assessment: Assessment,
        correctAnswers: Map<String, String>
    ): Result<Unit> = try {
        val uid = requireUserId()
        val assessmentRef = db.collection("assessments").document()
        val questionsPayload = assessment.questions.map { q ->
            mapOf(
                "id" to q.id,
                "prompt" to q.prompt,
                "type" to q.type,
                "options" to q.options,
                "marks" to q.marks
            )
        }
        assessmentRef.set(
            mapOf(
                "courseId" to assessment.courseId,
                "courseCode" to assessment.courseCode,
                "institutionId" to assessment.institutionId,
                "lecturerId" to uid,
                "assessmentTitle" to assessment.assessmentTitle.trim(),
                "assessmentType" to assessment.assessmentType,
                "questions" to questionsPayload,
                "durationMinutes" to assessment.durationMinutes,
                "totalMarks" to assessment.totalMarks,
                "passMarks" to assessment.passMarks,
                "deadline" to assessment.deadline,
                "published" to assessment.published,
                "answersReleased" to assessment.answersReleased,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        assessmentRef.collection("answer_keys").document("main").set(
            mapOf(
                "assessmentId" to assessmentRef.id,
                "correctAnswers" to correctAnswers,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "assessments")
        Result.failure(e)
    }

    suspend fun releaseAssessmentAnswers(assessmentId: String, released: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("assessments").document(assessmentId).update("answersReleased", released).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "assessments/$assessmentId")
        Result.failure(e)
    }

    suspend fun submitAssessment(
        assessment: Assessment,
        studentName: String,
        answers: Map<String, String>,
        adminUids: List<String>
    ): Result<Int> = try {
        val uid = requireUserId()
        val subId = "${assessment.id}_$uid"
        val subRef = db.collection("assessment_submissions").document(subId)

        // Submit answers first (locks status to SUBMITTED in Firestore rules)
        subRef.set(
            mapOf(
                "assessmentId" to assessment.id,
                "studentId" to uid,
                "studentName" to studentName,
                "courseId" to assessment.courseId,
                "institutionId" to assessment.institutionId,
                "lecturerId" to assessment.lecturerId,
                "assessmentTitle" to assessment.assessmentTitle,
                "assessmentType" to assessment.assessmentType,
                "answers" to answers,
                "totalMarks" to assessment.totalMarks,
                "obtainedMarks" to 0,
                "status" to "SUBMITTED",
                "lecturerFeedback" to "",
                "adminUids" to adminUids,
                "submittedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // If answersReleased == true, student can now read answer_keys/main for instant score preview
        var autoScore = 0
        if (assessment.answersReleased) {
            try {
                val keySnap = db.collection("assessments").document(assessment.id)
                    .collection("answer_keys").document("main").get().await()
                val key = keySnap.toObject(AssessmentAnswerKey::class.java)
                if (key != null) {
                    for (q in assessment.questions) {
                        if (q.type == "MCQ" || q.type == "TRUE_FALSE") {
                            val expected = key.correctAnswers[q.id]?.trim()
                            val actual = answers[q.id]?.trim()
                            if (!expected.isNullOrEmpty() && expected.equals(actual, ignoreCase = true)) {
                                autoScore += q.marks
                            }
                        }
                    }
                }
            } catch (_: Exception) {
                // Subjective or pending lecturer grading
            }
        }
        Result.success(autoScore)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "assessment_submissions")
        Result.failure(e)
    }

    suspend fun gradeAssessmentSubmission(
        submissionId: String,
        obtainedMarks: Int,
        feedback: String
    ): Result<Unit> = try {
        requireUserId()
        db.collection("assessment_submissions").document(submissionId).update(
            mapOf(
                "obtainedMarks" to obtainedMarks,
                "lecturerFeedback" to feedback.trim(),
                "status" to "GRADED",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "assessment_submissions/$submissionId")
        Result.failure(e)
    }

    // ==================== RESULTS ====================
    fun observeStudentResults(studentId: String): Flow<List<ResultRecord>> =
        db.collection("results")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { it.toObjects(ResultRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun savePersonalResultEstimate(result: ResultRecord, adminUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("results").document()
        ref.set(
            mapOf(
                "studentId" to uid,
                "institutionId" to result.institutionId,
                "courseId" to result.courseId,
                "courseCode" to result.courseCode.trim().uppercase(),
                "courseTitle" to result.courseTitle.trim(),
                "continuousAssessmentScore" to result.continuousAssessmentScore,
                "examinationScore" to result.examinationScore,
                "totalScore" to result.totalScore,
                "grade" to result.grade,
                "gradePoint" to result.gradePoint,
                "creditUnit" to result.creditUnit,
                "academicSession" to result.academicSession,
                "semester" to result.semester,
                "recordSource" to "PERSONAL_ESTIMATE",
                "publicationStatus" to "DRAFT",
                "adminUids" to adminUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "results")
        Result.failure(e)
    }

    suspend fun publishOfficialResult(result: ResultRecord, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("results").document()
        ref.set(
            mapOf(
                "studentId" to result.studentId,
                "institutionId" to result.institutionId,
                "courseId" to result.courseId,
                "courseCode" to result.courseCode.trim().uppercase(),
                "courseTitle" to result.courseTitle.trim(),
                "continuousAssessmentScore" to result.continuousAssessmentScore,
                "examinationScore" to result.examinationScore,
                "totalScore" to result.totalScore,
                "grade" to result.grade,
                "gradePoint" to result.gradePoint,
                "creditUnit" to result.creditUnit,
                "academicSession" to result.academicSession,
                "semester" to result.semester,
                "recordSource" to "OFFICIAL",
                "publicationStatus" to "PUBLISHED",
                "adminUids" to adminUids,
                "publishedAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "results")
        Result.failure(e)
    }

    suspend fun deletePersonalResult(resultId: String): Result<Unit> = try {
        requireUserId()
        db.collection("results").document(resultId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "results/$resultId")
        Result.failure(e)
    }

    // ==================== HANDOUTS & FAVORITES ====================
    fun observeHandouts(institutionId: String): Flow<List<Handout>> =
        db.collection("handouts")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { it.toObjects(Handout::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeFavoriteMaterials(userId: String): Flow<List<FavoriteMaterial>> =
        db.collection("users").document(userId).collection("favorite_materials")
            .snapshots()
            .map { it.toObjects(FavoriteMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun createHandout(handout: Handout): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("handouts").document()
        ref.set(
            mapOf(
                "courseId" to handout.courseId,
                "courseCode" to handout.courseCode,
                "institutionId" to handout.institutionId,
                "semester" to handout.semester,
                "title" to handout.title.trim(),
                "description" to handout.description.trim(),
                "fileUrl" to handout.fileUrl.trim(),
                "inlineContent" to handout.inlineContent,
                "fileType" to handout.fileType,
                "fileSize" to handout.fileSize,
                "uploadedBy" to uid,
                "uploaderName" to handout.uploaderName,
                "accessLevel" to handout.accessLevel,
                "uploadedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "handouts")
        Result.failure(e)
    }

    suspend fun deleteHandout(materialId: String): Result<Unit> = try {
        requireUserId()
        db.collection("handouts").document(materialId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "handouts/$materialId")
        Result.failure(e)
    }

    suspend fun toggleFavoriteMaterial(handout: Handout, isCurrentlyFavorite: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("favorite_materials").document(handout.id)
        if (isCurrentlyFavorite) {
            ref.delete().await()
        } else {
            ref.set(
                mapOf(
                    "materialId" to handout.id,
                    "courseCode" to handout.courseCode,
                    "title" to handout.title,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "favorite_materials")
        Result.failure(e)
    }

    // ==================== PAYMENTS & DUES ====================
    fun observeStudentPayments(studentId: String): Flow<List<PaymentRecord>> =
        db.collection("payments")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAdminPayments(adminUid: String, isBootstrap: Boolean, institutionId: String): Flow<List<PaymentRecord>> {
        val query = if (isBootstrap) {
            db.collection("payments").whereEqualTo("institutionId", institutionId)
        } else {
            db.collection("payments").whereArrayContains("adminUids", adminUid)
        }
        return query.snapshots()
            .map { it.toObjects(PaymentRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    suspend fun createFeeObligation(payment: PaymentRecord, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("payments").document()
        ref.set(
            mapOf(
                "studentId" to payment.studentId,
                "studentName" to payment.studentName,
                "institutionId" to payment.institutionId,
                "paymentType" to payment.paymentType,
                "paymentDescription" to payment.paymentDescription.trim(),
                "amount" to payment.amount,
                "currency" to payment.currency,
                "academicSession" to payment.academicSession,
                "semester" to payment.semester,
                "paymentReference" to payment.paymentReference,
                "paymentStatus" to payment.paymentStatus,
                "paymentDate" to payment.paymentDate,
                "deadline" to payment.deadline,
                "receiptUrl" to payment.receiptUrl,
                "adminUids" to adminUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "payments")
        Result.failure(e)
    }

    suspend fun submitPaymentReference(paymentId: String, reference: String, dateStr: String): Result<Unit> = try {
        requireUserId()
        db.collection("payments").document(paymentId).update(
            mapOf(
                "paymentReference" to reference.trim(),
                "paymentStatus" to "AWAITING_VERIFICATION",
                "paymentDate" to dateStr,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payments/$paymentId")
        Result.failure(e)
    }

    suspend fun verifyPayment(paymentId: String, approved: Boolean): Result<Unit> = try {
        requireUserId()
        db.collection("payments").document(paymentId).update(
            mapOf(
                "paymentStatus" to if (approved) "VERIFIED" else "REJECTED",
                "receiptUrl" to if (approved) "receipt://scholarhub/$paymentId" else "",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "payments/$paymentId")
        Result.failure(e)
    }

    // ==================== ASSIGNMENTS & SUBMISSIONS ====================
    fun observeAssignments(institutionId: String): Flow<List<Assignment>> =
        db.collection("assignments")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { it.toObjects(Assignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeStudentAssignmentSubmissions(studentId: String): Flow<List<AssignmentSubmission>> =
        db.collection("assignment_submissions")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { it.toObjects(AssignmentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeLecturerAssignmentSubmissions(lecturerId: String): Flow<List<AssignmentSubmission>> =
        db.collection("assignment_submissions")
            .whereEqualTo("lecturerId", lecturerId)
            .snapshots()
            .map { it.toObjects(AssignmentSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun createAssignment(assignment: Assignment): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("assignments").document()
        ref.set(
            mapOf(
                "courseId" to assignment.courseId,
                "courseCode" to assignment.courseCode,
                "institutionId" to assignment.institutionId,
                "title" to assignment.title.trim(),
                "description" to assignment.description.trim(),
                "instructions" to assignment.instructions.trim(),
                "attachmentUrl" to assignment.attachmentUrl,
                "deadline" to assignment.deadline.trim(),
                "maximumScore" to assignment.maximumScore,
                "lecturerId" to uid,
                "lecturerName" to assignment.lecturerName,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "assignments")
        Result.failure(e)
    }

    suspend fun submitAssignment(
        assignment: Assignment,
        studentName: String,
        submissionText: String,
        fileUrl: String,
        fileName: String,
        adminUids: List<String>
    ): Result<Unit> = try {
        val uid = requireUserId()
        val docId = "${assignment.id}_$uid"
        db.collection("assignment_submissions").document(docId).set(
            mapOf(
                "assignmentId" to assignment.id,
                "studentId" to uid,
                "studentName" to studentName,
                "institutionId" to assignment.institutionId,
                "lecturerId" to assignment.lecturerId,
                "submittedFileUrl" to fileUrl,
                "submittedFileName" to fileName,
                "submissionText" to submissionText.trim(),
                "score" to 0,
                "feedback" to "",
                "status" to "SUBMITTED",
                "adminUids" to adminUids,
                "submittedAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "assignment_submissions")
        Result.failure(e)
    }

    suspend fun gradeAssignmentSubmission(submissionId: String, score: Int, feedback: String): Result<Unit> = try {
        requireUserId()
        db.collection("assignment_submissions").document(submissionId).update(
            mapOf(
                "score" to score,
                "feedback" to feedback.trim(),
                "status" to "GRADED",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "assignment_submissions/$submissionId")
        Result.failure(e)
    }

    // ==================== ATTENDANCE ====================
    fun observeStudentAttendance(studentId: String): Flow<List<AttendanceRecord>> =
        db.collection("attendance")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { it.toObjects(AttendanceRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun recordAttendance(record: AttendanceRecord, adminUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("attendance").document()
        ref.set(
            mapOf(
                "studentId" to record.studentId,
                "institutionId" to record.institutionId,
                "courseId" to record.courseId,
                "courseCode" to record.courseCode,
                "lectureId" to record.lectureId,
                "attendanceDate" to record.attendanceDate,
                "attendanceStatus" to record.attendanceStatus,
                "recordedBy" to uid,
                "adminUids" to adminUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "attendance")
        Result.failure(e)
    }

    // ==================== NOTIFICATIONS ====================
    fun observeNotifications(userId: String): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }

    suspend fun createNotification(notification: AppNotification, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("notifications").document()
        ref.set(
            mapOf(
                "userId" to notification.userId,
                "institutionId" to notification.institutionId,
                "title" to notification.title.trim(),
                "message" to notification.message.trim(),
                "notificationType" to notification.notificationType,
                "relatedRecordId" to notification.relatedRecordId,
                "scheduledAt" to notification.scheduledAt,
                "readStatus" to false,
                "deliveryStatus" to notification.deliveryStatus,
                "adminUids" to adminUids,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("notifications").document(notificationId).update("readStatus", true).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
        Result.failure(e)
    }

    // ==================== READING TRACKER, NOTES, CALENDAR, DOCS ====================
    fun observeReadingTrackers(userId: String): Flow<List<ReadingTracker>> =
        db.collection("users").document(userId).collection("reading_trackers")
            .snapshots()
            .map { it.toObjects(ReadingTracker::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun saveReadingTracker(tracker: ReadingTracker): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("users").document(uid).collection("reading_trackers").document()
        val pct = if (tracker.targetPages > 0) ((tracker.completedPages * 100) / tracker.targetPages).coerceIn(0, 100) else 0
        ref.set(
            mapOf(
                "studentId" to uid,
                "courseId" to tracker.courseId,
                "courseCode" to tracker.courseCode,
                "readingTitle" to tracker.readingTitle.trim(),
                "goalType" to tracker.goalType,
                "targetPages" to tracker.targetPages,
                "completedPages" to tracker.completedPages,
                "completedChapters" to tracker.completedChapters,
                "minutesSpent" to tracker.minutesSpent,
                "targetDate" to tracker.targetDate,
                "progressPercentage" to pct,
                "status" to if (pct >= 100) "COMPLETED" else "ACTIVE",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reading_trackers")
        Result.failure(e)
    }

    suspend fun updateReadingProgress(
        tracker: ReadingTracker,
        newCompletedPages: Int,
        addedMinutes: Int,
        newCompletedChapters: Int
    ): Result<Unit> = try {
        val uid = requireUserId()
        val clampedPages = newCompletedPages.coerceIn(0, tracker.targetPages)
        val pct = if (tracker.targetPages > 0) ((clampedPages * 100) / tracker.targetPages).coerceIn(0, 100) else 0
        val completed = pct >= 100
        db.collection("users").document(uid).collection("reading_trackers").document(tracker.id)
            .update(
                mapOf(
                    "completedPages" to clampedPages,
                    "completedChapters" to newCompletedChapters,
                    "minutesSpent" to (tracker.minutesSpent + addedMinutes),
                    "progressPercentage" to pct,
                    "status" to if (completed) "COMPLETED" else "ACTIVE",
                    "updatedAt" to FieldValue.serverTimestamp()
                ).let { if (completed) it + ("completedAt" to FieldValue.serverTimestamp()) else it }
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "reading_trackers/${tracker.id}")
        Result.failure(e)
    }

    suspend fun deleteReadingTracker(trackerId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("reading_trackers").document(trackerId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "reading_trackers/$trackerId")
        Result.failure(e)
    }

    fun observePersonalNotes(userId: String): Flow<List<PersonalNote>> =
        db.collection("users").document(userId).collection("personal_notes")
            .snapshots()
            .map { snap ->
                snap.toObjects(PersonalNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }

    suspend fun savePersonalNote(note: PersonalNote): Result<Unit> = try {
        val uid = requireUserId()
        val col = db.collection("users").document(uid).collection("personal_notes")
        if (note.id.isBlank()) {
            col.document().set(
                mapOf(
                    "studentId" to uid,
                    "courseId" to note.courseId,
                    "courseCode" to note.courseCode,
                    "title" to note.title.trim(),
                    "content" to note.content.trim(),
                    "tags" to note.tags.take(15),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            col.document(note.id).update(
                mapOf(
                    "courseId" to note.courseId,
                    "courseCode" to note.courseCode,
                    "title" to note.title.trim(),
                    "content" to note.content.trim(),
                    "tags" to note.tags.take(15),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "personal_notes")
        Result.failure(e)
    }

    suspend fun deletePersonalNote(noteId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("personal_notes").document(noteId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "personal_notes/$noteId")
        Result.failure(e)
    }

    fun observeCalendarEvents(userId: String): Flow<List<CalendarEvent>> =
        db.collection("users").document(userId).collection("calendar_events")
            .snapshots()
            .map { it.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun saveCalendarEvent(event: CalendarEvent): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("calendar_events").document().set(
            mapOf(
                "studentId" to uid,
                "title" to event.title.trim(),
                "description" to event.description.trim(),
                "eventDate" to event.eventDate.trim(),
                "startTime" to event.startTime.trim(),
                "endTime" to event.endTime.trim(),
                "eventType" to event.eventType,
                "reminderEnabled" to event.reminderEnabled,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "calendar_events")
        Result.failure(e)
    }

    suspend fun deleteCalendarEvent(eventId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("calendar_events").document(eventId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "calendar_events/$eventId")
        Result.failure(e)
    }

    fun observeImportantDocuments(userId: String): Flow<List<ImportantDocument>> =
        db.collection("users").document(userId).collection("important_documents")
            .snapshots()
            .map { it.toObjects(ImportantDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    suspend fun saveImportantDocument(doc: ImportantDocument): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("important_documents").document().set(
            mapOf(
                "studentId" to uid,
                "title" to doc.title.trim(),
                "category" to doc.category.trim(),
                "fileName" to doc.fileName.trim(),
                "fileUri" to doc.fileUri,
                "fileSize" to doc.fileSize,
                "notes" to doc.notes.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "important_documents")
        Result.failure(e)
    }

    suspend fun deleteImportantDocument(docId: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("users").document(uid).collection("important_documents").document(docId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "important_documents/$docId")
        Result.failure(e)
    }

    // ==================== SUPPORT TICKETS ====================
    fun observeStudentSupportTickets(studentId: String): Flow<List<SupportTicket>> =
        db.collection("support_tickets")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { it.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeAdminSupportTickets(adminUid: String, isBootstrap: Boolean, institutionId: String): Flow<List<SupportTicket>> {
        val query = if (isBootstrap) {
            db.collection("support_tickets").whereEqualTo("institutionId", institutionId)
        } else {
            db.collection("support_tickets").whereArrayContains("adminUids", adminUid)
        }
        return query.snapshots()
            .map { it.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    suspend fun submitSupportTicket(ticket: SupportTicket, adminUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("support_tickets").document().set(
            mapOf(
                "studentId" to uid,
                "studentName" to ticket.studentName,
                "institutionId" to ticket.institutionId,
                "subject" to ticket.subject.trim(),
                "category" to ticket.category,
                "message" to ticket.message.trim(),
                "status" to "OPEN",
                "adminResponse" to "",
                "adminUids" to adminUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "support_tickets")
        Result.failure(e)
    }

    suspend fun resolveSupportTicket(ticketId: String, status: String, response: String): Result<Unit> = try {
        requireUserId()
        db.collection("support_tickets").document(ticketId).update(
            mapOf(
                "status" to status,
                "adminResponse" to response.trim(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "support_tickets/$ticketId")
        Result.failure(e)
    }
}
