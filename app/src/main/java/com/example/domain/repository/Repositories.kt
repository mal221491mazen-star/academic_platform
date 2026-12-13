package com.example.domain.repository

import com.example.domain.model.AcademicYear
import com.example.domain.model.AffiliationChangeRequest
import com.example.domain.model.AffiliationRequestStatus
import com.example.domain.model.College
import com.example.domain.model.Department
import com.example.domain.model.ImportBatchRecord
import com.example.domain.model.Major
import com.example.domain.model.NotificationDispatchLog
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicPostScope
import com.example.domain.model.AcademicTask
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.RegulationDocument
import com.example.domain.model.RegulationScope
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.StudentVerificationMethod
import com.example.domain.model.StudyGroup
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

sealed class RosterClaimOutcome {
    data class BoundSuccess(
        val rosterEntry: StudentRosterEntry,
        val method: StudentVerificationMethod
    ) : RosterClaimOutcome()

    data class PendingManualReview(
        val reasonAr: String,
        val matchedEntry: StudentRosterEntry? = null
    ) : RosterClaimOutcome()

    data class ConflictBlocked(
        val reasonAr: String
    ) : RosterClaimOutcome()
}

data class BatchCommitOutcome(
    val batchId: String,
    val createdCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val failedCount: Int,
    val failedDetails: List<String> = emptyList()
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
    fun observeStudyGroups(includeInactive: Boolean = false): Flow<List<StudyGroup>>
    suspend fun seedInitialCatalogIfEmpty(): Result<Unit>
    suspend fun saveCollege(college: College): Result<Unit>
    suspend fun saveDepartment(department: Department): Result<Unit>
    suspend fun saveMajor(major: Major): Result<Unit>
    suspend fun saveStudyGroup(studyGroup: StudyGroup): Result<Unit>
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
        groupId: String = "",
        academicYear: AcademicYear
    ): Result<Unit>
    suspend fun ensureBootstrappedAdminProfile(session: AuthUserSession): Result<Unit>
    suspend fun updateVerificationStatus(
        targetUid: String,
        newStatus: VerificationStatus,
        reason: String = ""
    ): Result<Unit>
    suspend fun updateAffiliationByStaff(
        targetUid: String,
        studentNumber: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        rosterBound: Boolean
    ): Result<Unit>
    suspend fun assignRoleAndDepartments(
        targetUid: String,
        role: UserRole,
        verificationStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        canManageDepartmentHeads: Boolean = false,
        assignedCourseCodes: List<String> = emptyList(),
        canApproveStudents: Boolean = false,
        canManageContentAndSchedules: Boolean = false,
        delegationExpiresAtMillis: Long = 0L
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
    suspend fun updatePostPinned(
        postId: String,
        pinned: Boolean,
        updatedByUid: String
    ): Result<Unit>
    suspend fun seedInitialAnnouncementsIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String? = null
    ): Result<Unit>
}

interface NotificationRepository {
    fun observeNotificationsForStudent(profile: UserProfile): Flow<List<TargetedNotification>>
    fun observeDepartmentNotifications(departmentId: String): Flow<List<TargetedNotification>>
    fun observeAllNotifications(): Flow<List<TargetedNotification>>
    fun observeReadNotificationIds(uid: String): Flow<Set<String>>
    fun observeNotificationDispatches(departmentId: String?): Flow<List<NotificationDispatchLog>>
    suspend fun createTargetedNotification(
        postId: String,
        title: String,
        body: String,
        category: PostCategory,
        departmentId: String,
        groupId: String = "",
        audienceKey: String,
        createdByUid: String
    ): Result<String>
    suspend fun recordNotificationDispatchLog(log: NotificationDispatchLog): Result<Unit>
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
        summary: String,
        outcome: String = "SUCCESS",
        scope: String = ""
    ): Result<Unit>
}

