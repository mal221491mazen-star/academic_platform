package com.example.domain.usecase

import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicTask
import com.example.domain.model.AcademicTaskType
import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.RegulationDocument
import com.example.domain.model.RegulationScope
import com.example.domain.model.SessionType
import com.example.domain.model.TaskPriority
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.domain.model.WeekdayArabic
import com.example.domain.repository.AcademicCatalogRepository
import com.example.domain.repository.AuditLogRepository
import com.example.domain.repository.AuthUserSession
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.PostRepository
import com.example.domain.repository.RegulationRepository
import com.example.domain.repository.ScheduleRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserProfileRepository

class SubmitEnrollmentUseCase(
    private val userProfileRepository: UserProfileRepository
) {
    suspend operator fun invoke(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear
    ): Result<Unit> {
        val trimmedName = displayName.trim()
        val trimmedStudentNo = studentNumber.trim()
        if (trimmedName.length < 2 || trimmedName.length > 100) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الاسم الكامل (حرفان على الأقل)."))
        }
        if (collegeId.isBlank() || departmentId.isBlank() || majorId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار الكلية والقسم والتخصص من القوائم المعتمدة."))
        }
        if (academicYear == AcademicYear.ALL) {
            return Result.failure(IllegalArgumentException("يرجى تحديد السنة الدراسية."))
        }
        if (trimmedStudentNo.length < 3 || trimmedStudentNo.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الرقم الجامعي بشكل صحيح."))
        }
        return userProfileRepository.upsertOwnEnrollment(
            session = session,
            displayName = trimmedName,
            studentNumber = trimmedStudentNo,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = majorId,
            groupId = groupId.trim(),
            academicYear = academicYear
        )
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "maz719alhajouri@gmail.com"
    }
}

class SaveAcademicPostUseCase(
    private val postRepository: PostRepository,
    private val notificationRepository: NotificationRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        existingPostId: String?,
        title: String,
        content: String,
        category: PostCategory,
        status: PostStatus,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear,
        dueAtMillis: Long?,
        courseName: String?,
        taskInstructions: String?,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        existingCreatedByUid: String? = null,
        existingCreatedByName: String? = null,
        existingCreatedAtMillis: Long = 0L,
        existingPublishedAtMillis: Long? = null
    ): Result<String> {
        if (!actor.canManageDepartment(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية النشر في هذا القسم."))
        }
        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        if (trimmedTitle.length < 3 || trimmedTitle.length > 180) {
            return Result.failure(IllegalArgumentException("عنوان المنشور يجب أن يكون بين 3 و180 حرفًا."))
        }
        if (trimmedContent.length < 5 || trimmedContent.length > 8000) {
            return Result.failure(IllegalArgumentException("محتوى المنشور يجب أن يكون بين 5 و8000 حرف."))
        }
        if (collegeId.isBlank() || departmentId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد الكلية والقسم المستهدفين."))
        }
        if (category == PostCategory.TASK && dueAtMillis == null) {
            return Result.failure(IllegalArgumentException("يجب تحديد موعد استحقاق للمهمة."))
        }
        if (attachments.size > AcademicPost.MAX_ATTACHMENTS) {
            return Result.failure(IllegalArgumentException("الحد الأقصى للمرفقات هو ${AcademicPost.MAX_ATTACHMENTS} ملفات."))
        }
        attachments.forEach { att ->
            if (att.sizeBytes > AcademicPost.MAX_ATTACHMENT_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("الملف ${att.fileName} يتجاوز الحد الأقصى المسموح (10 م.ب)."))
            }
            if (att.mimeType !in AcademicPost.ALLOWED_MIME_TYPES && !att.mimeType.startsWith("image/")) {
                return Result.failure(IllegalArgumentException("نوع الملف ${att.fileName} غير مسموح به."))
            }
        }

        val cleanGroupId = groupId.trim()
        val isNew = existingPostId.isNullOrBlank()
        val audienceKey = AcademicPost.buildAudienceKey(departmentId, majorId, academicYear, cleanGroupId)
        val post = AcademicPost(
            id = existingPostId.orEmpty(),
            title = trimmedTitle,
            content = trimmedContent,
            category = category,
            status = status,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = majorId,
            groupId = cleanGroupId,
            academicYear = academicYear,
            audienceKey = audienceKey,
            dueAtMillis = if (category == PostCategory.TASK) dueAtMillis else null,
            courseName = courseName?.trim()?.takeIf { it.isNotEmpty() },
            taskInstructions = taskInstructions?.trim()?.takeIf { it.isNotEmpty() },
            attachments = attachments,
            notifyAudience = notifyAudience,
            createdByUid = existingCreatedByUid ?: actor.uid,
            createdByName = existingCreatedByName ?: actor.displayName,
            updatedByUid = actor.uid,
            createdAtMillis = existingCreatedAtMillis,
            publishedAtMillis = if (status == PostStatus.PUBLISHED) existingPublishedAtMillis ?: System.currentTimeMillis() else existingPublishedAtMillis,
            updatedAtMillis = System.currentTimeMillis()
        )

        val saveResult = postRepository.savePost(post, isNew)
        val savedId = saveResult.getOrElse { return Result.failure(it) }

        auditLogRepository.recordLog(
            action = if (isNew) "POST_CREATED_${status.name}" else "POST_UPDATED_${status.name}",
            actorUid = actor.uid,
            actorName = actor.displayName,
            departmentId = departmentId,
            targetType = "POST",
            targetId = savedId,
            summary = "${if (isNew) "إنشاء" else "تحديث"} ${category.arabicLabel}: $trimmedTitle (${status.arabicLabel})",
            scope = audienceKey
        )

        if (status == PostStatus.PUBLISHED && notifyAudience) {
            notificationRepository.createTargetedNotification(
                postId = savedId,
                title = "${category.arabicLabel}: $trimmedTitle",
                body = trimmedContent.take(140),
                category = category,
                departmentId = departmentId,
                groupId = cleanGroupId,
                audienceKey = audienceKey,
                createdByUid = actor.uid
            )
        }

        return Result.success(savedId)
    }
}

