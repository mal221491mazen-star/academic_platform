package com.example.features.governance.model

import com.example.core.audit.AuditModel
import com.example.core.catalog.CatalogModel
import com.example.core.identity.UserProfileModel
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.AffiliationRequestStatus
import com.example.core.model.AuditLogEntry
import com.example.core.model.Department
import com.example.core.model.ImportBatchRecord
import com.example.core.model.Major
import com.example.core.model.StudentRosterCommitResult
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.roster.RosterModel
import com.example.core.spreadsheet.ImportSecurityHasher
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class StudentImportUiState(
    val isParsing: Boolean = false,
    val isCommitting: Boolean = false,
    val analysis: StudentRosterImportAnalysis? = null,
    val parseError: String? = null,
    val commitResult: StudentRosterCommitResult? = null
)

data class RoleAssignmentPlan(
    val newRole: UserRole,
    val newStatus: VerificationStatus,
    val effectiveDepts: List<String>,
    val effectiveCourses: List<String>,
    val effectiveCanManageHeads: Boolean,
    val effectiveCanApproveStudents: Boolean,
    val effectiveCanManageContent: Boolean,
    val effectiveExpiryMillis: Long,
    val isRevocation: Boolean
)

/**
 * Pure Kotlin RBAC and governance validation rules, reusable in both FirestoreGovernanceModel
 * and local JVM unit tests.
 */
object GovernancePolicy {

    fun validateStudentReview(
        actor: UserProfile,
        student: UserProfile,
        newStatus: VerificationStatus,
        reason: String
    ): Result<String> {
        if (!actor.canApproveStudentsIn(student.departmentId)) {
            return Result.failure(IllegalAccessException("لا يمكنك إدارة انتساب طلاب هذا القسم."))
        }
        if (student.role != UserRole.STUDENT && !actor.isSystemAdmin) {
            return Result.failure(IllegalAccessException("لا يمكن تعديل حالة حساب غير طالب من شاشة مراجعة الطلاب."))
        }
        val cleanReason = reason.trim()
        val effectiveReason = when (newStatus) {
            VerificationStatus.REJECTED, VerificationStatus.SUSPENDED -> {
                if (cleanReason.length < 5 || cleanReason.length > 400) {
                    return Result.failure(
                        IllegalArgumentException("يرجى توضيح سبب ${newStatus.arabicLabel} (5 أحرف على الأقل و400 حرف كحد أقصى).")
                    )
                }
                cleanReason
            }
            VerificationStatus.APPROVED -> ""
            VerificationStatus.PENDING -> cleanReason.take(400)
        }
        return Result.success(effectiveReason)
    }

