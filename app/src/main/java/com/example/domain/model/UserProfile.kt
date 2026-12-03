package com.example.domain.model

data class UserProfile(
    val uid: String,
    val displayName: String,
    val studentNumber: String,
    val role: UserRole,
    val verificationStatus: VerificationStatus,
    val collegeId: String,
    val departmentId: String,
    val majorId: String,
    val academicYear: AcademicYear,
    val assignedDepartmentIds: List<String> = emptyList(),
    val notificationsEnabled: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isApproved: Boolean
        get() = verificationStatus == VerificationStatus.APPROVED

    val isDepartmentHead: Boolean
        get() = role == UserRole.DEPARTMENT_HEAD && isApproved

    val isSystemAdmin: Boolean
        get() = role == UserRole.SYSTEM_ADMIN && isApproved

    val isStaff: Boolean
        get() = isSystemAdmin || isDepartmentHead

    fun canManageDepartment(targetDepartmentId: String): Boolean =
        isSystemAdmin || (isDepartmentHead && targetDepartmentId in assignedDepartmentIds)

    fun studentAudienceKeys(): List<String> {
        if (departmentId.isBlank()) return emptyList()
        val keys = linkedSetOf(
            "dept:$departmentId",
            "dept:$departmentId|year:${academicYear.name}"
        )
        if (majorId.isNotBlank()) {
            keys.add("dept:$departmentId|major:$majorId")
            keys.add("dept:$departmentId|major:$majorId|year:${academicYear.name}")
        }
        return keys.toList()
    }
}
