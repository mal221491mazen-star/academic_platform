package com.example.data.repository

import com.example.data.remote.dto.CompletedTaskMarkerDto
import com.example.data.remote.dto.TaskDto
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.example.data.util.unwrapFirestoreError
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicTask
import com.example.domain.model.AcademicTaskType
import com.example.domain.model.AcademicYear
import com.example.domain.model.TaskPriority
import com.example.domain.model.UserProfile
import com.example.domain.repository.TaskRepository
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

class FirestoreTaskRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : TaskRepository {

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

    override suspend fun setTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit> {
        val path = "users/$uid/completed_tasks/$taskId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            require(taskId.isNotBlank())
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

    override suspend fun saveTask(task: AcademicTask, isNew: Boolean): Result<String> {
        var docPath = "tasks"
        return try {
            val uid = requireUserId()
            val docRef = if (isNew || task.id.isBlank()) {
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

    override suspend fun deleteTask(taskId: String): Result<Unit> {
        val path = "tasks/$taskId"
        return try {
            requireUserId()
            require(taskId.isNotBlank())
            db.collection("tasks").document(taskId).update(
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