class ChangePostStatusUseCase(
    private val postRepository: PostRepository,
    private val notificationRepository: NotificationRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        post: AcademicPost,
        newStatus: PostStatus,
        sendNotificationOnPublish: Boolean
    ): Result<Unit> {
        if (!actor.canManageDepartment(post.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تعديل منشور هذا القسم."))
        }
        val result = postRepository.updatePostStatus(post.id, newStatus, actor.uid)
        result.onSuccess {
            auditLogRepository.recordLog(
                action = "POST_STATUS_${newStatus.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = post.departmentId,
                targetType = "POST",
                targetId = post.id,
                summary = "تغيير حالة «${post.title}» إلى ${newStatus.arabicLabel}",
                scope = post.audienceKey
            )
            if (newStatus == PostStatus.PUBLISHED && sendNotificationOnPublish) {
                notificationRepository.createTargetedNotification(
                    postId = post.id,
                    title = "${post.category.arabicLabel}: ${post.title}",
                    body = post.content.take(140),
                    category = post.category,
                    departmentId = post.departmentId,
                    groupId = post.groupId,
                    audienceKey = post.audienceKey,
                    createdByUid = actor.uid
                )
            }
        }
        return result
    }
}

class ReviewStudentEnrollmentUseCase(
    private val userProfileRepository: UserProfileRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        student: UserProfile,
        newStatus: VerificationStatus
    ): Result<Unit> {
        if (!actor.canManageDepartment(student.departmentId)) {
            return Result.failure(IllegalAccessException("لا يمكنك إدارة طلاب قسم خارج نطاق صلاحيتك."))
        }
        if (student.role != UserRole.STUDENT && !actor.isSystemAdmin) {
            return Result.failure(IllegalAccessException("لا يمكن لرئيس القسم تعديل حالة حساب إداري."))
        }
        val result = userProfileRepository.updateVerificationStatus(student.uid, newStatus)
        result.onSuccess {
            auditLogRepository.recordLog(
                action = "STUDENT_${newStatus.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = student.departmentId.ifBlank { "SYSTEM" },
                targetType = "USER",
                targetId = student.uid,
                summary = "تحديث حالة انتساب ${student.displayName} إلى ${newStatus.arabicLabel}"
            )
        }
        return result
    }
}