    fun validateRoleAssignment(
        actor: UserProfile,
        targetUser: UserProfile,
        newRole: UserRole,
        newStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        canManageDepartmentHeads: Boolean = false,
        assignedCourseCodes: List<String> = emptyList(),
        canApproveStudents: Boolean = false,
        canManageContentAndSchedules: Boolean = false,
        delegationExpiresAtMillis: Long = 0L
    ): Result<RoleAssignmentPlan> {
        val cleanDepts = assignedDepartmentIds.map { it.trim() }.filter { it.isNotBlank() }.distinct()
        val cleanCourses = assignedCourseCodes.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct()

        if (newRole == UserRole.SYSTEM_ADMIN) {
            return Result.failure(IllegalAccessException("منح صلاحية مشرف النظام يتم عبر العملية الخادمية الموثوقة فقط (Admin SDK / Custom Claims)."))
        }
        if ((newRole == UserRole.DEPARTMENT_HEAD || newRole == UserRole.DEAN || newRole == UserRole.FACULTY_MEMBER) && cleanDepts.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد قسم واحد على الأقل لهذه الصلاحية."))
        }
        if (newRole == UserRole.FACULTY_MEMBER && cleanCourses.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد رمز مقرر واحد على الأقل لعضو هيئة التدريس (مثال: CS201)."))
        }
        if (delegationExpiresAtMillis > 0L && delegationExpiresAtMillis <= System.currentTimeMillis()) {
            return Result.failure(IllegalArgumentException("تاريخ انتهاء التفويض يجب أن يكون في المستقبل أو غير محدود."))
        }

        if (!actor.isSystemAdmin) {
            if (targetUser.uid == actor.uid) {
                return Result.failure(IllegalAccessException("لا يمكن تعديل صلاحياتك بنفسك."))
            }
            val isAuthorizedDean = actor.isDean && actor.canManageDepartmentHeads && actor.hasActiveDelegation()
            val isDepartmentHead = actor.isDepartmentHead
            if (!isAuthorizedDean && !isDepartmentHead) {
                return Result.failure(IllegalAccessException("تغيير الأدوار متاح لمشرف النظام أو العميد المفوض أو رئيس القسم (لأعضاء التدريس)."))
            }
            if (newRole == UserRole.DEAN || canManageDepartmentHeads || canApproveStudents || canManageContentAndSchedules) {
                return Result.failure(IllegalAccessException("منح صلاحيات العميد وتفويضاته حصر على مشرف النظام."))
            }
            if (isDepartmentHead && !isAuthorizedDean) {
                if (newRole != UserRole.FACULTY_MEMBER && newRole != UserRole.STUDENT) {
                    return Result.failure(IllegalAccessException("يمكن لرئيس القسم تكليف أو إلغاء تكليف أعضاء هيئة التدريس فقط."))
                }
                if (targetUser.role != UserRole.STUDENT && targetUser.role != UserRole.FACULTY_MEMBER) {
                    return Result.failure(IllegalAccessException("لا يملك رئيس القسم صلاحية تعديل حساب عميد أو رئيس قسم آخر."))
                }
            } else if (isAuthorizedDean) {
                if (targetUser.role == UserRole.DEAN || targetUser.role == UserRole.SYSTEM_ADMIN) {
                    return Result.failure(IllegalAccessException("لا يملك العميد صلاحية تعديل حساب عميد آخر أو مشرف نظام."))
                }
            }

            val scopeCheckDepts = if (newRole == UserRole.STUDENT) {
                targetUser.assignedDepartmentIds.ifEmpty { listOf(targetUser.departmentId) }.filter { it.isNotBlank() }
            } else {
                cleanDepts
            }
            if (scopeCheckDepts.isEmpty() || !scopeCheckDepts.all { it in actor.assignedDepartmentIds }) {
                return Result.failure(IllegalAccessException("لا يمكنك إسناد أو إدارة صلاحيات خارج الأقسام المسندة إليك."))
            }
        }

        val isRevocation = newRole == UserRole.STUDENT
        val effectiveDepts = if (isRevocation) emptyList() else cleanDepts
        val effectiveCourses = if (newRole == UserRole.FACULTY_MEMBER) cleanCourses else emptyList()
        val effectiveHeads = newRole == UserRole.DEAN && canManageDepartmentHeads && actor.isSystemAdmin
        val effectiveApproveStudents = newRole == UserRole.DEAN && canApproveStudents && actor.isSystemAdmin
        val effectiveManageContent = newRole == UserRole.DEAN && canManageContentAndSchedules && actor.isSystemAdmin
        val hasAnyDeanFlag = effectiveHeads || effectiveApproveStudents || effectiveManageContent
        val effectiveExpiry = if (newRole == UserRole.DEAN && hasAnyDeanFlag) delegationExpiresAtMillis else 0L

        return Result.success(
            RoleAssignmentPlan(
                newRole = newRole,
                newStatus = newStatus,
                effectiveDepts = effectiveDepts,
                effectiveCourses = effectiveCourses,
                effectiveCanManageHeads = effectiveHeads,
                effectiveCanApproveStudents = effectiveApproveStudents,
                effectiveCanManageContent = effectiveManageContent,
                effectiveExpiryMillis = effectiveExpiry,
                isRevocation = isRevocation
            )
        )
    }

    fun validateAffiliationReview(
        actor: UserProfile,
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus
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
        return Result.success(Unit)
    }
}

interface GovernanceModel {
    fun observeAllUsers(): Flow<List<UserProfile>>
    fun observeDepartmentUsers(departmentId: String): Flow<List<UserProfile>>
    fun observeAllRoster(): Flow<List<StudentRosterEntry>>
    fun observeDepartmentRoster(departmentId: String): Flow<List<StudentRosterEntry>>
    fun observeImportBatches(departmentId: String?): Flow<List<ImportBatchRecord>>
    fun observeAffiliationChangeRequests(departmentId: String?): Flow<List<AffiliationChangeRequest>>
    fun observeAuditLogs(departmentId: String?): Flow<List<AuditLogEntry>>

    suspend fun reviewStudentWithPolicy(
        actor: UserProfile,
        student: UserProfile,
        newStatus: VerificationStatus,
        reason: String = ""
    ): Result<Unit>

