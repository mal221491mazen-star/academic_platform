package com.example.features.announcements.model

import com.example.core.audit.AuditModel
import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.AnnouncementType
import com.example.core.model.PostAttachment
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.notifications.NotificationDispatcher
import com.example.core.storage.CloudStorageModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface AnnouncementsModel {
    fun observePublishedPostsForStudent(profile: UserProfile): Flow<List<AcademicPost>>
    fun observeDepartmentPosts(departmentId: String): Flow<List<AcademicPost>>
    fun observeAllPosts(): Flow<List<AcademicPost>>
    fun observeRecentAnnouncements(profile: UserProfile, managementDeptId: String? = null): Flow<List<AcademicPost>>
    suspend fun getPostById(postId: String): Result<AcademicPost?>

    suspend fun savePostWithPolicy(
        actor: UserProfile,
        existingPost: AcademicPost?,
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
        pinned: Boolean = false,
        announcementType: AnnouncementType = AnnouncementType.GENERAL_NEWS,
        scope: AcademicPostScope = AcademicPostScope.DEPARTMENT,
        courseCode: String = "",
        isSharedCourse: Boolean = false,
        onUploadProgress: (UploadProgressState) -> Unit = {}
    ): Result<String>

    suspend fun changePostStatus(
        actor: UserProfile,
        post: AcademicPost,
        newStatus: PostStatus,
        sendNotificationOnPublish: Boolean
    ): Result<Unit>

    suspend fun toggleAnnouncementPin(
        actor: UserProfile,
        post: AcademicPost,
        pinned: Boolean
    ): Result<Unit>

    suspend fun seedInitialAnnouncementsIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String? = null
    ): Result<Unit>

    suspend fun seedSampleDepartmentPosts(
        actor: UserProfile,
        departmentId: String,
        deptName: String,
        collegeId: String,
        firstMajorId: String
    ): Result<Unit>
}

