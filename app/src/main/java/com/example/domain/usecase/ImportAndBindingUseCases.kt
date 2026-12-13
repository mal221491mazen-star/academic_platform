package com.example.domain.usecase

import com.example.domain.importer.ImportSecurityHasher
import com.example.domain.importer.ScheduleImportAnalysis
import com.example.domain.importer.ScheduleImportRowStatus
import com.example.domain.importer.StudentImportRowStatus
import com.example.domain.importer.StudentRosterImportAnalysis
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicPostScope
import com.example.domain.model.AcademicYear
import com.example.domain.model.AffiliationChangeRequest
import com.example.domain.model.AffiliationRequestStatus
import com.example.domain.model.ImportBatchRecord
import com.example.domain.model.NotificationDispatchLog
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.StudyGroup
import com.example.domain.model.UserProfile
import com.example.domain.repository.AcademicCatalogRepository
import com.example.domain.repository.AuditLogRepository
import com.example.domain.repository.AuthUserSession
import com.example.domain.repository.BatchCommitOutcome
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.PostRepository
import com.example.domain.repository.RosterAndImportRepository
import com.example.domain.repository.RosterClaimOutcome
import com.example.domain.repository.ScheduleRepository
import java.util.UUID

data class StudentRosterCommitResult(
    val batchOutcome: BatchCommitOutcome,
    val issuedActivationCodes: Map<String, String> = emptyMap()
)

data class SchedulePublishCommitResult(
    val batchOutcome: BatchCommitOutcome,
    val publishedAnnouncementId: String?,
    val dispatchAttempted: Boolean,
    val dispatchSucceeded: Boolean,
    val dispatchErrorMessage: String? = null,
    val targetedStudentCount: Int = 0
)

class SaveStudyGroupUseCase(
    private val catalogRepository: AcademicCatalogRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        studyGroup: StudyGroup
    ): Result<Unit> {
        if (!actor.canManageDepartmentContentIn(studyGroup.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية إدارة مجموعات هذا القسم."))
        }
        if (studyGroup.nameAr.trim().isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم المجموعة الدراسية."))
        }
        val normalized = studyGroup.copy(
            id = studyGroup.id.ifBlank { "grp_${studyGroup.departmentId.take(12)}_${UUID.randomUUID().toString().take(6)}" },
            nameAr = studyGroup.nameAr.trim(),
            code = studyGroup.code.trim().uppercase().ifBlank { studyGroup.nameAr.trim().take(8) }
        )
        val res = catalogRepository.saveStudyGroup(normalized)
        res.onSuccess {
            auditLogRepository.recordLog(
                action = "STUDY_GROUP_SAVED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = normalized.departmentId,
                targetType = "GROUP",
                targetId = normalized.id,
                summary = "حفظ المجموعة الدراسية ${normalized.nameAr} (${normalized.code})",
                scope = normalized.departmentId
            )
        }
        return res
    }
}

class ClaimStudentRosterUseCase(
    private val rosterRepository: RosterAndImportRepository
) {
    suspend operator fun invoke(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        activationCode: String?
    ): Result<RosterClaimOutcome> {
        val cleanNo = ImportSecurityHasher.normalizeDigits(studentNumber).trim()
        if (cleanNo.length < 3 || cleanNo.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم جامعي صحيح (3 أحرف على الأقل)."))
        }
        return rosterRepository.attemptRosterSelfBind(
            session = session,
            displayName = displayName.trim(),
            studentNumber = cleanNo,
            activationCode = activationCode?.trim()
        )
    }
}

