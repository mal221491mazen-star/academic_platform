package com.example.features.tasks.model

import com.example.core.audit.AuditModel
import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicYear
import com.example.core.model.PostAttachment
import com.example.core.model.PostCategory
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

interface TasksModel {
    fun observeTasksForStudent(profile: UserProfile): Flow<List<AcademicTask>>
    fun observeDepartmentTasks(departmentId: String): Flow<List<AcademicTask>>
    fun observeAllTasks(): Flow<List<AcademicTask>>

    suspend fun toggleTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit>

    suspend fun saveTaskWithPolicy(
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
        submissionMethod: String,
        attachments: List<PostAttachment> = emptyList(),
        notifyAudience: Boolean = true,
        onUploadProgress: (UploadProgressState) -> Unit = {}
    ): Result<String>

    suspend fun deleteTask(actor: UserProfile, task: AcademicTask): Result<Unit>

    suspend fun seedInitialTasksIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String? = null
    ): Result<Unit>
}

class FirestoreTasksModel(
    private val db: FirebaseFirestore,
    private val auditModel: AuditModel,
    private val notificationDispatcher: NotificationDispatcher,
    private val cloudStorageModel: CloudStorageModel? = null,
    private val auth: FirebaseAuth = Firebase.auth
) : TasksModel {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeTasksForStudent(profile: UserProfile): Flow<List<AcademicTask>> = flow {
        val uid = auth.currentUser?.uid
        val keys = profile.studentAudienceKeys()
        if (uid.isNullOrBlank() || !profile.isApproved || keys.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val tasksFlow = db.collection("tasks")
            .whereEqualTo("active", true)
            .whereIn("audienceKey", keys)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TaskDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "tasks")
                }
                throw unwrapped
            }
        val completedFlow = observeCompletedTaskTimestamps(uid)
        emitAll(
            combine(tasksFlow, completedFlow) { dtos, completedMap ->
                dtos.map { dto ->
                    val completedAt = completedMap[dto.id]
                    dto.toDomain(
                        completed = completedMap.containsKey(dto.id),
                        completedAtMillis = completedAt
                    )
                }.sortedWith(compareBy({ it.completed }, { it.dueAtMillis }))
            }
        )
    }

    override fun observeDepartmentTasks(departmentId: String): Flow<List<AcademicTask>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val tasksFlow = db.collection("tasks")
            .whereEqualTo("departmentId", departmentId)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TaskDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "tasks")
                }
                throw unwrapped
            }
        val completedFlow = observeCompletedTaskTimestamps(uid)
        emitAll(
            combine(tasksFlow, completedFlow) { dtos, completedMap ->
                dtos.map { dto ->
                    val completedAt = completedMap[dto.id]
                    dto.toDomain(
                        completed = completedMap.containsKey(dto.id),
                        completedAtMillis = completedAt
                    )
                }.sortedWith(compareBy({ it.completed }, { it.dueAtMillis }))
            }
        )
    }

    override fun observeAllTasks(): Flow<List<AcademicTask>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val tasksFlow = db.collection("tasks")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    TaskDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "tasks")
                }
                throw unwrapped
            }
        val completedFlow = observeCompletedTaskTimestamps(uid)
        emitAll(
            combine(tasksFlow, completedFlow) { dtos, completedMap ->
                dtos.map { dto ->
                    val completedAt = completedMap[dto.id]
                    dto.toDomain(
                        completed = completedMap.containsKey(dto.id),
                        completedAtMillis = completedAt
                    )
                }.sortedWith(compareBy({ it.completed }, { it.dueAtMillis }))
            }
        )
    }

    private fun observeCompletedTaskTimestamps(uid: String): Flow<Map<String, Long?>> = flow {
        if (uid.isBlank()) {
            emit(emptyMap())
            return@flow
        }
        val path = "users/$uid/completed_tasks"
        emitAll(
            db.collection("users").document(uid).collection("completed_tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CompletedTaskMarkerDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).associate { marker ->
                        marker.id to marker.completedAt?.toDate()?.time
                    }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun toggleTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit> {
        if (uid.isBlank() || taskId.isBlank()) {
            return Result.failure(IllegalArgumentException("بيانات المهمة أو المستخدم غير مكتملة."))
        }
        val path = "users/$uid/completed_tasks/$taskId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            val docRef = db.collection("users")
                .document(currentUid)
                .collection("completed_tasks")
                .document(taskId)
            if (completed) {
                docRef.set(
                    mapOf(
                        "taskId" to taskId,
                        "completedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (completed) OperationType.CREATE else OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveTaskWithPolicy(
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
        groupId: String,
        academicYear: AcademicYear,
        dueAtMillis: Long,
        points: Int,
        instructorName: String,
        submissionMethod: String,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        onUploadProgress: (UploadProgressState) -> Unit
    ): Result<String> {
        val cleanCourseCode = courseCode.trim().uppercase()
        if (!actor.canManageCourse(departmentId, cleanCourseCode)) {
            return Result.failure(
                IllegalAccessException(
                    if (actor.isFacultyMember) {
                        "يمكن لعضو هيئة التدريس إدارة مهام المقررات المسندة إليه فقط (${actor.assignedCourseCodes.joinToString("، ")})."
                    } else {
                        "ليست لديك صلاحية إدارة مهام هذا القسم."
                    }
                )
            )
        }
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        val cleanCourseName = courseName.trim()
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
        val attachmentValidation = TaskAttachmentPolicy.validateAttachments(attachments)
        if (attachmentValidation.isFailure) {
            return Result.failure(attachmentValidation.exceptionOrNull()!!)
        }

        val cleanPoints = points.coerceIn(0, 1000)
        val cleanGroupId = groupId.trim()
        val isNew = existingId.isNullOrBlank()
        val targetTaskId = if (isNew) db.collection("tasks").document().id else existingId!!
        val audienceKey = AcademicPost.buildAudienceKey(departmentId, majorId, academicYear, cleanGroupId)
        val localAttachments = attachments.filter {
            it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
        }
        val cloudOnlyAttachments = attachments.filterNot {
            it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
        }
        val createdPlaceholderDoc = isNew && localAttachments.isNotEmpty()
        val resolvedAttachments = if (localAttachments.isEmpty()) {
            attachments
        } else {
            val storage = cloudStorageModel
                ?: return Result.failure(IllegalStateException("خدمة رفع المرفقات السحابية غير مهيأة حاليًا."))
            if (createdPlaceholderDoc) {
                val placeholderTask = AcademicTask(
                    id = targetTaskId,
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
                    attachments = cloudOnlyAttachments,
                    active = false,
                    createdByUid = actor.uid,
                    createdByName = actor.displayName,
                    updatedAtMillis = System.currentTimeMillis()
                )
                saveTaskDocument(placeholderTask, isNew = true)
                    .getOrElse { return Result.failure(it) }
            }
            val totalFiles = localAttachments.size
            var uploadedCount = 0
            val out = mutableListOf<PostAttachment>()
            for (att in attachments) {
                val ref = att.urlOrReference.trim()
                if (!ref.startsWith("content://", ignoreCase = true)) {
                    out += att
                    continue
                }
                val fileNo = uploadedCount + 1
                onUploadProgress(
                    UploadProgressState(
                        isUploading = true,
                        progress = (uploadedCount.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f),
                        statusLabel = "جارٍ رفع المرفق ($fileNo من $totalFiles): ${att.fileName}",
                        completedFiles = uploadedCount,
                        totalFiles = totalFiles
                    )
                )
                val uploadRes = storage.uploadTaskAttachment(
                    localUriString = ref,
                    departmentId = departmentId,
                    taskId = targetTaskId,
                    originalFileName = att.fileName,
                    mimeType = att.mimeType,
                    onProgress = { fraction ->
                        val overall = ((uploadedCount + fraction) / totalFiles.toFloat()).coerceIn(0f, 1f)
                        onUploadProgress(
                            UploadProgressState(
                                isUploading = true,
                                progress = overall,
                                statusLabel = "جارٍ رفع المرفق ($fileNo من $totalFiles): ${att.fileName}",
                                completedFiles = uploadedCount,
                                totalFiles = totalFiles
                            )
                        )
                    }
                )
                val uploaded = uploadRes.getOrElse { err ->
                    val detail = if (createdPlaceholderDoc) {
                        "تعذر رفع المرفق «${att.fileName}»: ${err.localizedMessage ?: "خطأ غير متوقع"}. تم حفظ المهمة مؤقتًا كغير منشورة."
                    } else {
                        "تعذر رفع المرفق «${att.fileName}»: ${err.localizedMessage ?: "خطأ غير متوقع"}."
                    }
                    return Result.failure(IllegalStateException(detail, err))
                }
                uploadedCount++
                out += att.copy(
                    sizeBytes = uploaded.sizeBytes.coerceAtLeast(1L),
                    mimeType = uploaded.mimeType,
                    urlOrReference = uploaded.downloadUrl
                )
            }
            onUploadProgress(
                UploadProgressState(
                    isUploading = true,
                    progress = 1f,
                    statusLabel = "جارٍ حفظ المهمة والمرفقات...",
                    completedFiles = totalFiles,
                    totalFiles = totalFiles
                )
            )
            out
        }

        val task = AcademicTask(
            id = targetTaskId,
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
            attachments = resolvedAttachments,
            active = true,
            createdByUid = actor.uid,
            createdByName = actor.displayName,
            updatedAtMillis = System.currentTimeMillis()
        )
        val res = saveTaskDocument(task, isNew = isNew && !createdPlaceholderDoc)
        res.onSuccess { savedId ->
            auditModel.recordLog(
                action = if (isNew) "TASK_CREATED" else "TASK_UPDATED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = departmentId,
                targetType = "TASK",
                targetId = savedId,
                summary = "${if (isNew) "إضافة" else "تحديث"} مهمة $cleanTitle ($cleanCourseName)",
                scope = audienceKey
            )
            if (notifyAudience) {
                val notifTitle = if (isNew) {
                    "${taskType.arabicLabel}: $cleanTitle"
                } else {
                    "تحديث ${taskType.arabicLabel}: $cleanTitle"
                }
                val notifBody = "$cleanCourseName • ${cleanDescription.take(240)}"
                notificationDispatcher.createTargetedNotification(
                    postId = savedId,
                    title = notifTitle.take(180),
                    body = notifBody.take(400),
                    category = PostCategory.TASK,
                    departmentId = departmentId,
                    majorId = majorId,
                    groupId = cleanGroupId,
                    academicYear = academicYear,
                    createdByUid = actor.uid
                )
            }
        }
        return res
    }

    private suspend fun saveTaskDocument(task: AcademicTask, isNew: Boolean): Result<String> {
        var docPath = "tasks"
        return try {
            val uid = requireUserId()
            val docRef = if (task.id.isBlank()) {
                db.collection("tasks").document()
            } else {
                db.collection("tasks").document(task.id)
            }
            docPath = docRef.path
            if (isNew || task.id.isBlank()) {
                docRef.set(TaskDto.toCreateMap(task.copy(createdByUid = uid))).await()
            } else {
                docRef.update(TaskDto.toUpdateMap(task)).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTask(actor: UserProfile, task: AcademicTask): Result<Unit> {
        if (!actor.canManageCourse(task.departmentId, task.courseCode)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية أرشفة هذه المهمة."))
        }
        val path = "tasks/${task.id}"
        val res = try {
            requireUserId()
            require(task.id.isNotBlank())
            db.collection("tasks").document(task.id).update(
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
        res.onSuccess {
            auditModel.recordLog(
                action = "TASK_ARCHIVED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = task.departmentId,
                targetType = "TASK",
                targetId = task.id,
                summary = "أرشفة المهمة ${task.title}"
            )
        }
        return res
    }

    override suspend fun seedInitialTasksIfEmpty(
        creatorUid: String,
        creatorName: String,
        departmentId: String?
    ): Result<Unit> = try {
        val scopedDept = departmentId?.takeIf { it.isNotBlank() }
        val query = if (scopedDept != null) {
            db.collection("tasks").whereEqualTo("departmentId", scopedDept).limit(1)
        } else {
            db.collection("tasks").limit(1)
        }
        val existing = query.get().await()
        if (existing.isEmpty) {
            val uid = creatorUid.ifBlank { requireUserId() }
            val name = creatorName.ifBlank { "رئاسة القسم" }
            val candidates = DefaultTaskSeed.entries(uid, name).let { all ->
                if (scopedDept != null) all.filter { it.second.departmentId == scopedDept } else all
            }
            if (candidates.isEmpty() && scopedDept != null) {
                return Result.failure(
                    IllegalStateException("لا توجد مهام نموذجية جاهزة لهذا القسم؛ استخدم زر «إضافة مهمة جديدة».")
                )
            }
            val batch = db.batch()
            candidates.forEach { (id, task) ->
                batch.set(db.collection("tasks").document(id), TaskDto.toCreateMap(task))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "tasks")
        Result.failure(e)
    }
}

object DefaultTaskSeed {
    fun entries(creatorUid: String, creatorName: String): List<Pair<String, AcademicTask>> {
        val now = System.currentTimeMillis()
        val hour = 3600_000L
        val day = 24L * hour
        return listOf(
            "task_cs_algo_lab" to AcademicTask(
                id = "task_cs_algo_lab",
                title = "تسليم التكليف العملي الثالث: خوارزميات البحث والترتيب",
                description = "تنفيذ خوارزميتي Merge Sort وQuick Sort بلغة Kotlin مع مقارنة زمن التنفيذ على مدخلات متنوعة وتوثيق النتائج في تقرير مختصر.",
                courseCode = "CS201",
                courseName = "هياكل البيانات والخوارزميات",
                taskType = AcademicTaskType.ASSIGNMENT,
                priority = TaskPriority.HIGH,
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "",
                academicYear = AcademicYear.ALL,
                audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.ALL),
                dueAtMillis = now + 20L * hour,
                points = 15,
                instructorName = "د. أحمد المنصور",
                submissionMethod = "رفع ملف PDF + الكود عبر بوابة المقرر",
                active = true,
                createdByUid = creatorUid,
                createdByName = creatorName
            ),
            "task_cs_se_srs" to AcademicTask(
                id = "task_cs_se_srs",
                title = "تقرير تحليل المتطلبات ووثيقة SRS لمشروع المادة",
                description = "إعداد وثيقة مواصفات المتطلبات البرمجية متضمنة حالات الاستخدام ومخطط الأصناف المبدئي ومصفوفة الأدوار.",
                courseCode = "CS304",
                courseName = "هندسة البرمجيات",
                taskType = AcademicTaskType.PROJECT,
                priority = TaskPriority.HIGH,
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "",
                academicYear = AcademicYear.ALL,
                audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.ALL),
                dueAtMillis = now + 4L * day,
                points = 25,
                instructorName = "د. سارة العتيبي",
                submissionMethod = "تسليم إلكتروني بصيغة PDF باسم قائد الفريق",
                active = true,
                createdByUid = creatorUid,
                createdByName = creatorName
            ),
            "task_cs_ai_quiz" to AcademicTask(
                id = "task_cs_ai_quiz",
                title = "الاختبار القصير الثاني: تمثيل المعرفة والمنطق",
                description = "يشمل الاختبار الفصلين الثالث والرابع من المقرر مع التركيز على خوارزميات البحث الموجّه A* والاستدلال المنطقي.",
                courseCode = "AI210",
                courseName = "مقدمة في الذكاء الاصطناعي",
                taskType = AcademicTaskType.QUIZ,
                priority = TaskPriority.MEDIUM,
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "",
                academicYear = AcademicYear.ALL,
                audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.ALL),
                dueAtMillis = now + 7L * day,
                points = 10,
                instructorName = "د. طارق الشمري",
                submissionMethod = "حضوري في قاعة 204 الساعة 10:00 صباحًا",
                active = true,
                createdByUid = creatorUid,
                createdByName = creatorName
            ),
            "task_cs_db_lab" to AcademicTask(
                id = "task_cs_db_lab",
                title = "ورقة معمل قواعد البيانات: التطبيع والاستعلامات المتقدمة",
                description = "تحويل مخطط الكيانات إلى الجداول العلائقية حتى الصيغة المعيارية الثالثة 3NF وكتابة استعلامات SQL المطلوبة.",
                courseCode = "CS220",
                courseName = "نظم قواعد البيانات",
                taskType = AcademicTaskType.LAB,
                priority = TaskPriority.MEDIUM,
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "",
                academicYear = AcademicYear.ALL,
                audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.ALL),
                dueAtMillis = now + 10L * day,
                points = 15,
                instructorName = "أ. نورة الدوسري",
                submissionMethod = "تسليم ملف SQL المرفق في معمل 3",
                active = true,
                createdByUid = creatorUid,
                createdByName = creatorName
            ),
            "task_cs_y2_midterm" to AcademicTask(
                id = "task_cs_y2_midterm",
                title = "موعد تسليم مقترحات مشاريع السنة الثانية",
                description = "تثبيت عنوان المشروع وأسماء أعضاء المجموعة والحصول على موافقة المرشد الأكاديمي للمستوى الثاني.",
                courseCode = "CS299",
                courseName = "ندوة ومشروع المستوى الثاني",
                taskType = AcademicTaskType.PRESENTATION,
                priority = TaskPriority.LOW,
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "",
                academicYear = AcademicYear.YEAR_2,
                audienceKey = AcademicPost.buildAudienceKey("dept_cs", "", AcademicYear.YEAR_2),
                dueAtMillis = now + 12L * day,
                points = 10,
                instructorName = "د. خالد الحربي",
                submissionMethod = "اعتماد الاستمارة لدى منسق السنة الثانية",
                active = true,
                createdByUid = creatorUid,
                createdByName = creatorName
            ),
            "task_is_erp_case" to AcademicTask(
                id = "task_is_erp_case",
                title = "دراسة حالة: تكامل أنظمة تخطيط موارد المؤسسات",
                description = "تحليل نموذج تطبيقي لنظام ERP وتحديد نقاط التحسين في تدفق البيانات والتقارير الإدارية.",
                courseCode = "IS301",
                courseName = "تحليل وتصميم نظم المعلومات",
                taskType = AcademicTaskType.ASSIGNMENT,
                priority = TaskPriority.HIGH,
                collegeId = "col_eng",
                departmentId = "dept_is",
                majorId = "",
                academicYear = AcademicYear.ALL,
                audienceKey = AcademicPost.buildAudienceKey("dept_is", "", AcademicYear.ALL),
                dueAtMillis = now + 3L * day,
                points = 20,
                instructorName = "د. ريم الغامدي",
                submissionMethod = "رفع العرض والتقرير بصيغة PDF",
                active = true,
                createdByUid = creatorUid,
                createdByName = creatorName
            )
        )
    }
}