class AssignDepartmentRoleUseCase(
    private val userProfileRepository: UserProfileRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        targetUser: UserProfile,
        newRole: UserRole,
        newStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        canManageDepartmentHeads: Boolean = false
    ): Result<Unit> {
        val cleanDepts = assignedDepartmentIds.distinct().filter { it.isNotBlank() }
        if (newRole == UserRole.SYSTEM_ADMIN) {
            return Result.failure(IllegalAccessException("منح صلاحية مشرف النظام يتم عبر العملية الخادمية الموثوقة فقط (Admin SDK / Custom Claims)."))
        }
        if ((newRole == UserRole.DEPARTMENT_HEAD || newRole == UserRole.DEAN) && cleanDepts.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى تحديد قسم واحد على الأقل لهذه الصلاحية."))
        }

        if (!actor.isSystemAdmin) {
            val isAuthorizedDean = actor.isDean && actor.canManageDepartmentHeads
            if (!isAuthorizedDean) {
                return Result.failure(IllegalAccessException("تغيير الأدوار الإدارية متاح لمشرف النظام أو العميد المفوض فقط."))
            }
            if (targetUser.uid == actor.uid) {
                return Result.failure(IllegalAccessException("لا يمكن تعديل صلاحياتك بنفسك."))
            }
            if (newRole == UserRole.DEAN || canManageDepartmentHeads) {
                return Result.failure(IllegalAccessException("لا يملك العميد صلاحية ترقية عميد آخر أو منح تفويض إدارة الرؤساء."))
            }
            val scopeCheckDepts = if (newRole == UserRole.DEPARTMENT_HEAD) {
                cleanDepts
            } else {
                targetUser.assignedDepartmentIds.ifEmpty { listOf(targetUser.departmentId) }.filter { it.isNotBlank() }
            }
            if (scopeCheckDepts.isEmpty() || !scopeCheckDepts.all { it in actor.assignedDepartmentIds }) {
                return Result.failure(IllegalAccessException("لا يمكنك إسناد أو إدارة رئيس قسم خارج الأقسام المسندة إليك."))
            }
        }

        val effectiveDepts = if (newRole == UserRole.STUDENT) emptyList() else cleanDepts
        val effectiveCanManageHeads = newRole == UserRole.DEAN && canManageDepartmentHeads && actor.isSystemAdmin

        val result = userProfileRepository.assignRoleAndDepartments(
            targetUid = targetUser.uid,
            role = newRole,
            verificationStatus = newStatus,
            assignedDepartmentIds = effectiveDepts,
            canManageDepartmentHeads = effectiveCanManageHeads
        )
        result.onSuccess {
            val auditDept = effectiveDepts.firstOrNull()
                ?: targetUser.departmentId.ifBlank { "SYSTEM" }
            auditLogRepository.recordLog(
                action = "ROLE_ASSIGNED_${newRole.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = auditDept,
                targetType = "USER",
                targetId = targetUser.uid,
                summary = "تحديث صلاحية ${targetUser.displayName} إلى ${newRole.arabicLabel}" +
                    if (effectiveCanManageHeads) " (مع تفويض اعتماد رؤساء الأقسام)" else "",
                outcome = "SUCCESS",
                scope = effectiveDepts.joinToString(",")
            )
        }
        return result
    }
}