class CommitStudentRosterImportUseCase(
    private val rosterRepository: RosterAndImportRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        authorizedDepartmentId: String,
        preview: StudentRosterImportAnalysis
    ): Result<StudentRosterCommitResult> {
        if (!actor.canManageDepartmentContentIn(authorizedDepartmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية استيراد كشوف طلاب هذا القسم."))
        }
        val actionable = preview.rows.filter {
            it.status == StudentImportRowStatus.NEW || it.status == StudentImportRowStatus.UPDATE_PROPOSED
        }
        if (actionable.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا توجد سجلات صالحة وجاهزة للاعتماد في هذه المعاينة."))
        }
        val batchId = "imp_stu_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val entries = mutableListOf<StudentRosterEntry>()
        val plainCodes = mutableMapOf<String, String>()

        actionable.forEach { row ->
            val resolved = row.resolvedEntry ?: return@forEach
            val existingBound = row.existingEntry
            // Generate one-time activation code when none was supplied and no hashed code exists yet
            val plainCode = row.plainActivationCode.takeIf { it.isNotBlank() }
                ?: if (existingBound == null || existingBound.activationCodeSha256.isBlank()) {
                    generateShortActivationCode(resolved.studentNumber)
                } else null

            val hash = if (!plainCode.isNullOrBlank()) {
                plainCodes[resolved.studentNumber] = plainCode
                ImportSecurityHasher.buildActivationTicketKey(resolved.studentNumber, plainCode)
            } else {
                existingBound?.activationCodeSha256.orEmpty()
            }

            entries.add(
                resolved.copy(
                    activationCodeSha256 = hash,
                    boundUid = existingBound?.boundUid.orEmpty(),
                    verificationMethod = existingBound?.verificationMethod ?: resolved.verificationMethod,
                    importBatchId = batchId
                )
            )
        }

        val skippedCount = preview.rows.count { it.status == StudentImportRowStatus.UNCHANGED }
        val preFailedCount = preview.rows.count {
            it.status == StudentImportRowStatus.ERROR ||
                it.status == StudentImportRowStatus.DUPLICATE_IN_FILE ||
                it.status == StudentImportRowStatus.CONFLICT_BOUND
        }

        val outcomeResult = rosterRepository.commitStudentRosterBatch(
            entriesToUpsert = entries,
            plainActivationCodesByStudentNumber = plainCodes,
            departmentId = authorizedDepartmentId,
            fileName = preview.fileName,
            totalRows = preview.totalRows,
            skippedCount = skippedCount,
            preFailedCount = preFailedCount,
            actorUid = actor.uid,
            actorName = actor.displayName,
            batchId = batchId
        )

        return outcomeResult.map { outcome ->
            auditLogRepository.recordLog(
                action = "ROSTER_IMPORT_COMMITTED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = authorizedDepartmentId,
                targetType = "ROSTER",
                targetId = batchId,
                summary = "استيراد طلاب (${preview.fileName}): تم حفظ ${outcome.createdCount}، تخطي $skippedCount، مرفوض ${outcome.failedCount}",
                outcome = if (outcome.failedCount > 0) "PARTIAL" else "SUCCESS",
                scope = authorizedDepartmentId
            )
            StudentRosterCommitResult(
                batchOutcome = outcome,
                issuedActivationCodes = plainCodes
            )
        }
    }

    private fun generateShortActivationCode(studentNumber: String): String {
        val raw = ImportSecurityHasher.sha256Hex("${studentNumber}:${UUID.randomUUID()}")
        return raw.take(6).uppercase()
    }
}