interface ScheduleRepository {
    fun observeStudentSchedule(profile: UserProfile): Flow<List<CourseScheduleEntry>>
    fun observeDepartmentSchedule(departmentId: String, includeInactive: Boolean): Flow<List<CourseScheduleEntry>>
    fun observeAllSchedules(): Flow<List<CourseScheduleEntry>>
    suspend fun saveScheduleEntry(entry: CourseScheduleEntry, isNew: Boolean): Result<String>
    suspend fun saveScheduleEntriesBatch(
        creates: List<CourseScheduleEntry>,
        updates: List<CourseScheduleEntry>,
        actorUid: String,
        batchId: String
    ): Result<BatchCommitOutcome>
    suspend fun deleteScheduleEntry(scheduleId: String): Result<Unit>
    suspend fun seedInitialScheduleIfEmpty(creatorUid: String, departmentId: String? = null): Result<Unit>
}

data class UploadedFileResult(
    val storagePath: String,
    val downloadUrl: String,
    val sanitizedFileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

interface CloudStorageRepository {
    suspend fun uploadRegulationPdf(
        localUriString: String,
        scope: RegulationScope,
        departmentId: String,
        regulationId: String,
        originalFileName: String,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedFileResult>

    suspend fun uploadPostAttachment(
        localUriString: String,
        scope: AcademicPostScope,
        departmentId: String,
        postId: String,
        originalFileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedFileResult>

    suspend fun uploadTaskAttachment(
        localUriString: String,
        departmentId: String,
        taskId: String,
        originalFileName: String,
        mimeType: String,
        onProgress: (Float) -> Unit = {}
    ): Result<UploadedFileResult>

    suspend fun downloadStorageFile(
        urlOrReference: String,
        destinationFile: java.io.File,
        onProgress: (Float) -> Unit = {}
    ): Result<java.io.File>

    fun isFirebaseStorageUrl(urlOrRef: String): Boolean
}

interface RegulationRepository {
    fun observeRegulationsForStudent(departmentId: String): Flow<List<RegulationDocument>>
    fun observeRegulationsForDepartmentHead(assignedDepartmentIds: List<String>): Flow<List<RegulationDocument>>
    fun observeAllRegulations(): Flow<List<RegulationDocument>>
    fun allocateRegulationId(): String
    suspend fun saveRegulation(regulation: RegulationDocument, isNew: Boolean): Result<String>
    suspend fun deleteRegulation(regulationId: String): Result<Unit>
    suspend fun seedInitialRegulationsIfEmpty(creatorUid: String, departmentId: String? = null): Result<Unit>
}

interface TaskRepository {
    fun observeTasksForStudent(profile: UserProfile): Flow<List<AcademicTask>>
    fun observeDepartmentTasks(departmentId: String): Flow<List<AcademicTask>>
    fun observeAllTasks(): Flow<List<AcademicTask>>
    suspend fun setTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit>
    suspend fun saveTask(task: AcademicTask, isNew: Boolean): Result<String>
    suspend fun deleteTask(taskId: String): Result<Unit>
    suspend fun seedInitialTasksIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String? = null
    ): Result<Unit>
}

interface RosterAndImportRepository {
    fun observeDepartmentRoster(departmentId: String): Flow<List<StudentRosterEntry>>
    fun observeAllRoster(): Flow<List<StudentRosterEntry>>
    fun observeImportBatches(departmentId: String?): Flow<List<ImportBatchRecord>>
    fun observeAffiliationChangeRequests(departmentId: String?): Flow<List<AffiliationChangeRequest>>
    fun observeMyAffiliationChangeRequests(uid: String): Flow<List<AffiliationChangeRequest>>

    suspend fun attemptRosterSelfBind(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        activationCode: String?
    ): Result<RosterClaimOutcome>

    suspend fun commitStudentRosterBatch(
        entriesToUpsert: List<StudentRosterEntry>,
        plainActivationCodesByStudentNumber: Map<String, String>,
        departmentId: String,
        fileName: String,
        totalRows: Int,
        skippedCount: Int,
        preFailedCount: Int,
        actorUid: String,
        actorName: String,
        batchId: String
    ): Result<BatchCommitOutcome>

    suspend fun recordScheduleImportBatch(
        record: ImportBatchRecord
    ): Result<Unit>

    suspend fun submitAffiliationChangeRequest(
        request: AffiliationChangeRequest
    ): Result<String>

    suspend fun reviewAffiliationChangeRequest(
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewerUid: String,
        reviewNote: String
    ): Result<Unit>
}