class SaveCourseScheduleUseCase(
    private val scheduleRepository: ScheduleRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear,
        dayOfWeek: WeekdayArabic,
        startTime: String,
        endTime: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        room: String,
        sessionType: SessionType,
        academicTerm: String = "الفصل الحالي",
        notes: String
    ): Result<String> {
        if (!actor.canManageDepartment(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تعديل جدول هذا القسم."))
        }
        val cleanCode = courseCode.trim().uppercase()
        val cleanName = courseName.trim()
        val cleanInstructor = instructorName.trim()
        val cleanRoom = room.trim()
        val cleanStart = startTime.trim()
        val cleanEnd = endTime.trim()
        if (cleanCode.isEmpty() || cleanName.length < 2) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رمز المقرر واسمه بشكل صحيح."))
        }
        if (cleanStart.length < 3 || cleanEnd.length < 3) {
            return Result.failure(IllegalArgumentException("يرجى تحديد وقت بداية ونهاية الحصة."))
        }
        if (cleanRoom.isEmpty()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم القاعة أو المختبر."))
        }

        val isNew = existingId.isNullOrBlank()
        val entry = CourseScheduleEntry(
            id = existingId.orEmpty(),
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = majorId,
            groupId = groupId.trim(),
            academicYear = academicYear,
            dayOfWeek = dayOfWeek,
            startTime = cleanStart,
            endTime = cleanEnd,
            courseCode = cleanCode,
            courseName = cleanName,
            instructorName = cleanInstructor,
            room = cleanRoom,
            sessionType = sessionType,
            academicTerm = academicTerm.trim().ifBlank { "الفصل الحالي" },
            notes = notes.trim(),
            active = true,
            createdByUid = actor.uid,
            updatedByUid = actor.uid,
            updatedAtMillis = System.currentTimeMillis()
        )
        val result = scheduleRepository.saveScheduleEntry(entry, isNew)
        result.onSuccess { savedId ->
            auditLogRepository.recordLog(
                action = if (isNew) "SCHEDULE_CREATED" else "SCHEDULE_UPDATED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = departmentId,
                targetType = "SCHEDULE",
                targetId = savedId,
                summary = "${if (isNew) "إضافة" else "تعديل"} مقرر $cleanCode ($cleanName) يوم ${dayOfWeek.arabicLabel}",
                scope = "${departmentId}/${majorId}/${groupId}"
            )
        }
        return result
    }
}

