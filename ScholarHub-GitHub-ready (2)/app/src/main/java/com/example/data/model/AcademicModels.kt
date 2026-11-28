package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole {
    SUPER_ADMIN,
    INSTITUTION_ADMIN,
    LECTURER,
    STUDENT;

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class AccountStatus {
    ACTIVE,
    SUSPENDED;

    companion object {
        fun fromRaw(raw: String?): AccountStatus =
            entries.firstOrNull { it.name == raw } ?: ACTIVE
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val profilePhoto: String = "",
    val matricNumber: String = "",
    val institutionId: String = "",
    val facultyId: String = "",
    val departmentId: String = "",
    val programme: String = "",
    val level: String = "100 Level",
    val academicSession: String = "2026/2027",
    val semester: String = "First Semester",
    val role: String = UserRole.STUDENT.name,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: UserRole get() = UserRole.fromRaw(role)
    val parsedStatus: AccountStatus get() = AccountStatus.fromRaw(accountStatus)
}

@Keep
@IgnoreExtraProperties
data class Institution(
    @DocumentId val id: String = "",
    val institutionName: String = "",
    val institutionCode: String = "",
    val institutionLogo: String = "",
    val address: String = "",
    val contactEmail: String = "",
    val academicSessions: List<String> = listOf("2026/2027", "2025/2026"),
    val activeSession: String = "2026/2027",
    val activeSemester: String = "First Semester",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Faculty(
    @DocumentId val id: String = "",
    val facultyName: String = "",
    val institutionId: String = "",
    val buildingName: String = "",
    val deanName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Department(
    @DocumentId val id: String = "",
    val departmentName: String = "",
    val facultyId: String = "",
    val institutionId: String = "",
    val hodName: String = "",
    val officeLocation: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Course(
    @DocumentId val id: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val courseDescription: String = "",
    val creditUnit: Int = 3,
    val institutionId: String = "",
    val departmentId: String = "",
    val facultyId: String = "",
    val level: String = "100 Level",
    val semester: String = "First Semester",
    val academicSession: String = "2026/2027",
    val lecturerIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CourseRegistration(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val institutionId: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val creditUnit: Int = 3,
    val academicSession: String = "2026/2027",
    val semester: String = "First Semester",
    val status: String = "REGISTERED",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Lecturer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phoneNumber: String = "",
    val profilePhoto: String = "",
    val departmentId: String = "",
    val institutionId: String = "",
    val officeLocation: String = "",
    val officeHours: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Lecture(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val lecturerId: String = "",
    val lecturerName: String = "",
    val institutionId: String = "",
    val dayOfWeek: String = "Monday",
    val lectureDate: String = "",
    val startTime: String = "09:00",
    val endTime: String = "11:00",
    val building: String = "",
    val hall: String = "",
    val roomNumber: String = "",
    val departmentId: String = "",
    val level: String = "100 Level",
    val semester: String = "First Semester",
    val academicSession: String = "2026/2027",
    val status: String = "SCHEDULED",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Examination(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val institutionId: String = "",
    val examDate: String = "",
    val examEpochMillis: Long = 0L,
    val startTime: String = "09:00",
    val endTime: String = "12:00",
    val building: String = "",
    val hall: String = "",
    val seatNumber: String = "",
    val examinationType: String = "Semester Exam",
    val examinationInstructions: String = "",
    val academicSession: String = "2026/2027",
    val semester: String = "First Semester",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssessmentQuestion(
    val id: String = "",
    val prompt: String = "",
    val type: String = "MCQ", // MCQ, TRUE_FALSE, SHORT_ANSWER
    val options: List<String> = emptyList(),
    val marks: Int = 5
)

@Keep
@IgnoreExtraProperties
data class Assessment(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val institutionId: String = "",
    val lecturerId: String = "",
    val assessmentTitle: String = "",
    val assessmentType: String = "QUIZ", // QUIZ, TEST, CA, EXAMINATION
    val questions: List<AssessmentQuestion> = emptyList(),
    val durationMinutes: Int = 20,
    val totalMarks: Int = 20,
    val passMarks: Int = 10,
    val deadline: String = "",
    val published: Boolean = true,
    val answersReleased: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssessmentAnswerKey(
    @DocumentId val id: String = "",
    val assessmentId: String = "",
    val correctAnswers: Map<String, String> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssessmentSubmission(
    @DocumentId val id: String = "",
    val assessmentId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val courseId: String = "",
    val institutionId: String = "",
    val lecturerId: String = "",
    val assessmentTitle: String = "",
    val assessmentType: String = "QUIZ",
    val answers: Map<String, String> = emptyMap(),
    val totalMarks: Int = 0,
    val obtainedMarks: Int = 0,
    val status: String = "IN_PROGRESS", // IN_PROGRESS, SUBMITTED, GRADED
    val lecturerFeedback: String = "",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val submittedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ResultRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val institutionId: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val courseTitle: String = "",
    val continuousAssessmentScore: Double = 0.0,
    val examinationScore: Double = 0.0,
    val totalScore: Double = 0.0,
    val grade: String = "F",
    val gradePoint: Double = 0.0,
    val creditUnit: Int = 3,
    val academicSession: String = "2026/2027",
    val semester: String = "First Semester",
    val recordSource: String = "PERSONAL_ESTIMATE", // OFFICIAL, PERSONAL_ESTIMATE
    val publicationStatus: String = "DRAFT", // DRAFT, PUBLISHED
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Handout(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val institutionId: String = "",
    val semester: String = "First Semester",
    val title: String = "",
    val description: String = "",
    val fileUrl: String = "",
    val inlineContent: String = "",
    val fileType: String = "PDF",
    val fileSize: Long = 0L,
    val uploadedBy: String = "",
    val uploaderName: String = "",
    val accessLevel: String = "COURSE", // INSTITUTION, DEPARTMENT, COURSE
    @ServerTimestamp val uploadedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PaymentRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val institutionId: String = "",
    val paymentType: String = "TUITION",
    val paymentDescription: String = "",
    val amount: Double = 0.0,
    val currency: String = "NGN",
    val academicSession: String = "2026/2027",
    val semester: String = "First Semester",
    val paymentReference: String = "",
    val paymentStatus: String = "PENDING", // PENDING, AWAITING_VERIFICATION, VERIFIED, REJECTED
    val paymentDate: String = "",
    val deadline: String = "",
    val receiptUrl: String = "",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Assignment(
    @DocumentId val id: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val institutionId: String = "",
    val title: String = "",
    val description: String = "",
    val instructions: String = "",
    val attachmentUrl: String = "",
    val deadline: String = "",
    val maximumScore: Int = 20,
    val lecturerId: String = "",
    val lecturerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssignmentSubmission(
    @DocumentId val id: String = "",
    val assignmentId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val institutionId: String = "",
    val lecturerId: String = "",
    val submittedFileUrl: String = "",
    val submittedFileName: String = "",
    val submissionText: String = "",
    val score: Int = 0,
    val feedback: String = "",
    val status: String = "SUBMITTED", // SUBMITTED, GRADED
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val submittedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val institutionId: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val lectureId: String = "",
    val attendanceDate: String = "",
    val attendanceStatus: String = "PRESENT", // PRESENT, ABSENT, EXCUSED
    val recordedBy: String = "",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val institutionId: String = "",
    val title: String = "",
    val message: String = "",
    val notificationType: String = "ANNOUNCEMENT",
    val relatedRecordId: String = "",
    val scheduledAt: String = "",
    val readStatus: Boolean = false,
    val deliveryStatus: String = "DELIVERED",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReadingTracker(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val readingTitle: String = "",
    val goalType: String = "DAILY", // DAILY, WEEKLY
    val targetPages: Int = 20,
    val completedPages: Int = 0,
    val completedChapters: Int = 0,
    val minutesSpent: Int = 0,
    val targetDate: String = "",
    val progressPercentage: Int = 0,
    val status: String = "ACTIVE", // ACTIVE, COMPLETED
    @ServerTimestamp val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PersonalNote(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val courseId: String = "",
    val courseCode: String = "",
    val title: String = "",
    val content: String = "",
    val tags: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val title: String = "",
    val description: String = "",
    val eventDate: String = "",
    val startTime: String = "09:00",
    val endTime: String = "10:00",
    val eventType: String = "PERSONAL",
    val reminderEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GradeScaleEntry(
    val grade: String = "A",
    val minScore: Double = 70.0,
    val maxScore: Double = 100.0,
    val gradePoint: Double = 5.0
)

@Keep
@IgnoreExtraProperties
data class SystemSettings(
    @DocumentId val id: String = "",
    val institutionId: String = "",
    val academicSession: String = "2026/2027",
    val activeSemester: String = "First Semester",
    val maxGpaScale: Double = 5.0,
    val gradingScale: List<GradeScaleEntry> = defaultGradingScale5(),
    val notificationSettings: Map<String, Boolean> = emptyMap(),
    val applicationSettings: Map<String, String> = emptyMap(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    companion object {
        fun defaultGradingScale5(): List<GradeScaleEntry> = listOf(
            GradeScaleEntry("A", 70.0, 100.0, 5.0),
            GradeScaleEntry("B", 60.0, 69.99, 4.0),
            GradeScaleEntry("C", 50.0, 59.99, 3.0),
            GradeScaleEntry("D", 45.0, 49.99, 2.0),
            GradeScaleEntry("E", 40.0, 44.99, 1.0),
            GradeScaleEntry("F", 0.0, 39.99, 0.0)
        )

        fun defaultGradingScale4(): List<GradeScaleEntry> = listOf(
            GradeScaleEntry("A", 70.0, 100.0, 4.0),
            GradeScaleEntry("B", 60.0, 69.99, 3.0),
            GradeScaleEntry("C", 50.0, 59.99, 2.0),
            GradeScaleEntry("D", 45.0, 49.99, 1.0),
            GradeScaleEntry("F", 0.0, 44.99, 0.0)
        )
    }
}

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val institutionId: String = "",
    val subject: String = "",
    val category: String = "GENERAL", // ACADEMIC, TECHNICAL, FEES, GENERAL
    val message: String = "",
    val status: String = "OPEN", // OPEN, IN_REVIEW, RESOLVED
    val adminResponse: String = "",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val details: String = "",
    val institutionId: String = "",
    val adminUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ImportantDocument(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val title: String = "",
    val category: String = "Admission",
    val fileName: String = "",
    val fileUri: String = "",
    val fileSize: Long = 0L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteMaterial(
    @DocumentId val id: String = "",
    val materialId: String = "",
    val courseCode: String = "",
    val title: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
