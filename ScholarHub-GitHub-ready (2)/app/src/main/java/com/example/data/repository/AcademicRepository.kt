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

class AcademicRepository(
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

    fun observeUserProfile(userId: String): Flow<UserProfile?> =
        db.collection("users").document(userId)
            .snapshots()
            .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeInstitutions(): Flow<List<Institution>> =
        db.collection("institutions")
            .snapshots()
            .map { snap -> snap.toObjects(Institution::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeFaculties(institutionId: String): Flow<List<Faculty>> =
        db.collection("faculties")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(Faculty::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeDepartments(institutionId: String): Flow<List<Department>> =
        db.collection("departments")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(Department::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeCourses(institutionId: String): Flow<List<Course>> =
        db.collection("courses")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(Course::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeCourseRegistrations(studentId: String): Flow<List<CourseRegistration>> =
        db.collection("course_registrations")
            .whereEqualTo("studentId", studentId)
            .snapshots()
            .map { snap -> snap.toObjects(CourseRegistration::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeLecturers(institutionId: String): Flow<List<Lecturer>> =
        db.collection("lecturers")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(Lecturer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeLectures(institutionId: String): Flow<List<Lecture>> =
        db.collection("lectures")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(Lecture::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeExaminations(institutionId: String): Flow<List<Examination>> =
        db.collection("examinations")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(Examination::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeSystemSettings(institutionId: String): Flow<List<SystemSettings>> =
        db.collection("system_settings")
            .whereEqualTo("institutionId", institutionId)
            .snapshots()
            .map { snap -> snap.toObjects(SystemSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

    fun observeManagedUsers(adminUid: String, isBootstrap: Boolean, institutionId: String): Flow<List<UserProfile>> {
        val query = if (isBootstrap) {
            db.collection("users").whereEqualTo("institutionId", institutionId)
        } else {
            db.collection("users").whereArrayContains("adminUids", adminUid)
        }
        return query.snapshots()
            .map { snap -> snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
    }

    fun observeAuditLogs(adminUid: String, isBootstrap: Boolean, institutionId: String): Flow<List<AuditLog>> {
        val query = if (isBootstrap) {
            db.collection("audit_logs").whereEqualTo("institutionId", institutionId)
        } else {
            db.collection("audit_logs").whereArrayContains("adminUids", adminUid)
        }
        return query.snapshots()
            .map { snap ->
                snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
    }

    suspend fun isBootstrapClaimed(): Result<Boolean> = try {
        requireUserId()
        val snap = db.collection("system_config").document("bootstrap").get().await()
        Result.success(snap.exists())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.GET, "system_config/bootstrap")
        Result.failure(e)
    }

    suspend fun claimFirstSuperAdmin(
        fullName: String,
        institutionName: String,
        institutionCode: String
    ): Result<String> = try {
        val uid = requireUserId()
        val email = auth.currentUser?.email ?: throw IllegalStateException("Email missing on account")
        val instRef = db.collection("institutions").document()
        val instId = instRef.id

        // Step 1: Write admin registry & bootstrap claim atomically
        db.runBatch { batch ->
            batch.set(
                db.collection("admins").document(uid),
                mapOf(
                    "uid" to uid,
                    "email" to email,
                    "role" to UserRole.SUPER_ADMIN.name,
                    "institutionId" to instId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("system_config").document("bootstrap"),
                mapOf(
                    "claimedByUid" to uid,
                    "claimedByEmail" to email,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()

        // Step 2: Create initial institution, default system settings, and admin user profile
        db.runBatch { batch ->
            batch.set(
                instRef,
                mapOf(
                    "institutionName" to institutionName.trim(),
                    "institutionCode" to institutionCode.trim().uppercase(),
                    "institutionLogo" to "",
                    "address" to "",
                    "contactEmail" to email,
                    "academicSessions" to listOf("2026/2027", "2025/2026"),
                    "activeSession" to "2026/2027",
                    "activeSemester" to "First Semester",
                    "adminUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("system_settings").document(instId),
                mapOf(
                    "institutionId" to instId,
                    "academicSession" to "2026/2027",
                    "activeSemester" to "First Semester",
                    "maxGpaScale" to 5.0,
                    "gradingScale" to SystemSettings.defaultGradingScale5().map {
                        mapOf("grade" to it.grade, "minScore" to it.minScore, "maxScore" to it.maxScore, "gradePoint" to it.gradePoint)
                    },
                    "notificationSettings" to mapOf("exams" to true, "lectures" to true),
                    "applicationSettings" to mapOf("currency" to "NGN"),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("users").document(uid),
                mapOf(
                    "userId" to uid,
                    "fullName" to fullName.trim(),
                    "email" to email,
                    "phoneNumber" to "",
                    "profilePhoto" to (auth.currentUser?.photoUrl?.toString() ?: ""),
                    "matricNumber" to "ADMIN-001",
                    "institutionId" to instId,
                    "facultyId" to "",
                    "departmentId" to "",
                    "programme" to "Administration",
                    "level" to "Staff",
                    "academicSession" to "2026/2027",
                    "semester" to "First Semester",
                    "role" to UserRole.SUPER_ADMIN.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "adminUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()

        logAudit("CLAIM_SUPER_ADMIN", "users", uid, "Initialized Super Admin & institution $institutionCode", instId, listOf(uid))
        Result.success(instId)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "admins")
        Result.failure(e)
    }

    suspend fun saveStudentProfile(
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
        adminUids: List<String>,
        isExistingProfile: Boolean
    ): Result<Unit> = try {
        val uid = requireUserId()
        val email = auth.currentUser?.email ?: ""
        val photo = auth.currentUser?.photoUrl?.toString() ?: ""
        val docRef = db.collection("users").document(uid)
        if (isExistingProfile) {
            docRef.update(
                mapOf(
                    "fullName" to fullName.trim(),
                    "phoneNumber" to phoneNumber.trim(),
                    "matricNumber" to matricNumber.trim(),
                    "institutionId" to institutionId,
                    "facultyId" to facultyId,
                    "departmentId" to departmentId,
                    "programme" to programme.trim(),
                    "level" to level,
                    "academicSession" to academicSession,
                    "semester" to semester,
                    "adminUids" to adminUids,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else {
            val isBootstrap = email.equals("iykjoseph220@gmail.com", ignoreCase = true)
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "fullName" to fullName.trim(),
                    "email" to email,
                    "phoneNumber" to phoneNumber.trim(),
                    "profilePhoto" to photo,
                    "matricNumber" to matricNumber.trim(),
                    "institutionId" to institutionId,
                    "facultyId" to facultyId,
                    "departmentId" to departmentId,
                    "programme" to programme.trim(),
                    "level" to level,
                    "academicSession" to academicSession,
                    "semester" to semester,
                    "role" to if (isBootstrap) UserRole.SUPER_ADMIN.name else UserRole.STUDENT.name,
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "adminUids" to adminUids,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "users")
        Result.failure(e)
    }

    suspend fun createInstitution(
        name: String,
        code: String,
        address: String,
        contactEmail: String,
        activeSession: String,
        activeSemester: String
    ): Result<String> = try {
        val uid = requireUserId()
        val ref = db.collection("institutions").document()
        ref.set(
            mapOf(
                "institutionName" to name.trim(),
                "institutionCode" to code.trim().uppercase(),
                "institutionLogo" to "",
                "address" to address.trim(),
                "contactEmail" to contactEmail.trim(),
                "academicSessions" to listOf(activeSession.trim(), "2025/2026"),
                "activeSession" to activeSession.trim(),
                "activeSemester" to activeSemester,
                "adminUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("CREATE_INSTITUTION", "institutions", ref.id, "Created $name ($code)", ref.id, listOf(uid))
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "institutions")
        Result.failure(e)
    }

    suspend fun createFaculty(institutionId: String, name: String, building: String, dean: String, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("faculties").document()
        ref.set(
            mapOf(
                "facultyName" to name.trim(),
                "institutionId" to institutionId,
                "buildingName" to building.trim(),
                "deanName" to dean.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("CREATE_FACULTY", "faculties", ref.id, "Created faculty $name", institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "faculties")
        Result.failure(e)
    }

    suspend fun createDepartment(
        institutionId: String,
        facultyId: String,
        name: String,
        hodName: String,
        officeLocation: String,
        adminUids: List<String>
    ): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("departments").document()
        ref.set(
            mapOf(
                "departmentName" to name.trim(),
                "facultyId" to facultyId,
                "institutionId" to institutionId,
                "hodName" to hodName.trim(),
                "officeLocation" to officeLocation.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("CREATE_DEPARTMENT", "departments", ref.id, "Created department $name", institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "departments")
        Result.failure(e)
    }

    suspend fun createCourse(course: Course, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("courses").document()
        ref.set(
            mapOf(
                "courseCode" to course.courseCode.trim().uppercase(),
                "courseTitle" to course.courseTitle.trim(),
                "courseDescription" to course.courseDescription.trim(),
                "creditUnit" to course.creditUnit,
                "institutionId" to course.institutionId,
                "departmentId" to course.departmentId,
                "facultyId" to course.facultyId,
                "level" to course.level,
                "semester" to course.semester,
                "academicSession" to course.academicSession,
                "lecturerIds" to course.lecturerIds,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("CREATE_COURSE", "courses", ref.id, "Created course ${course.courseCode}", course.institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "courses")
        Result.failure(e)
    }

    suspend fun deleteCourse(courseId: String, institutionId: String, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        db.collection("courses").document(courseId).delete().await()
        logAudit("DELETE_COURSE", "courses", courseId, "Deleted course $courseId", institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "courses/$courseId")
        Result.failure(e)
    }

    suspend fun registerForCourse(course: Course, adminUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val docId = "${course.id}_$uid"
        db.collection("course_registrations").document(docId).set(
            mapOf(
                "studentId" to uid,
                "institutionId" to course.institutionId,
                "courseId" to course.id,
                "courseCode" to course.courseCode,
                "courseTitle" to course.courseTitle,
                "creditUnit" to course.creditUnit,
                "academicSession" to course.academicSession,
                "semester" to course.semester,
                "status" to "REGISTERED",
                "adminUids" to adminUids,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "course_registrations")
        Result.failure(e)
    }

    suspend fun dropCourseRegistration(registrationId: String): Result<Unit> = try {
        requireUserId()
        db.collection("course_registrations").document(registrationId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "course_registrations/$registrationId")
        Result.failure(e)
    }

    suspend fun createLecturer(lecturer: Lecturer, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("lecturers").document()
        ref.set(
            mapOf(
                "userId" to lecturer.userId,
                "fullName" to lecturer.fullName.trim(),
                "email" to lecturer.email.trim(),
                "phoneNumber" to lecturer.phoneNumber.trim(),
                "profilePhoto" to lecturer.profilePhoto,
                "departmentId" to lecturer.departmentId,
                "institutionId" to lecturer.institutionId,
                "officeLocation" to lecturer.officeLocation.trim(),
                "officeHours" to lecturer.officeHours.trim(),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (lecturer.userId.isNotBlank()) {
            db.collection("lecturer_roles").document(lecturer.userId).set(
                mapOf(
                    "uid" to lecturer.userId,
                    "email" to lecturer.email.trim(),
                    "institutionId" to lecturer.institutionId,
                    "adminUids" to adminUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        logAudit("CREATE_LECTURER", "lecturers", ref.id, "Added lecturer ${lecturer.fullName}", lecturer.institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "lecturers")
        Result.failure(e)
    }

    suspend fun createLecture(lecture: Lecture, adminUids: List<String>): Result<Unit> = try {
        val uid = requireUserId()
        val ref = db.collection("lectures").document()
        ref.set(
            mapOf(
                "courseId" to lecture.courseId,
                "courseCode" to lecture.courseCode.trim().uppercase(),
                "courseTitle" to lecture.courseTitle.trim(),
                "lecturerId" to lecture.lecturerId,
                "lecturerName" to lecture.lecturerName.trim(),
                "institutionId" to lecture.institutionId,
                "dayOfWeek" to lecture.dayOfWeek,
                "lectureDate" to lecture.lectureDate.trim(),
                "startTime" to lecture.startTime.trim(),
                "endTime" to lecture.endTime.trim(),
                "building" to lecture.building.trim(),
                "hall" to lecture.hall.trim(),
                "roomNumber" to lecture.roomNumber.trim(),
                "departmentId" to lecture.departmentId,
                "level" to lecture.level,
                "semester" to lecture.semester,
                "academicSession" to lecture.academicSession,
                "status" to lecture.status,
                "createdBy" to uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("CREATE_LECTURE", "lectures", ref.id, "Scheduled ${lecture.courseCode} at ${lecture.hall}", lecture.institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "lectures")
        Result.failure(e)
    }

    suspend fun updateLectureStatus(lectureId: String, status: String, institutionId: String, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        db.collection("lectures").document(lectureId).update(
            mapOf(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("UPDATE_LECTURE_STATUS", "lectures", lectureId, "Updated status to $status", institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "lectures/$lectureId")
        Result.failure(e)
    }

    suspend fun createExamination(exam: Examination, adminUids: List<String>): Result<Unit> = try {
        requireUserId()
        val ref = db.collection("examinations").document()
        ref.set(
            mapOf(
                "courseId" to exam.courseId,
                "courseCode" to exam.courseCode.trim().uppercase(),
                "courseTitle" to exam.courseTitle.trim(),
                "institutionId" to exam.institutionId,
                "examDate" to exam.examDate.trim(),
                "examEpochMillis" to exam.examEpochMillis,
                "startTime" to exam.startTime.trim(),
                "endTime" to exam.endTime.trim(),
                "building" to exam.building.trim(),
                "hall" to exam.hall.trim(),
                "seatNumber" to exam.seatNumber.trim(),
                "examinationType" to exam.examinationType.trim(),
                "examinationInstructions" to exam.examinationInstructions.trim(),
                "academicSession" to exam.academicSession,
                "semester" to exam.semester,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("CREATE_EXAM", "examinations", ref.id, "Published exam for ${exam.courseCode}", exam.institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "examinations")
        Result.failure(e)
    }

    suspend fun updateUserRoleAndStatus(
        targetUser: UserProfile,
        newRole: UserRole,
        newStatus: AccountStatus,
        adminUids: List<String>
    ): Result<Unit> = try {
        requireUserId()
        db.collection("users").document(targetUser.userId).update(
            mapOf(
                "role" to newRole.name,
                "accountStatus" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (newRole == UserRole.SUPER_ADMIN || newRole == UserRole.INSTITUTION_ADMIN) {
            db.collection("admins").document(targetUser.userId).set(
                mapOf(
                    "uid" to targetUser.userId,
                    "email" to targetUser.email,
                    "role" to newRole.name,
                    "institutionId" to targetUser.institutionId,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } else if (newRole == UserRole.LECTURER) {
            db.collection("lecturer_roles").document(targetUser.userId).set(
                mapOf(
                    "uid" to targetUser.userId,
                    "email" to targetUser.email,
                    "institutionId" to targetUser.institutionId,
                    "adminUids" to adminUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }
        logAudit(
            "UPDATE_USER_ACCESS",
            "users",
            targetUser.userId,
            "Set ${targetUser.email} to ${newRole.name} / ${newStatus.name}",
            targetUser.institutionId,
            adminUids
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "users/${targetUser.userId}")
        Result.failure(e)
    }

    suspend fun updateSystemSettings(
        institutionId: String,
        academicSession: String,
        activeSemester: String,
        maxGpaScale: Double,
        adminUids: List<String>
    ): Result<Unit> = try {
        requireUserId()
        val scale = if (maxGpaScale <= 4.0) SystemSettings.defaultGradingScale4() else SystemSettings.defaultGradingScale5()
        db.collection("system_settings").document(institutionId).set(
            mapOf(
                "institutionId" to institutionId,
                "academicSession" to academicSession.trim(),
                "activeSemester" to activeSemester,
                "maxGpaScale" to maxGpaScale,
                "gradingScale" to scale.map {
                    mapOf("grade" to it.grade, "minScore" to it.minScore, "maxScore" to it.maxScore, "gradePoint" to it.gradePoint)
                },
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        db.collection("institutions").document(institutionId).update(
            mapOf(
                "activeSession" to academicSession.trim(),
                "activeSemester" to activeSemester,
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        logAudit("UPDATE_SYSTEM_SETTINGS", "system_settings", institutionId, "Session $academicSession ($activeSemester), Scale $maxGpaScale", institutionId, adminUids)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "system_settings/$institutionId")
        Result.failure(e)
    }

    suspend fun logAudit(
        action: String,
        targetCollection: String,
        targetId: String,
        details: String,
        institutionId: String,
        adminUids: List<String>
    ) {
        try {
            val user = auth.currentUser ?: return
            db.collection("audit_logs").document().set(
                mapOf(
                    "actorUid" to user.uid,
                    "actorEmail" to (user.email ?: ""),
                    "actorRole" to "STAFF",
                    "action" to action,
                    "targetCollection" to targetCollection,
                    "targetId" to targetId,
                    "details" to details,
                    "institutionId" to institutionId,
                    "adminUids" to adminUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Audit logging must not crash primary workflow if caller is non-staff
        }
    }
}
