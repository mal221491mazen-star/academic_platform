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
    val assignedCourseCodes: List<String> = emptyList(),
    val canManageDepartmentHeads: Boolean = false,
    val canApproveStudents: Boolean = false,
    val canManageContentAndSchedules: Boolean = false,
    val delegationExpiresAtMillis: Long = 0L,
    val statusReason: String = "",
    val rosterBound: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
) {
    val isApproved: Boolean
        get() = verificationStatus == VerificationStatus.APPROVED

    val isFacultyMember: Boolean
        get() = role == UserRole.FACULTY_MEMBER && isApproved

    val isDepartmentHead: Boolean
        get() = role == UserRole.DEPARTMENT_HEAD && isApproved

    val isDean: Boolean
        get() = role == UserRole.DEAN && isApproved

    val isSystemAdmin: Boolean
        get() = role == UserRole.SYSTEM_ADMIN && isApproved

    val isStaff: Boolean
        get() = isSystemAdmin || isDean || isDepartmentHead

    fun hasActiveDelegation(nowMillis: Long = System.currentTimeMillis()): Boolean =
        delegationExpiresAtMillis == 0L || delegationExpiresAtMillis > nowMillis

    fun hasExpiredDelegation(nowMillis: Long = System.currentTimeMillis()): Boolean =
        isDean &&
            (canManageDepartmentHeads || canApproveStudents || canManageContentAndSchedules) &&
            delegationExpiresAtMillis > 0L &&
            delegationExpiresAtMillis <= nowMillis

    fun canViewDepartment(targetDepartmentId: String): Boolean =
        isSystemAdmin ||
            ((isDean || isDepartmentHead || isFacultyMember) && targetDepartmentId in assignedDepartmentIds)

    fun canApproveStudentsIn(
        targetDepartmentId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean =
        isSystemAdmin ||
            (isDepartmentHead && targetDepartmentId in assignedDepartmentIds) ||
            (isDean && canApproveStudents && hasActiveDelegation(nowMillis) && targetDepartmentId in assignedDepartmentIds)

    fun canManageDepartmentContentIn(
        targetDepartmentId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean =
        isSystemAdmin ||
            (isDepartmentHead && targetDepartmentId in assignedDepartmentIds) ||
            (isDean && canManageContentAndSchedules && hasActiveDelegation(nowMillis) && targetDepartmentId in assignedDepartmentIds)

    fun canManageDepartment(targetDepartmentId: String): Boolean =
        canManageDepartmentContentIn(targetDepartmentId)

    fun canManageDepartmentHeadsIn(
        targetDepartmentId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean =
        isSystemAdmin ||
            (isDean && canManageDepartmentHeads && hasActiveDelegation(nowMillis) && targetDepartmentId in assignedDepartmentIds)

    fun canManageCourse(
        targetDepartmentId: String,
        courseCode: String?,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (canManageDepartmentContentIn(targetDepartmentId, nowMillis)) return true
        if (!isFacultyMember || targetDepartmentId !in assignedDepartmentIds) return false
        val clean = courseCode?.trim().orEmpty()
        return clean.isNotEmpty() && assignedCourseCodes.any { it.equals(clean, ignoreCase = true) }
    }

    fun canCreateAnyCourseContent(
        targetDepartmentId: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean =
        canManageDepartmentContentIn(targetDepartmentId, nowMillis) ||
            (isFacultyMember && targetDepartmentId in assignedDepartmentIds && assignedCourseCodes.isNotEmpty())

    fun isIdentityLockedForStudentEdit(): Boolean =
        !isStaff && !isFacultyMember && (rosterBound || isApproved)

    fun studentAudienceKeys(): List<String> {
        if (departmentId.isBlank()) return emptyList()
        val keys = linkedSetOf(
            "UNIVERSITY",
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
