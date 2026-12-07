package com.example.data.remote.dto

import androidx.annotation.Keep
import com.example.domain.model.AcademicYear
import com.example.domain.model.AffiliationChangeRequest
import com.example.domain.model.AffiliationRequestStatus
import com.example.domain.model.ImportBatchRecord
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.StudentVerificationMethod
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class StudentRosterDto(
    @DocumentId val id: String = "",
    val studentNumber: String = "",
    val fullName: String = "",
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: String = AcademicYear.YEAR_1.name,
    val universityEmail: String = "",
    val activationCodeSha256: String = "",
    val boundUid: String = "",
    val verificationMethod: String = StudentVerificationMethod.NONE.name,
    val importBatchId: String = "",
    val active: Boolean = true,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): StudentRosterEntry = StudentRosterEntry(
        studentNumber = studentNumber.ifBlank { id },
        fullName = fullName,
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = AcademicYear.fromRaw(academicYear),
        universityEmail = universityEmail,
        activationCodeSha256 = activationCodeSha256,
        boundUid = boundUid,
        verificationMethod = StudentVerificationMethod.fromRaw(verificationMethod),
        importBatchId = importBatchId,
        active = active,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )

    companion object {
        fun toMap(entry: StudentRosterEntry, batchId: String): Map<String, Any> = mapOf(
            "studentNumber" to entry.studentNumber,
            "fullName" to entry.fullName,
            "collegeId" to entry.collegeId,
            "departmentId" to entry.departmentId,
            "majorId" to entry.majorId,
            "groupId" to entry.groupId,
            "academicYear" to entry.academicYear.name,
            "universityEmail" to entry.universityEmail,
            "activationCodeSha256" to entry.activationCodeSha256,
            "boundUid" to entry.boundUid,
            "verificationMethod" to entry.verificationMethod.name,
            "importBatchId" to batchId,
            "active" to entry.active,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class AffiliationChangeRequestDto(
    @DocumentId val id: String = "",
    val uid: String = "",
    val studentName: String = "",
    val currentStudentNumber: String = "",
    val currentDepartmentId: String = "",
    val requestedStudentNumber: String = "",
    val requestedCollegeId: String = "",
    val requestedDepartmentId: String = "",
    val requestedMajorId: String = "",
    val requestedGroupId: String = "",
    val requestedAcademicYear: String = AcademicYear.YEAR_1.name,
    val reason: String = "",
    val status: String = AffiliationRequestStatus.PENDING.name,
    val reviewedByUid: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): AffiliationChangeRequest = AffiliationChangeRequest(
        id = id,
        uid = uid,
        studentName = studentName,
        currentStudentNumber = currentStudentNumber,
        currentDepartmentId = currentDepartmentId,
        requestedStudentNumber = requestedStudentNumber,
        requestedCollegeId = requestedCollegeId,
        requestedDepartmentId = requestedDepartmentId,
        requestedMajorId = requestedMajorId,
        requestedGroupId = requestedGroupId,
        requestedAcademicYear = AcademicYear.fromRaw(requestedAcademicYear),
        reason = reason,
        status = AffiliationRequestStatus.fromRaw(status),
        reviewedByUid = reviewedByUid,
        reviewNote = reviewNote,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )
}

@Keep
@IgnoreExtraProperties
data class ImportBatchDto(
    @DocumentId val id: String = "",
    val importType: String = "",
    val departmentId: String = "",
    val fileName: String = "",
    val totalRows: Long = 0L,
    val createdCount: Long = 0L,
    val updatedCount: Long = 0L,
    val skippedCount: Long = 0L,
    val failedCount: Long = 0L,
    val partialFailureSummary: String = "",
    val uploadedByUid: String = "",
    val uploadedByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): ImportBatchRecord = ImportBatchRecord(
        id = id,
        importType = importType,
        departmentId = departmentId,
        fileName = fileName,
        totalRows = totalRows.toInt(),
        createdCount = createdCount.toInt(),
        updatedCount = updatedCount.toInt(),
        skippedCount = skippedCount.toInt(),
        failedCount = failedCount.toInt(),
        partialFailureSummary = partialFailureSummary,
        uploadedByUid = uploadedByUid,
        uploadedByName = uploadedByName,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L
    )
}