class CommitScheduleImportWithNotificationUseCase(
    private val scheduleRepository: ScheduleRepository,
    private val rosterRepository: RosterAndImportRepository,
    private val postRepository: PostRepository,
    private val notificationRepository: NotificationRepository,
    private val auditLogRepository: AuditLogRepository
) {
    /**
     * Step 1: Saves the schedule batch atomically/reliably BEFORE notification dispatch.
     * Step 2: Records the import batch + audit log.
     * Step 3: If [sendNotification] is true, creates a published announcement and targeted notifications
     * per impacted group/audience, recording aggregate counts in `/notification_dispatches`.
     * Notification failures NEVER roll back the saved schedule.
     */
    suspend operator fun invoke(
        actor: UserProfile,
        authorizedDepartmentId: String,
        collegeId: String,
        preview: ScheduleImportAnalysis,
        sendNotification: Boolean,
        customNotificationTitle: String,
        customNotificationBody: String,
        approvedDepartmentUsers: List<UserProfile>,
        departmentRoster: List<StudentRosterEntry>
    ): Result<SchedulePublishCommitResult> {
        if (!actor.canManageDepartmentContentIn(authorizedDepartmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية استيراد أو نشر جدول هذا القسم."))
        }
        val creates = preview.rows.filter { it.status == ScheduleImportRowStatus.NEW }
            .mapNotNull { it.resolvedEntry }
        val updates = preview.rows.filter { it.status == ScheduleImportRowStatus.UPDATE_PROPOSED }
            .mapNotNull { row ->
                val resolved = row.resolvedEntry ?: return@mapNotNull null
                val existingId = row.matchedExistingId ?: resolved.id.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                resolved.copy(id = existingId)
            }

        if (creates.isEmpty() && updates.isEmpty()) {
            return Result.failure(IllegalArgumentException("لا توجد حصص صالحة وجديدة/معدلة للاعتماد."))
        }

        val batchId = "imp_sch_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val saveOutcome = scheduleRepository.saveScheduleEntriesBatch(
            creates = creates,
            updates = updates,
            actorUid = actor.uid,
            batchId = batchId
        ).getOrElse { return Result.failure(it) }

        val skippedCount = preview.rows.count { it.status == ScheduleImportRowStatus.UNCHANGED }
        val preFailedCount = preview.rows.count {
            it.status == ScheduleImportRowStatus.ERROR ||
                it.status == ScheduleImportRowStatus.DUPLICATE_IN_FILE ||
                it.status == ScheduleImportRowStatus.CONFLICT
        }

        rosterRepository.recordScheduleImportBatch(
            ImportBatchRecord(
                id = batchId,
                importType = "COURSE_SCHEDULE",
                departmentId = authorizedDepartmentId,
                fileName = preview.fileName,
                totalRows = preview.totalRows,
                createdCount = saveOutcome.createdCount,
                updatedCount = saveOutcome.updatedCount,
                skippedCount = skippedCount,
                failedCount = preFailedCount + saveOutcome.failedCount,
                partialFailureSummary = saveOutcome.failedDetails.joinToString(" | ").take(600),
                uploadedByUid = actor.uid,
                uploadedByName = actor.displayName
            )
        )

        auditLogRepository.recordLog(
            action = "SCHEDULE_IMPORT_COMMITTED",
            actorUid = actor.uid,
            actorName = actor.displayName,
            departmentId = authorizedDepartmentId,
            targetType = "SCHEDULE",
            targetId = batchId,
            summary = "استيراد جدول (${preview.fileName}): إضافة ${saveOutcome.createdCount}، تحديث ${saveOutcome.updatedCount}، أخطاء ${preFailedCount + saveOutcome.failedCount}",
            outcome = if (saveOutcome.failedCount > 0) "PARTIAL" else "SUCCESS",
            scope = authorizedDepartmentId
        )

        if (!sendNotification) {
            return Result.success(
                SchedulePublishCommitResult(
                    batchOutcome = saveOutcome,
                    publishedAnnouncementId = null,
                    dispatchAttempted = false,
                    dispatchSucceeded = false
                )
            )
        }

        val impactedEntries = creates + updates
        val targetGroups = impactedEntries.map { it.groupId }.distinct()
        val singleGroupId = if (targetGroups.size == 1) targetGroups.first() else ""
        val singleMajorId = impactedEntries.map { it.majorId }.distinct().let { if (it.size == 1) it.first() else "" }
        val singleYear = impactedEntries.map { it.academicYear }.distinct().let { if (it.size == 1) it.first() else AcademicYear.ALL }

        val audienceKey = AcademicPost.buildAudienceKey(
            departmentId = authorizedDepartmentId,
            majorId = singleMajorId,
            academicYear = singleYear,
            groupId = singleGroupId
        )

        val estimatedCount = estimateTargetAudienceCount(
            departmentId = authorizedDepartmentId,
            majorId = singleMajorId,
            groupId = singleGroupId,
            academicYear = singleYear,
            approvedUsers = approvedDepartmentUsers,
            roster = departmentRoster
        )

        val postTitle = customNotificationTitle.trim().ifBlank { "تحديث جدول المحاضرات" }
        val postBody = customNotificationBody.trim().ifBlank {
            "تم نشر ${saveOutcome.createdCount + saveOutcome.updatedCount} حصة في جدول القسم (${preview.fileName}). افتح تبويب الجدول لمراجعة المواعيد والقاعات."
        }

        val postResult = postRepository.savePost(
            post = AcademicPost(
                id = "",
                title = postTitle.take(180),
                content = postBody.take(4000),
                category = PostCategory.SCHEDULE,
                status = PostStatus.PUBLISHED,
                collegeId = collegeId,
                departmentId = authorizedDepartmentId,
                majorId = singleMajorId,
                groupId = singleGroupId,
                academicYear = singleYear,
                audienceKey = audienceKey,
                notifyAudience = true,
                createdByUid = actor.uid,
                createdByName = actor.displayName,
                updatedByUid = actor.uid,
                publishedAtMillis = System.currentTimeMillis()
            ),
            isNew = true
        )

        val savedPostId = postResult.getOrElse { err ->
            return Result.success(
                SchedulePublishCommitResult(
                    batchOutcome = saveOutcome,
                    publishedAnnouncementId = null,
                    dispatchAttempted = true,
                    dispatchSucceeded = false,
                    dispatchErrorMessage = "تم حفظ الجدول بنجاح، لكن تعذر نشر إشعار التحديث: ${err.localizedMessage ?: "خطأ غير معروف"}",
                    targetedStudentCount = estimatedCount
                )
            )
        }

        val notifResult = notificationRepository.createTargetedNotification(
            postId = savedPostId,
            title = postTitle.take(180),
            body = postBody.take(400),
            category = PostCategory.SCHEDULE,
            departmentId = authorizedDepartmentId,
            groupId = singleGroupId,
            audienceKey = audienceKey,
            createdByUid = actor.uid
        )

        return notifResult.fold(
            onSuccess = { notificationId ->
                notificationRepository.recordNotificationDispatchLog(
                    NotificationDispatchLog(
                        id = "",
                        notificationId = notificationId,
                        postId = savedPostId,
                        departmentId = authorizedDepartmentId,
                        groupId = singleGroupId,
                        audienceKey = audienceKey,
                        targetedCount = estimatedCount,
                        successCount = estimatedCount,
                        failureCount = 0,
                        summary = "تم إرسال تنبيه تحديث الجدول لجمهور ($audienceKey) بعدد متوقع $estimatedCount طالب",
                        dispatchedByUid = actor.uid
                    )
                )
                auditLogRepository.recordLog(
                    action = "SCHEDULE_NOTIFICATION_DISPATCHED",
                    actorUid = actor.uid,
                    actorName = actor.displayName,
                    departmentId = authorizedDepartmentId,
                    targetType = "NOTIFICATION",
                    targetId = notificationId,
                    summary = "إشعار نشر جدول لجمهور $audienceKey ($estimatedCount طالب)",
                    scope = audienceKey
                )
                Result.success(
                    SchedulePublishCommitResult(
                        batchOutcome = saveOutcome,
                        publishedAnnouncementId = savedPostId,
                        dispatchAttempted = true,
                        dispatchSucceeded = true,
                        targetedStudentCount = estimatedCount
                    )
                )
            },
            onFailure = { err ->
                Result.success(
                    SchedulePublishCommitResult(
                        batchOutcome = saveOutcome,
                        publishedAnnouncementId = savedPostId,
                        dispatchAttempted = true,
                        dispatchSucceeded = false,
                        dispatchErrorMessage = "تم حفظ الجدول لكن فشل إرسال الإشعار: ${err.localizedMessage ?: "خطأ غير معروف"}",
                        targetedStudentCount = estimatedCount
                    )
                )
            }
        )
    }

    companion object {
        fun estimateTargetAudienceCount(
            departmentId: String,
            majorId: String,
            groupId: String,
            academicYear: AcademicYear,
            approvedUsers: List<UserProfile>,
            roster: List<StudentRosterEntry>,
            scope: AcademicPostScope = AcademicPostScope.DEPARTMENT,
            isSharedCourse: Boolean = false
        ): Int {
            if (scope == AcademicPostScope.UNIVERSITY) {
                val matchingApproved = approvedUsers.count { u ->
                    u.isApproved && !u.isStaff && !u.isFacultyMember
                }
                val matchingRoster = roster.count { it.active }
                return maxOf(matchingApproved, matchingRoster)
            }
            val effectiveMajorId = if (isSharedCourse) "" else majorId
            val effectiveGroupId = if (isSharedCourse) "" else groupId
            val matchingApproved = approvedUsers.count { u ->
                u.isApproved &&
                    !u.isStaff &&
                    !u.isFacultyMember &&
                    u.departmentId == departmentId &&
                    (effectiveMajorId.isBlank() || u.majorId == effectiveMajorId) &&
                    (effectiveGroupId.isBlank() || u.groupId == effectiveGroupId) &&
                    (academicYear == AcademicYear.ALL || u.academicYear == academicYear)
            }
            val matchingRoster = roster.count { r ->
                r.active &&
                    r.departmentId == departmentId &&
                    (effectiveMajorId.isBlank() || r.majorId == effectiveMajorId) &&
                    (effectiveGroupId.isBlank() || r.groupId == effectiveGroupId) &&
                    (academicYear == AcademicYear.ALL || r.academicYear == academicYear)
            }
            return maxOf(matchingApproved, matchingRoster)
        }
    }
}