class DeleteCourseScheduleUseCase(
    private val scheduleRepository: ScheduleRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(actor: UserProfile, entry: CourseScheduleEntry): Result<Unit> {
        if (!actor.canManageDepartment(entry.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية حذف هذا المقرر من الجدول."))
        }
        val result = scheduleRepository.deleteScheduleEntry(entry.id)
        result.onSuccess {
            auditLogRepository.recordLog(
                action = "SCHEDULE_DELETED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = entry.departmentId,
                targetType = "SCHEDULE",
                targetId = entry.id,
                summary = "حذف مقرر ${entry.courseCode} (${entry.courseName}) من الجدول"
            )
        }
        return result
    }
}

class SaveRegulationUseCase(
    private val regulationRepository: RegulationRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        existingId: String?,
        title: String,
        description: String,
        documentCode: String,
        scope: RegulationScope,
        collegeId: String,
        departmentId: String,
        academicLevel: AcademicYear,
        versionLabel: String,
        fileName: String,
        fileSizeBytes: Long,
        pdfUrl: String,
        articleHighlights: String
    ): Result<String> {
        if (scope == RegulationScope.UNIVERSITY && !actor.isSystemAdmin) {
            return Result.failure(IllegalAccessException("نشر لوائح الجامعة متاح لمشرف النظام فقط."))
        }
        if (scope == RegulationScope.DEPARTMENT && !actor.canManageDepartment(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية إدارة لوائح هذا القسم."))
        }
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        val cleanCode = documentCode.trim().uppercase()
        val cleanUrl = pdfUrl.trim()
        val cleanHighlights = articleHighlights.trim()
        if (cleanTitle.length < 3 || cleanTitle.length > 180) {
            return Result.failure(IllegalArgumentException("يرجى إدخال عنوان واضح للائحة (3 أحرف على الأقل)."))
        }
        if (cleanDescription.length < 5 || cleanDescription.length > 600) {
            return Result.failure(IllegalArgumentException("يرجى إدخال وصف موجز للائحة (5 أحرف على الأقل)."))
        }
        if (cleanCode.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رمز الوثيقة (مثال: REG-CS-01)."))
        }
        if (cleanUrl.isNotBlank() && !cleanUrl.startsWith("https://", ignoreCase = true) && !cleanUrl.startsWith("content://", ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("رابط PDF يجب أن يبدأ بـ https:// أو يكون ملفًا محددًا من الجهاز."))
        }
        if (cleanUrl.isBlank() && cleanHighlights.length < 10) {
            return Result.failure(IllegalArgumentException("يرجى إرفاق ملف/رابط PDF أو كتابة بنود اللائحة (10 أحرف على الأقل) لإنشاء مستند PDF."))
        }
        val normalizedFileName = fileName.trim()
            .ifBlank { "${cleanCode.lowercase()}.pdf" }
            .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

        val isNew = existingId.isNullOrBlank()
        val targetDept = if (scope == RegulationScope.UNIVERSITY) "" else departmentId
        val regulation = RegulationDocument(
            id = existingId.orEmpty(),
            title = cleanTitle,
            description = cleanDescription,
            documentCode = cleanCode,
            scope = scope,
            collegeId = collegeId.ifBlank { "col_eng" },
            departmentId = targetDept,
            academicLevel = academicLevel,
            versionLabel = versionLabel.trim().ifBlank { "2025/2026" },
            fileName = normalizedFileName,
            fileSizeBytes = fileSizeBytes.coerceAtLeast(64_000L),
            pdfUrl = cleanUrl,
            articleHighlights = cleanHighlights.ifBlank { cleanDescription },
            active = true,
            createdByUid = actor.uid,
            updatedAtMillis = System.currentTimeMillis()
        )
        val res = regulationRepository.saveRegulation(regulation, isNew)
        res.onSuccess { savedId ->
            auditLogRepository.recordLog(
                action = if (isNew) "REGULATION_CREATED" else "REGULATION_UPDATED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = targetDept.ifBlank { "SYSTEM" },
                targetType = "REGULATION",
                targetId = savedId,
                summary = "${if (isNew) "إضافة" else "تحديث"} ${scope.arabicLabel}: $cleanTitle ($cleanCode)"
            )
        }
        return res
    }
}

class DeleteRegulationUseCase(
    private val regulationRepository: RegulationRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(actor: UserProfile, regulation: RegulationDocument): Result<Unit> {
        val allowed = if (regulation.scope == RegulationScope.UNIVERSITY) {
            actor.isSystemAdmin
        } else {
            actor.canManageDepartment(regulation.departmentId)
        }
        if (!allowed) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية حذف هذه اللائحة."))
        }
        val res = regulationRepository.deleteRegulation(regulation.id)
        res.onSuccess {
            auditLogRepository.recordLog(
                action = "REGULATION_DELETED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = regulation.departmentId.ifBlank { "SYSTEM" },
                targetType = "REGULATION",
                targetId = regulation.id,
                summary = "حذف اللائحة ${regulation.documentCode} (${regulation.title})"
            )
        }
        return res
    }
}

