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
    val groupId: String = "",
    val academicYear: AcademicYear,
    val assignedDepartmentIds: List<String> = emptyList(),
    val canManageDepartmentHeads: Boolean = false,
    val rosterBound: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isApproved: Boolean
        get() = verificationStatus == VerificationStatus.APPROVED

    val isDepartmentHead: Boolean
        get() = role == UserRole.DEPARTMENT_HEAD && isApproved

    val isDean: Boolean
        get() = role == UserRole.DEAN && isApproved

    val isSystemAdmin: Boolean
        get() = role == UserRole.SYSTEM_ADMIN && isApproved

    val isStaff: Boolean
        get() = isSystemAdmin || isDean || isDepartmentHead

    fun canViewDepartment(targetDepartmentId: String): Boolean =
        isSystemAdmin || ((isDean || isDepartmentHead) && targetDepartmentId in assignedDepartmentIds)

    fun canManageDepartment(targetDepartmentId: String): Boolean =
        isSystemAdmin || (isDepartmentHead && targetDepartmentId in assignedDepartmentIds)

    fun canManageDepartmentHeadsIn(targetDepartmentId: String): Boolean =
        isSystemAdmin || (isDean && canManageDepartmentHeads && targetDepartmentId in assignedDepartmentIds)

    fun isIdentityLockedForStudentEdit(): Boolean =
        !isStaff && (rosterBound || isApproved)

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
        if (groupId.isNotBlank()) {
            keys.add("dept:$departmentId|group:$groupId")
            keys.add("dept:$departmentId|group:$groupId|year:${academicYear.name}")
            if (majorId.isNotBlank()) {
                keys.add("dept:$departmentId|major:$majorId|group:$groupId")
                keys.add("dept:$departmentId|major:$majorId|group:$groupId|year:${academicYear.name}")
            }
        }
        return keys.toList()
    }
}
