package com.example.data.remote.dto

import androidx.annotation.Keep
import com.example.domain.model.AcademicYear
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val uid: String = "",
    val displayName: String = "",
    val studentNumber: String = "",
    val role: String = UserRole.STUDENT.name,
    val verificationStatus: String = VerificationStatus.PENDING.name,
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: String = AcademicYear.YEAR_1.name,
    val assignedDepartmentIds: List<String> = emptyList(),
    val assignedCourseCodes: List<String> = emptyList(),
    val canManageDepartmentHeads: Boolean = false,
    val canApproveStudents: Boolean = false,
    val canManageContentAndSchedules: Boolean = false,
    val delegationExpiresAt: Timestamp? = null,
    val statusReason: String = "",
    val rosterBound: Boolean = false,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): UserProfile = UserProfile(
        uid = uid.ifBlank { id },
        displayName = displayName,
        studentNumber = studentNumber,
        role = UserRole.fromRaw(role),
        verificationStatus = VerificationStatus.fromRaw(verificationStatus),
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = AcademicYear.fromRaw(academicYear),
        assignedDepartmentIds = assignedDepartmentIds,
        assignedCourseCodes = assignedCourseCodes,
        canManageDepartmentHeads = canManageDepartmentHeads,
        canApproveStudents = canApproveStudents,
        canManageContentAndSchedules = canManageContentAndSchedules,
        delegationExpiresAtMillis = delegationExpiresAt?.toDate()?.time ?: 0L,
        statusReason = statusReason,
        rosterBound = rosterBound,
        notificationsEnabled = notificationsEnabled,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )
}