class SaveAcademicTaskUseCase(
    private val taskRepository: TaskRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(
        actor: UserProfile,
        existingId: String?,
        title: String,
        description: String,
        courseCode: String,
        courseName: String,
        taskType: AcademicTaskType,
        priority: TaskPriority,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear,
        dueAtMillis: Long,
        points: Int,
        instructorName: String,
        submissionMethod: String
    ): Result<String> {
        if (!actor.canManageDepartment(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية إدارة مهام هذا القسم."))
        }
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        val cleanCourseName = courseName.trim()
        val cleanCourseCode = courseCode.trim().uppercase()
        if (cleanTitle.length < 3 || cleanTitle.length > 180) {
            return Result.failure(IllegalArgumentException("عنوان المهمة يجب أن يكون بين 3 و180 حرفًا."))
        }
        if (cleanDescription.length < 5 || cleanDescription.length > 4000) {
            return Result.failure(IllegalArgumentException("تفاصيل المهمة يجب أن تكون بين 5 و4000 حرف."))
        }
        if (cleanCourseName.length < 2 || cleanCourseName.length > 120) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم المقرر الدراسي (حرفان على الأقل)."))
        }
        if (dueAtMillis <= 0L) {
            return Result.failure(IllegalArgumentException("يرجى تحديد موعد استحقاق للمهمة."))
        }
        val cleanPoints = points.coerceIn(0, 1000)
        val cleanGroupId = groupId.trim()
        val isNew = existingId.isNullOrBlank()
        val audienceKey = AcademicPost.buildAudienceKey(departmentId, majorId, academicYear, cleanGroupId)
        val task = AcademicTask(
            id = existingId.orEmpty(),
            title = cleanTitle,
            description = cleanDescription,
            courseCode = cleanCourseCode,
            courseName = cleanCourseName,
            taskType = taskType,
            priority = priority,
            collegeId = collegeId.ifBlank { "col_eng" },
            departmentId = departmentId,
            majorId = majorId,
            groupId = cleanGroupId,
            academicYear = academicYear,
            audienceKey = audienceKey,
            dueAtMillis = dueAtMillis,
            points = cleanPoints,
            instructorName = instructorName.trim(),
            submissionMethod = submissionMethod.trim(),
            active = true,
            createdByUid = actor.uid,
            createdByName = actor.displayName,
            updatedAtMillis = System.currentTimeMillis()
        )
        val res = taskRepository.saveTask(task, isNew)
        res.onSuccess { savedId ->
            auditLogRepository.recordLog(
                action = if (isNew) "TASK_CREATED" else "TASK_UPDATED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = departmentId,
                targetType = "TASK",
                targetId = savedId,
                summary = "${if (isNew) "إضافة" else "تحديث"} مهمة $cleanTitle ($cleanCourseName)",
                scope = audienceKey
            )
        }
        return res
    }
}

class DeleteAcademicTaskUseCase(
    private val taskRepository: TaskRepository,
    private val auditLogRepository: AuditLogRepository
) {
    suspend operator fun invoke(actor: UserProfile, task: AcademicTask): Result<Unit> {
        if (!actor.canManageDepartment(task.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية حذف هذه المهمة."))
        }
        val res = taskRepository.deleteTask(task.id)
        res.onSuccess {
            auditLogRepository.recordLog(
                action = "TASK_DELETED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = task.departmentId,
                targetType = "TASK",
                targetId = task.id,
                summary = "حذف المهمة ${task.title}"
            )
        }
        return res
    }
}

class ToggleTaskCompletionUseCase(
    private val taskRepository: TaskRepository
) {
    suspend operator fun invoke(uid: String, taskId: String, completed: Boolean): Result<Unit> {
        if (uid.isBlank() || taskId.isBlank()) {
            return Result.failure(IllegalArgumentException("بيانات المهمة أو المستخدم غير مكتملة."))
        }
        return taskRepository.setTaskCompleted(uid, taskId, completed)
    }
}

class BootstrapAcademicDataUseCase(
    private val userProfileRepository: UserProfileRepository,
    private val academicCatalogRepository: AcademicCatalogRepository,
    private val scheduleRepository: ScheduleRepository,
    private val postRepository: PostRepository,
    private val regulationRepository: RegulationRepository,
    private val taskRepository: TaskRepository
) {
    suspend operator fun invoke(session: AuthUserSession) {
        if (session.email.equals(SubmitEnrollmentUseCase.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            userProfileRepository.ensureBootstrappedAdminProfile(session)
            academicCatalogRepository.seedInitialCatalogIfEmpty()
            scheduleRepository.seedInitialScheduleIfEmpty(session.uid)
            postRepository.seedInitialAnnouncementsIfEmpty(session.uid, session.displayName)
            regulationRepository.seedInitialRegulationsIfEmpty(session.uid)
            taskRepository.seedInitialTasksIfEmpty(session.uid, session.displayName)
        }
    }
}