class SubmitAffiliationChangeRequestUseCase(
    private val rosterRepository: RosterAndImportRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        requestedStudentNumber: String,
        requestedCollegeId: String,
        requestedDepartmentId: String,
        requestedMajorId: String,
        requestedGroupId: String,
        requestedAcademicYear: AcademicYear,
        reason: String
    ): Result<String> {
        val cleanNo = ImportSecurityHasher.normalizeDigits(requestedStudentNumber).trim()
        val cleanReason = reason.trim()
        if (cleanNo.length < 3 || cleanNo.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الرقم الجامعي المطلوب بشكل صحيح."))
        }
        if (requestedCollegeId.isBlank() || requestedDepartmentId.isBlank() || requestedMajorId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد الكلية والقسم والتخصص المطلوبين."))
        }
        if (requestedAcademicYear == AcademicYear.ALL) {
            return Result.failure(IllegalArgumentException("يرجى تحديد السنة الدراسية."))
        }
        if (cleanReason.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى توضيح سبب طلب التعديل (3 أحرف على الأقل)."))
        }
        return rosterRepository.submitAffiliationChangeRequest(
            AffiliationChangeRequest(
                id = "",
                uid = actor.uid,
                studentName = actor.displayName,
                currentStudentNumber = actor.studentNumber,
                currentDepartmentId = actor.departmentId,
                requestedStudentNumber = cleanNo,
                requestedCollegeId = requestedCollegeId,
                requestedDepartmentId = requestedDepartmentId,
                requestedMajorId = requestedMajorId,
                requestedGroupId = requestedGroupId.trim(),
                requestedAcademicYear = requestedAcademicYear,
                reason = cleanReason
            )
        )
    }
}

