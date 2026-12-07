package com.example.domain.model

data class StudentRosterEntry(
    val studentNumber: String,
    val fullName: String,
    val collegeId: String,
    val departmentId: String,
    val majorId: String,
    val groupId: String,
    val academicYear: AcademicYear,
    val universityEmail: String = "",
    val activationCodeSha256: String = "",
    val boundUid: String = "",
    val verificationMethod: StudentVerificationMethod = StudentVerificationMethod.NONE,
    val importBatchId: String = "",
    val active: Boolean = true,
    val updatedAtMillis: Long = 0L
)

data class AffiliationChangeRequest(
    val id: String,
    val uid: String,
    val studentName: String,
    val currentStudentNumber: String,
    val currentDepartmentId: String,
    val requestedStudentNumber: String,
    val requestedCollegeId: String,
    val requestedDepartmentId: String,
    val requestedMajorId: String,
    val requestedGroupId: String,
    val requestedAcademicYear: AcademicYear,
    val reason: String,
    val status: AffiliationRequestStatus = AffiliationRequestStatus.PENDING,
    val reviewedByUid: String = "",
    val reviewNote: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)

data class ImportBatchRecord(
    val id: String,
    val importType: String, // "STUDENT_ROSTER" | "COURSE_SCHEDULE"
    val departmentId: String,
    val fileName: String,
    val totalRows: Int,
    val createdCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val partialFailureSummary: String = "",
    val uploadedByUid: String,
    val uploadedByName: String,
    val createdAtMillis: Long = 0L
)

data class NotificationDispatchLog(
    val id: String,
    val notificationId: String,
    val postId: String,
    val departmentId: String,
    val groupId: String,
    val audienceKey: String,
    val targetedCount: Int,
    val successCount: Int,
    val failureCount: Int,
    val summary: String,
    val dispatchedByUid: String,
    val createdAtMillis: Long = 0L
)
