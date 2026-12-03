package com.example.domain.repository

import com.example.domain.model.AcademicYear
import com.example.domain.model.College
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicTask
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.RegulationDocument
import com.example.domain.model.TargetedNotification
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import kotlinx.coroutines.flow.Flow

data class AuthUserSession(
    val uid: String,
    val displayName: String,
    val email: String
)

interface AuthRepository {
    fun observeAuthSession(): Flow<AuthUserSession?>
    fun currentSession(): AuthUserSession?
    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUserSession>
    suspend fun signOut(): Result<Unit>
}

interface AcademicCatalogRepository {
    fun observeColleges(includeInactive: Boolean = false): Flow<List<College>>
    fun observeDepartments(includeInactive: Boolean = false): Flow<List<Department>>
    fun observeMajors(includeInactive: Boolean = false): Flow<List<Major>>
    suspend fun seedInitialCatalogIfEmpty(): Result<Unit>
    suspend fun saveCollege(college: College): Result<Unit>
    suspend fun saveDepartment(department: Department): Result<Unit>
    suspend fun saveMajor(major: Major): Result<Unit>
}

interface UserProfileRepository {
    fun observeUserProfile(uid: String): Flow<UserProfile?>
    fun observeDepartmentUsers(departmentId: String): Flow<List<UserProfile>>
    fun observeAllUsers(): Flow<List<UserProfile>>
    suspend fun upsertOwnEnrollment(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        collegeId: String,
        departmentId: String,
        majorId: String,
        academicYear: AcademicYear,
        isBootstrappedAdmin: Boolean
    ): Result<Unit>
    suspend fun ensureBootstrappedAdminProfile(session: AuthUserSession): Result<Unit>
    suspend fun updateVerificationStatus(
        targetUid: String,
        newStatus: VerificationStatus
    ): Result<Unit>
    suspend fun assignRoleAndDepartments(
        targetUid: String,
        role: UserRole,
        verificationStatus: VerificationStatus,
        assignedDepartmentIds: List<String>
    ): Result<Unit>
    suspend fun updateNotificationsEnabled(uid: String, enabled: Boolean): Result<Unit>
}

interface PostRepository {
    fun observePublishedPostsForStudent(profile: UserProfile): Flow<List<AcademicPost>>
    fun observeDepartmentPosts(departmentId: String): Flow<List<AcademicPost>>
    fun observeAllPosts(): Flow<List<AcademicPost>>
    fun observeRecentAnnouncements(profile: UserProfile, managementDeptId: String?): Flow<List<AcademicPost>>
    suspend fun getPostById(postId: String): Result<AcademicPost?>
    suspend fun savePost(post: AcademicPost, isNew: Boolean): Result<String>
    suspend fun updatePostStatus(
        postId: String,
        newStatus: PostStatus,
        updatedByUid: String
    ): Result<Unit>
    suspend fun seedInitialAnnouncementsIfEmpty(creatorUid: String, creatorName: String): Result<Unit>
}

interface NotificationRepository {
    fun observeNotificationsForStudent(profile: UserProfile): Flow<List<TargetedNotification>>
    fun observeDepartmentNotifications(departmentId: String): Flow<List<TargetedNotification>>
    fun observeAllNotifications(): Flow<List<TargetedNotification>>
    fun observeReadNotificationIds(uid: String): Flow<Set<String>>
    suspend fun createTargetedNotification(
        postId: String,
        title: String,
        body: String,
        category: PostCategory,
        departmentId: String,
        audienceKey: String,
        createdByUid: String
    ): Result<Unit>
    suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit>
}

interface AuditLogRepository {
    fun observeAuditLogs(departmentId: String?): Flow<List<AuditLogEntry>>
    suspend fun recordLog(
        action: String,
        actorUid: String,
        actorName: String,
        departmentId: String,
        targetType: String,
        targetId: String,
        summary: String
    ): Result<Unit>
}

interface ScheduleRepository {
    fun observeDepartmentSchedule(departmentId: String, includeInactive: Boolean): Flow<List<CourseScheduleEntry>>
    fun observeAllSchedules(): Flow<List<CourseScheduleEntry>>
    suspend fun saveScheduleEntry(entry: CourseScheduleEntry, isNew: Boolean): Result<String>
    suspend fun deleteScheduleEntry(scheduleId: String): Result<Unit>
    suspend fun seedInitialScheduleIfEmpty(creatorUid: String): Result<Unit>
}

interface RegulationRepository {
    fun observeRegulationsForStudent(departmentId: String): Flow<List<RegulationDocument>>
    fun observeRegulationsForDepartmentHead(assignedDepartmentIds: List<String>): Flow<List<RegulationDocument>>
    fun observeAllRegulations(): Flow<List<RegulationDocument>>
    suspend fun saveRegulation(regulation: RegulationDocument, isNew: Boolean): Result<String>
    suspend fun deleteRegulation(regulationId: String): Result<Unit>
    suspend fun seedInitialRegulationsIfEmpty(creatorUid: String): Result<Unit>
}

interface TaskRepository {
    fun observeTasksForStudent(profile: UserProfile): Flow<List<AcademicTask>>
    fun observeDepartmentTasks(departmentId: String): Flow<List<AcademicTask>>
    fun observeAllTasks(): Flow<List<AcademicTask>>
    suspend fun setTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit>
    suspend fun saveTask(task: AcademicTask, isNew: Boolean): Result<String>
    suspend fun deleteTask(taskId: String): Result<Unit>
    suspend fun seedInitialTasksIfEmpty(creatorUid: String, creatorName: String): Result<Unit>
}