class ReviewAffiliationChangeRequestUseCase(
    private val rosterRepository: RosterAndImportRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewNote: String
    ): Result<Unit> {
        val canManage = actor.canApproveStudentsIn(request.currentDepartmentId) ||
            actor.canApproveStudentsIn(request.requestedDepartmentId)
        if (!canManage) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية مراجعة طلبات تعديل الانتساب لهذا القسم."))
        }
        if (decision == AffiliationRequestStatus.APPROVED &&
            request.requestedDepartmentId != request.currentDepartmentId &&
            !actor.isSystemAdmin
        ) {
            return Result.failure(
                IllegalAccessException("نقل الطالب إلى قسم آخر يتطلب اعتماد مسؤول النظام.")
            )
        }
        val res = rosterRepository.reviewAffiliationChangeRequest(
            request = request,
            decision = decision,
            reviewerUid = actor.uid,
            reviewNote = reviewNote.trim()
        )
        res.onSuccess {
            auditLogRepository.recordLog(
                action = "AFFILIATION_REQ_${decision.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = request.currentDepartmentId.ifBlank { request.requestedDepartmentId },
                targetType = "USER",
                targetId = request.uid,
                summary = "${if (decision == AffiliationRequestStatus.APPROVED) "اعتماد" else "رفض"} طلب تعديل انتساب ${request.studentName}",
                scope = request.requestedDepartmentId
            )
        }
        return res
    }
}