class FirestoreAnnouncementsModel(
    private val db: FirebaseFirestore,
    private val auditModel: AuditModel,
    private val notificationDispatcher: NotificationDispatcher,
    private val cloudStorageModel: CloudStorageModel,
    private val auth: FirebaseAuth = Firebase.auth
) : AnnouncementsModel {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observePublishedPostsForStudent(profile: UserProfile): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        val keys = profile.studentAudienceKeys()
        if (uid.isNullOrBlank() || !profile.isApproved || keys.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .whereEqualTo("status", PostStatus.PUBLISHED.name)
                .whereIn("audienceKey", keys)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.publishedAtMillis ?: it.updatedAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeDepartmentPosts(departmentId: String): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .whereEqualTo("departmentId", departmentId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    private fun observePublishedUniversityPosts(): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .whereEqualTo("status", PostStatus.PUBLISHED.name)
                .whereEqualTo("audienceKey", AcademicPost.UNIVERSITY_AUDIENCE_KEY)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllPosts(): Flow<List<AcademicPost>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("posts")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PostDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.updatedAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "posts")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeRecentAnnouncements(
        profile: UserProfile,
        managementDeptId: String?
    ): Flow<List<AcademicPost>> {
        val baseFlow = when {
            profile.isSystemAdmin -> observeAllPosts()
            profile.isDepartmentHead || profile.isDean || profile.isFacultyMember -> {
                val targetDept = managementDeptId
                    ?.takeIf { it in profile.assignedDepartmentIds }
                    ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
                val uniFlow = observePublishedUniversityPosts()
                if (targetDept.isBlank()) uniFlow
                else combine(observeDepartmentPosts(targetDept), uniFlow) { deptPosts, uniPosts ->
                    val visibleDeptPosts = if (profile.isFacultyMember) {
                        deptPosts.filter { post ->
                            post.status == PostStatus.PUBLISHED ||
                                profile.canManageCourse(post.departmentId, post.courseCode)
                        }
                    } else {
                        deptPosts
                    }
                    (visibleDeptPosts + uniPosts).distinctBy { it.id }
                }
            }
            else -> observePublishedPostsForStudent(profile)
        }
        return baseFlow.map { posts ->
            posts.filter { it.category == PostCategory.ANNOUNCEMENT }
                .sortedWith(
                    compareByDescending<AcademicPost> { it.pinned }
                        .thenByDescending { it.publishedAtMillis ?: it.updatedAtMillis }
                )
        }
    }

    override suspend fun getPostById(postId: String): Result<AcademicPost?> {
        val path = "posts/$postId"
        return try {
            requireUserId()
            require(postId.isNotBlank())
            val snap = db.collection("posts").document(postId).get().await()
            val post = if (snap.exists()) {
                snap.toObject(
                    PostDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.toDomain()
            } else null
            Result.success(post)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    override suspend fun savePostWithPolicy(
        actor: UserProfile,
        existingPost: AcademicPost?,
        title: String,
        content: String,
        category: PostCategory,
        status: PostStatus,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        dueAtMillis: Long?,
        courseName: String?,
        taskInstructions: String?,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        pinned: Boolean,
        announcementType: AnnouncementType,
        scope: AcademicPostScope,
        courseCode: String,
        isSharedCourse: Boolean,
        onUploadProgress: (UploadProgressState) -> Unit
    ): Result<String> {
        val localAttachments = attachments.filter {
            it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
        }
        if (localAttachments.isEmpty()) {
            return persistValidatedPost(
                actor = actor,
                existingPostId = existingPost?.id,
                title = title,
                content = content,
                category = category,
                status = status,
                collegeId = collegeId,
                departmentId = departmentId,
                majorId = majorId,
                groupId = groupId,
                academicYear = academicYear,
                dueAtMillis = dueAtMillis,
                courseName = courseName,
                taskInstructions = taskInstructions,
                attachments = attachments,
                notifyAudience = notifyAudience,
                pinned = pinned,
                announcementType = announcementType,
                scope = scope,
                courseCode = courseCode,
                isSharedCourse = isSharedCourse,
                existingCreatedByUid = existingPost?.createdByUid,
                existingCreatedByName = existingPost?.createdByName,
                existingCreatedAtMillis = existingPost?.createdAtMillis ?: 0L,
                existingPublishedAtMillis = existingPost?.publishedAtMillis,
                recordAudit = true
            )
        }

        if (attachments.size > AcademicPost.MAX_ATTACHMENTS) {
            return Result.failure(IllegalArgumentException("الحد الأقصى للمرفقات هو ${AcademicPost.MAX_ATTACHMENTS} ملفات."))
        }
        for (att in attachments) {
            if (att.sizeBytes > AcademicPost.MAX_ATTACHMENT_SIZE_BYTES) {
                return Result.failure(IllegalArgumentException("الملف ${att.fileName} يتجاوز الحد الأقصى المسموح (10 م.ب)."))
            }
            if (att.mimeType !in AcademicPost.ALLOWED_MIME_TYPES && !att.mimeType.startsWith("image/")) {
                return Result.failure(IllegalArgumentException("نوع الملف ${att.fileName} غير مسموح به."))
            }
        }

        val effectiveDeptId = if (scope == AcademicPostScope.UNIVERSITY) "" else departmentId
        val cloudOnlyAttachments = attachments.filterNot {
            it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
        }

        val createdNewDraft = existingPost == null || existingPost.id.isBlank()
        val targetPostId = if (!createdNewDraft) {
            existingPost!!.id
        } else {
            val draftResult = persistValidatedPost(
                actor = actor,
                existingPostId = null,
                title = title,
                content = content,
                category = category,
                status = PostStatus.DRAFT,
                collegeId = collegeId,
                departmentId = departmentId,
                majorId = majorId,
                groupId = groupId,
                academicYear = academicYear,
                dueAtMillis = dueAtMillis,
                courseName = courseName,
                taskInstructions = taskInstructions,
                attachments = cloudOnlyAttachments,
                notifyAudience = false,
                pinned = pinned,
                announcementType = announcementType,
                scope = scope,
                courseCode = courseCode,
                isSharedCourse = isSharedCourse,
                recordAudit = false
            )
            draftResult.getOrElse { return Result.failure(it) }
        }

        val totalFiles = localAttachments.size
        var uploadedLocalCount = 0
        val resolvedAttachments = mutableListOf<PostAttachment>()

        for (att in attachments) {
            if (!att.urlOrReference.trim().startsWith("content://", ignoreCase = true)) {
                resolvedAttachments += att
                continue
            }
            val currentFileNumber = uploadedLocalCount + 1
            onUploadProgress(
                UploadProgressState(
                    isUploading = true,
                    progress = (uploadedLocalCount.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f),
                    statusLabel = "جارٍ رفع المرفق ($currentFileNumber من $totalFiles): ${att.fileName}",
                    completedFiles = uploadedLocalCount,
                    totalFiles = totalFiles
                )
            )
            val uploadRes = cloudStorageModel.uploadPostAttachment(
                localUriString = att.urlOrReference.trim(),
                scope = scope,
                departmentId = effectiveDeptId,
                postId = targetPostId,
                originalFileName = att.fileName,
                mimeType = att.mimeType,
                onProgress = { fileFraction ->
                    val overall = ((uploadedLocalCount + fileFraction) / totalFiles.toFloat())
                        .coerceIn(0f, 1f)
                    onUploadProgress(
                        UploadProgressState(
                            isUploading = true,
                            progress = overall,
                            statusLabel = "جارٍ رفع المرفق ($currentFileNumber من $totalFiles): ${att.fileName}",
                            completedFiles = uploadedLocalCount,
                            totalFiles = totalFiles
                        )
                    )
                }
            )
            val uploaded = uploadRes.getOrElse { err ->
                val detail = if (createdNewDraft) {
                    "تعذر رفع المرفق «${att.fileName}»: ${err.localizedMessage ?: "خطأ غير متوقع"}. تم حفظ النص كمسودة."
                } else {
                    "تعذر رفع المرفق «${att.fileName}»: ${err.localizedMessage ?: "خطأ غير متوقع"}."
                }
                return Result.failure(IllegalStateException(detail, err))
            }
            uploadedLocalCount++
            resolvedAttachments += att.copy(
                sizeBytes = uploaded.sizeBytes.coerceAtLeast(1L),
                mimeType = uploaded.mimeType,
                urlOrReference = uploaded.downloadUrl
            )
        }

        onUploadProgress(
            UploadProgressState(
                isUploading = true,
                progress = 1f,
                statusLabel = "جارٍ حفظ المنشور والمرفقات...",
                completedFiles = totalFiles,
                totalFiles = totalFiles
            )
        )

        return persistValidatedPost(
            actor = actor,
            existingPostId = targetPostId,
            title = title,
            content = content,
            category = category,
            status = status,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = majorId,
            groupId = groupId,
            academicYear = academicYear,
            dueAtMillis = dueAtMillis,
            courseName = courseName,
            taskInstructions = taskInstructions,
            attachments = resolvedAttachments,
            notifyAudience = notifyAudience,
            pinned = pinned,
            announcementType = announcementType,
            scope = scope,
            courseCode = courseCode,
            isSharedCourse = isSharedCourse,
            existingCreatedByUid = existingPost?.createdByUid ?: actor.uid,
            existingCreatedByName = existingPost?.createdByName ?: actor.displayName,
            existingCreatedAtMillis = existingPost?.createdAtMillis ?: 0L,
            existingPublishedAtMillis = existingPost?.publishedAtMillis,
            recordAudit = true
        )
    }

    private suspend fun persistValidatedPost(
        actor: UserProfile,
        existingPostId: String?,
        title: String,
        content: String,
        category: PostCategory,
        status: PostStatus,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        dueAtMillis: Long?,
        courseName: String?,
        taskInstructions: String?,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        pinned: Boolean,
        announcementType: AnnouncementType,
        scope: AcademicPostScope,
        courseCode: String,
        isSharedCourse: Boolean,
        existingCreatedByUid: String? = null,
        existingCreatedByName: String? = null,
        existingCreatedAtMillis: Long = 0L,
        existingPublishedAtMillis: Long? = null,
        recordAudit: Boolean = true
    ): Result<String> {
        val cleanCourseCode = courseCode.trim().uppercase()
        if (scope == AcademicPostScope.UNIVERSITY) {
            if (!actor.isSystemAdmin) {
                return Result.failure(IllegalAccessException("النشر على مستوى الجامعة متاح لمشرف النظام فقط."))
            }
            if (category != PostCategory.ANNOUNCEMENT && category != PostCategory.DOCUMENT && category != PostCategory.REGULATION) {
                return Result.failure(IllegalArgumentException("إعلانات وتعاميم الجامعة تدعم الإعلانات والمستندات واللوائح فقط."))
            }
        } else {
            val isDepartmentStaff = actor.canManageDepartmentContentIn(departmentId)
            val isAuthorizedFaculty = actor.isFacultyMember &&
                category in FACULTY_ALLOWED_POST_CATEGORIES &&
                actor.canManageCourse(departmentId, cleanCourseCode)
            if (!isDepartmentStaff && !isAuthorizedFaculty) {
                return Result.failure(
                    IllegalAccessException(
                        if (actor.isFacultyMember) {
                            "يمكن لعضو هيئة التدريس النشر فقط للمقررات المسندة إليه (${actor.assignedCourseCodes.joinToString("، ")})."
                        } else {
                            "ليست لديك صلاحية النشر في هذا القسم."
                        }
                    )
                )
            }
        }

        val trimmedTitle = title.trim()
        val trimmedContent = content.trim()
        if (trimmedTitle.length < 3 || trimmedTitle.length > 180) {
            return Result.failure(IllegalArgumentException("عنوان المنشور يجب أن يكون بين 3 و180 حرفًا."))
        }
        if (trimmedContent.length < 5 || trimmedContent.length > 8000) {
            return Result.failure(IllegalArgumentException("محتوى المنشور يجب أن يكون بين 5 و8000 حرف."))
        }
        if (scope == AcademicPostScope.DEPARTMENT && (collegeId.isBlank() || departmentId.isBlank())) {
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

        val effectiveCollegeId = if (scope == AcademicPostScope.UNIVERSITY) "" else collegeId
        val effectiveDepartmentId = if (scope == AcademicPostScope.UNIVERSITY) "" else departmentId
        val effectiveMajorId = if (scope == AcademicPostScope.UNIVERSITY || isSharedCourse) "" else majorId
        val effectiveGroupId = if (scope == AcademicPostScope.UNIVERSITY || isSharedCourse) "" else groupId.trim()
        val effectiveYear = if (scope == AcademicPostScope.UNIVERSITY) AcademicYear.ALL else academicYear

        val isNew = existingPostId.isNullOrBlank()
        val audienceKey = AcademicPost.buildAudienceKey(
            departmentId = effectiveDepartmentId,
            majorId = effectiveMajorId,
            academicYear = effectiveYear,
            groupId = effectiveGroupId,
            scope = scope
        )
        val post = AcademicPost(
            id = existingPostId.orEmpty(),
            title = trimmedTitle,
            content = trimmedContent,
            category = category,
            status = status,
            collegeId = effectiveCollegeId,
            departmentId = effectiveDepartmentId,
            majorId = effectiveMajorId,
            groupId = effectiveGroupId,
            academicYear = effectiveYear,
            audienceKey = audienceKey,
            scope = scope,
            courseCode = cleanCourseCode,
            isSharedCourse = isSharedCourse && scope == AcademicPostScope.DEPARTMENT,
            dueAtMillis = if (category == PostCategory.TASK) dueAtMillis else null,
            courseName = courseName?.trim()?.takeIf { it.isNotEmpty() },
            taskInstructions = taskInstructions?.trim()?.takeIf { it.isNotEmpty() },
            attachments = attachments,
            notifyAudience = notifyAudience,
            pinned = if (category == PostCategory.ANNOUNCEMENT) pinned else false,
            announcementType = if (category == PostCategory.ANNOUNCEMENT) announcementType else AnnouncementType.GENERAL_NEWS,
            createdByUid = existingCreatedByUid ?: actor.uid,
            createdByName = existingCreatedByName ?: actor.displayName,
            updatedByUid = actor.uid,
            createdAtMillis = existingCreatedAtMillis,
            publishedAtMillis = if (status == PostStatus.PUBLISHED) existingPublishedAtMillis ?: System.currentTimeMillis() else existingPublishedAtMillis,
            updatedAtMillis = System.currentTimeMillis()
        )

        val savedId = savePostDocument(post, isNew).getOrElse { return Result.failure(it) }
        val auditDept = effectiveDepartmentId.ifBlank { "SYSTEM" }
        if (recordAudit) {
            auditModel.recordLog(
                action = if (isNew) "POST_CREATED_${status.name}" else "POST_UPDATED_${status.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = auditDept,
                targetType = "POST",
                targetId = savedId,
                summary = "${if (isNew) "إنشاء" else "تحديث"} ${category.arabicLabel}: $trimmedTitle (${status.arabicLabel})",
                scope = audienceKey
            )
        }

        if (status == PostStatus.PUBLISHED && notifyAudience) {
            notificationDispatcher.createTargetedNotification(
                postId = savedId,
                title = "${category.arabicLabel}: $trimmedTitle",
                body = trimmedContent.take(140),
                category = category,
                departmentId = effectiveDepartmentId,
                majorId = effectiveMajorId,
                groupId = effectiveGroupId,
                academicYear = effectiveYear,
                createdByUid = actor.uid,
                scope = scope
            )
        }

        return Result.success(savedId)
    }

    private suspend fun savePostDocument(post: AcademicPost, isNew: Boolean): Result<String> {
        var docPath = "posts"
        return try {
            val uid = requireUserId()
            val docRef = if (isNew || post.id.isBlank()) {
                db.collection("posts").document()
            } else {
                db.collection("posts").document(post.id)
            }
            docPath = docRef.path
            if (isNew || post.id.isBlank()) {
                val payload = PostDto.toCreateMap(post.copy(createdByUid = uid, updatedByUid = uid))
                docRef.set(payload).await()
            } else {
                val payload = PostDto.toUpdateMap(post.copy(updatedByUid = uid))
                docRef.update(payload).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun changePostStatus(
        actor: UserProfile,
        post: AcademicPost,
        newStatus: PostStatus,
        sendNotificationOnPublish: Boolean
    ): Result<Unit> {
        val allowed = if (post.scope == AcademicPostScope.UNIVERSITY || post.departmentId.isBlank()) {
            actor.isSystemAdmin
        } else {
            actor.canManageDepartmentContentIn(post.departmentId) ||
                (actor.isFacultyMember &&
                    post.category in FACULTY_ALLOWED_POST_CATEGORIES &&
                    actor.canManageCourse(post.departmentId, post.courseCode))
        }
        if (!allowed) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تعديل حالة هذا المنشور."))
        }
        val docPath = "posts/${post.id}"
        val result = try {
            val uid = requireUserId()
            check(uid == actor.uid)
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == PostStatus.PUBLISHED) {
                updates["publishedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("posts").document(post.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }

        result.onSuccess {
            auditModel.recordLog(
                action = "POST_STATUS_${newStatus.name}",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = post.departmentId.ifBlank { "SYSTEM" },
                targetType = "POST",
                targetId = post.id,
                summary = "تغيير حالة «${post.title}» إلى ${newStatus.arabicLabel}",
                scope = post.audienceKey
            )
            if (newStatus == PostStatus.PUBLISHED && sendNotificationOnPublish) {
                notificationDispatcher.createTargetedNotification(
                    postId = post.id,
                    title = "${post.category.arabicLabel}: ${post.title}",
                    body = post.content.take(140),
                    category = post.category,
                    departmentId = post.departmentId,
                    majorId = post.majorId,
                    groupId = post.groupId,
                    academicYear = post.academicYear,
                    createdByUid = actor.uid,
                    scope = post.scope
                )
            }
        }
        return result
    }

    override suspend fun toggleAnnouncementPin(
        actor: UserProfile,
        post: AcademicPost,
        pinned: Boolean
    ): Result<Unit> {
        val allowed = if (post.scope == AcademicPostScope.UNIVERSITY || post.departmentId.isBlank()) {
            actor.isSystemAdmin
        } else {
            actor.canManageDepartmentContentIn(post.departmentId) ||
                (actor.isFacultyMember &&
                    post.category == PostCategory.ANNOUNCEMENT &&
                    actor.canManageCourse(post.departmentId, post.courseCode))
        }
        if (!allowed) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تثبيت أو إلغاء تثبيت هذا الإعلان."))
        }
        val docPath = "posts/${post.id}"
        val result = try {
            val uid = requireUserId()
            check(uid == actor.uid)
            val updates = mapOf<String, Any>(
                "pinned" to pinned,
                "updatedByUid" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("posts").document(post.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }

        result.onSuccess {
            auditModel.recordLog(
                action = if (pinned) "POST_PINNED" else "POST_UNPINNED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = post.departmentId.ifBlank { "SYSTEM" },
                targetType = "POST",
                targetId = post.id,
                summary = "${if (pinned) "تثبيت" else "إلغاء تثبيت"} الإعلان «${post.title}»",
                scope = post.audienceKey
            )
        }
        return result
    }

    override suspend fun seedInitialAnnouncementsIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String?
    ): Result<Unit> = try {
        val scopedDept = departmentId?.takeIf { it.isNotBlank() }
        val baseQuery = db.collection("posts")
            .whereEqualTo("category", PostCategory.ANNOUNCEMENT.name)
        val existing = (if (scopedDept != null) {
            baseQuery.whereEqualTo("departmentId", scopedDept)
        } else {
            baseQuery
        }).limit(1).get().await()
        if (existing.isEmpty) {
            val uid = creatorUid.ifBlank { requireUserId() }
            val author = creatorName.ifBlank { "رئاسة القسم" }
            val candidates = DefaultAnnouncementSeed.entries(uid, author).let { all ->
                if (scopedDept != null) all.filter { it.second.departmentId == scopedDept } else all
            }
            if (candidates.isEmpty() && scopedDept != null) {
                return Result.failure(
                    IllegalStateException("لا توجد إعلانات نموذجية جاهزة لهذا القسم؛ يمكنك نشر إعلان جديد مباشرة.")
                )
            }
            val batch = db.batch()
            candidates.forEach { (id, post) ->
                batch.set(db.collection("posts").document(id), PostDto.toCreateMap(post))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "posts")
        Result.failure(e)
    }

    override suspend fun seedSampleDepartmentPosts(
        actor: UserProfile,
        departmentId: String,
        deptName: String,
        collegeId: String,
        firstMajorId: String
    ): Result<Unit> {
        if (!actor.canManageDepartment(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية النشر في هذا القسم."))
        }
        savePostWithPolicy(
            actor = actor,
            existingPost = null,
            title = "بدء التسجيل في مشاريع التخرج للفصل الدراسي",
            content = "يرجى من جميع طلبة القسم مراجعة مرشديهم الأكاديميين وتثبيت مقترحات المشاريع عبر بوابة القسم قبل نهاية الأسبوع القادم.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = "",
            groupId = "",
            academicYear = AcademicYear.ALL,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = true
        )
        savePostWithPolicy(
            actor = actor,
            existingPost = null,
            title = "الجدول الدراسي المحدّث لقسم ${deptName.ifBlank { "علوم الحاسوب" }}",
            content = "تم اعتماد النسخة المحدّثة من جدول المحاضرات والمختبرات العملية بعد تعديل القاعات. يرجى الالتزام بالمواعيد الموضحة.",
            category = PostCategory.SCHEDULE,
            status = PostStatus.PUBLISHED,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = "",
            groupId = "",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = false
        )
        savePostWithPolicy(
            actor = actor,
            existingPost = null,
            title = "تسليم تقرير تحليل المتطلبات - مشروع المادة",
            content = "المطلوب إعداد وثيقة تحليل المتطلبات الوظيفية وغير الوظيفية ومصفوفة الصلاحيات وفق القالب المعتمد في القسم.",
            category = PostCategory.TASK,
            status = PostStatus.PUBLISHED,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = firstMajorId,
            groupId = "",
            academicYear = AcademicYear.ALL,
            dueAtMillis = System.currentTimeMillis() + 5L * 24L * 3600L * 1000L,
            courseName = "هندسة البرمجيات",
            taskInstructions = "يرفق التقرير بصيغة PDF مع ذكر أسماء أعضاء الفريق وأرقامهم الجامعية في الصفحة الأولى.",
            attachments = emptyList(),
            notifyAudience = true
        )
        return Result.success(Unit)
    }

    companion object {
        val FACULTY_ALLOWED_POST_CATEGORIES = setOf(
            PostCategory.ANNOUNCEMENT,
            PostCategory.DOCUMENT,
            PostCategory.TASK
        )
    }
}

object DefaultAnnouncementSeed {
    fun entries(creatorUid: String, creatorName: String): List<Pair<String, AcademicPost>> = listOf(
        "ann_cs_welcome_term" to AcademicPost(
            id = "ann_cs_welcome_term",
            title = "بدء التسجيل الأكاديمي وتثبيت الجداول للفصل الدراسي",
            content = "يرجى من جميع طلبة قسم علوم الحاسوب مراجعة جداول المحاضرات والمعامل المحدّثة وتثبيت المقررات مع المرشد الأكاديمي قبل نهاية الأسبوع الجاري.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.ALL,
            audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.ALL),
            notifyAudience = true,
            pinned = true,
            announcementType = AnnouncementType.ACADEMIC_UPDATE,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        ),
        "ann_cs_ai_lab" to AcademicPost(
            id = "ann_cs_ai_lab",
            title = "تحديث موعد معمل الذكاء الاصطناعي - السنة الثانية",
            content = "ننوه لطلبة تخصص الذكاء الاصطناعي في السنة الثانية بأن جلسة المعمل التطبيقي انتقلت إلى معمل الذكاء الاصطناعي بالدور الثاني وفق الجدول الأسبوعي الجديد.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            audienceKey = AcademicPost.buildAudienceKey("dept_cs", "major_ai", AcademicYear.YEAR_2),
            notifyAudience = true,
            pinned = false,
            announcementType = AnnouncementType.URGENT,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        ),
        "ann_cs_grad_seminar" to AcademicPost(
            id = "ann_cs_grad_seminar",
            title = "فتح باب اعتماد مقترحات مشاريع التخرج",
            content = "تستقبل لجنة المشاريع في القسم مقترحات فرق التخرج للعام الجامعي الحالي مرفقة بأسماء الأعضاء والمشرف الأكاديمي عبر النماذج المعتمدة في قسم اللوائح.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_4,
            audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.YEAR_4),
            notifyAudience = true,
            pinned = false,
            announcementType = AnnouncementType.GENERAL_NEWS,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        ),
        "ann_is_orientation" to AcademicPost(
            id = "ann_is_orientation",
            title = "اللقاء التعريفي لطلبة قسم نظم المعلومات",
            content = "يدعو قسم نظم المعلومات جميع الطلبة الجدد والمستمرين لحضور اللقاء الإرشادي لمناقشة الخطة الدراسية وتوزيع المشاريع التطبيقية.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_is",
            majorId = "",
            academicYear = AcademicYear.ALL,
            audienceKey = AcademicPost.buildAudienceKey("dept_is", "", AcademicYear.ALL),
            notifyAudience = true,
            pinned = true,
            announcementType = AnnouncementType.EVENT,
            createdByUid = creatorUid,
            createdByName = creatorName,
            updatedByUid = creatorUid
        )
    )
}