    suspend fun assignRoleWithPolicy(
        actor: UserProfile,
        targetUser: UserProfile,
        newRole: UserRole,
        newStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        canManageDepartmentHeads: Boolean = false,
        assignedCourseCodes: List<String> = emptyList(),
        canApproveStudents: Boolean = false,
        canManageContentAndSchedules: Boolean = false,
        delegationExpiresAtMillis: Long = 0L
    ): Result<Unit>

    suspend fun saveDepartment(actor: UserProfile, department: Department): Result<Unit>
    suspend fun saveMajor(actor: UserProfile, major: Major): Result<Unit>
    suspend fun saveStudyGroup(actor: UserProfile, studyGroup: StudyGroup): Result<Unit>

    suspend fun commitStudentRosterImport(
        actor: UserProfile,
        authorizedDepartmentId: String,
        preview: StudentRosterImportAnalysis
    ): Result<StudentRosterCommitResult>

    suspend fun reviewAffiliationChangeRequest(
        actor: UserProfile,
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewNote: String
    ): Result<Unit>
}

class FirestoreGovernanceModel(
    private val userProfileModel: UserProfileModel,
    private val catalogModel: CatalogModel,
    private val rosterModel: RosterModel,
    private val auditModel: AuditModel
) : GovernanceModel {

    override fun observeAllUsers(): Flow<List<UserProfile>> =
        userProfileModel.observeAllUsers()

    override fun observeDepartmentUsers(departmentId: String): Flow<List<UserProfile>> =
        userProfileModel.observeDepartmentUsers(departmentId)

    override fun observeAllRoster(): Flow<List<StudentRosterEntry>> =
        rosterModel.observeAllRoster()

    override fun observeDepartmentRoster(departmentId: String): Flow<List<StudentRosterEntry>> =
        rosterModel.observeDepartmentRoster(departmentId)

    override fun observeImportBatches(departmentId: String?): Flow<List<ImportBatchRecord>> =
        rosterModel.observeImportBatches(departmentId)

    override fun observeAffiliationChangeRequests(departmentId: String?): Flow<List<AffiliationChangeRequest>> =
        rosterModel.observeAffiliationChangeRequests(departmentId)

    override fun observeAuditLogs(departmentId: String?): Flow<List<AuditLogEntry>> =
        auditModel.observeAuditLogs(departmentId)

    override suspend fun reviewStudentWithPolicy(
        actor: UserProfile,
        student: UserProfile,
        newStatus: VerificationStatus,
        reason: String
    ): Result<Unit> {
        val effectiveReason = GovernancePolicy.validateStudentReview(actor, student, newStatus, reason)
            .getOrElse { return Result.failure(it) }

        val result = userProfileModel.updateVerificationStatus(student.uid, newStatus, effectiveReason)
        result.onSuccess {
            val reasonPart = if (effectiveReason.isNotBlank()) " — السبب: $effectiveReason" else ""
            auditModel.recordLog(
                action = "STUDENT_${newStatus.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = student.departmentId.ifBlank { "SYSTEM" },
                targetType = "USER",
                targetId = student.uid,
                summary = "تحديث حالة انتساب ${student.displayName} إلى ${newStatus.arabicLabel}$reasonPart"
            )
        }
        return result
    }

    override suspend fun assignRoleWithPolicy(
        actor: UserProfile,
        targetUser: UserProfile,
        newRole: UserRole,
        newStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        canManageDepartmentHeads: Boolean,
        assignedCourseCodes: List<String>,
        canApproveStudents: Boolean,
        canManageContentAndSchedules: Boolean,
        delegationExpiresAtMillis: Long
    ): Result<Unit> {
        val plan = GovernancePolicy.validateRoleAssignment(
            actor = actor,
            targetUser = targetUser,
            newRole = newRole,
            newStatus = newStatus,
            assignedDepartmentIds = assignedDepartmentIds,
            canManageDepartmentHeads = canManageDepartmentHeads,
            assignedCourseCodes = assignedCourseCodes,
            canApproveStudents = canApproveStudents,
            canManageContentAndSchedules = canManageContentAndSchedules,
            delegationExpiresAtMillis = delegationExpiresAtMillis
        ).getOrElse { return Result.failure(it) }

        val result = userProfileModel.assignRoleAndDepartments(
            targetUid = targetUser.uid,
            role = plan.newRole,
            verificationStatus = plan.newStatus,
            assignedDepartmentIds = plan.effectiveDepts,
            canManageDepartmentHeads = plan.effectiveCanManageHeads,
            assignedCourseCodes = plan.effectiveCourses,
            canApproveStudents = plan.effectiveCanApproveStudents,
            canManageContentAndSchedules = plan.effectiveCanManageContent,
            delegationExpiresAtMillis = plan.effectiveExpiryMillis
        )
        result.onSuccess {
            val auditDept = plan.effectiveDepts.firstOrNull()
                ?: targetUser.departmentId.ifBlank { "SYSTEM" }
            val action = if (plan.isRevocation) "ROLE_REVOKED_TO_STUDENT" else "ROLE_ASSIGNED_${plan.newRole.name}"
            val details = buildList {
                if (plan.effectiveCourses.isNotEmpty()) add("المقررات: ${plan.effectiveCourses.joinToString(", ")}")
                if (plan.effectiveCanManageHeads) add("إدارة الرؤساء")
                if (plan.effectiveCanApproveStudents) add("اعتماد الطلاب")
                if (plan.effectiveCanManageContent) add("إدارة المحتوى والجداول")
                if (plan.effectiveExpiryMillis > 0L) add("تفويض مؤقت")
            }.joinToString(" • ")
            val summary = if (plan.isRevocation) {
                "إلغاء التكليف وإرجاع ${targetUser.displayName} إلى طالب"
            } else {
                "تحديث صلاحية ${targetUser.displayName} إلى ${plan.newRole.arabicLabel}" +
                    if (details.isNotBlank()) " ($details)" else ""
            }
            auditModel.recordLog(
                action = action,
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = auditDept,
                targetType = "USER",
                targetId = targetUser.uid,
                summary = summary,
                outcome = "SUCCESS",
                scope = plan.effectiveDepts.joinToString(",")
            )
        }
        return result
    }

    override suspend fun saveDepartment(actor: UserProfile, department: Department): Result<Unit> {
        if (!actor.isSystemAdmin) {
            return Result.failure(IllegalAccessException("إضافة الأقسام متاحة لمسؤول النظام فقط."))
        }
        if (department.nameAr.trim().length < 2 || department.code.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم القسم والرمز."))
        }
        val normalized = department.copy(
            nameAr = department.nameAr.trim(),
            code = department.code.trim().uppercase()
        )
        val res = catalogModel.saveDepartment(normalized)
        res.onSuccess {
            auditModel.recordLog(
                action = "DEPARTMENT_SAVED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = normalized.id.ifBlank { "SYSTEM" },
                targetType = "DEPARTMENT",
                targetId = normalized.code,
                summary = "حفظ القسم الأكاديمي ${normalized.nameAr} (${normalized.code})",
                scope = normalized.collegeId
            )
        }
        return res
    }

    override suspend fun saveMajor(actor: UserProfile, major: Major): Result<Unit> {
        if (!actor.canManageDepartment(major.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية إدارة تخصصات هذا القسم."))
        }
        if (major.nameAr.trim().length < 2 || major.departmentId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار القسم وإدخال اسم التخصص."))
        }
        val normalized = major.copy(nameAr = major.nameAr.trim())
        val res = catalogModel.saveMajor(normalized)
        res.onSuccess {
            auditModel.recordLog(
                action = "MAJOR_SAVED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = normalized.departmentId,
                targetType = "MAJOR",
                targetId = normalized.id.ifBlank { normalized.nameAr.take(40) },
                summary = "حفظ التخصص الأكاديمي ${normalized.nameAr}",
                scope = normalized.departmentId
            )
        }
        return res
    }

    override suspend fun saveStudyGroup(actor: UserProfile, studyGroup: StudyGroup): Result<Unit> {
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
        val res = catalogModel.saveStudyGroup(normalized)
        res.onSuccess {
            auditModel.recordLog(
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

    override suspend fun commitStudentRosterImport(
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

        val outcomeResult = rosterModel.commitStudentRosterBatch(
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
            auditModel.recordLog(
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

    override suspend fun reviewAffiliationChangeRequest(
        actor: UserProfile,
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewNote: String
    ): Result<Unit> {
        GovernancePolicy.validateAffiliationReview(actor, request, decision)
            .getOrElse { return Result.failure(it) }

        val res = rosterModel.reviewAffiliationChangeRequest(
            request = request,
            decision = decision,
            reviewerUid = actor.uid,
            reviewNote = reviewNote.trim()
        )
        res.onSuccess {
            auditModel.recordLog(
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

    private fun generateShortActivationCode(studentNumber: String): String {
        val raw = ImportSecurityHasher.sha256Hex("${studentNumber}:${UUID.randomUUID()}")
        return raw.take(6).uppercase()
    }
}
