package com.example.features.regulations.model

import com.example.core.audit.AuditModel
import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicYear
import com.example.core.model.RegulationScope
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface RegulationsModel {
    fun observeRegulationsForStudent(departmentId: String): Flow<List<RegulationDocument>>
    fun observeRegulationsForDepartmentHead(assignedDepartmentIds: List<String>): Flow<List<RegulationDocument>>
    fun observeAllRegulations(): Flow<List<RegulationDocument>>

    suspend fun saveRegulationWithPolicy(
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
        articleHighlights: String,
        onUploadProgress: (UploadProgressState) -> Unit = {}
    ): Result<String>

    suspend fun deleteRegulation(actor: UserProfile, regulation: RegulationDocument): Result<Unit>

    suspend fun recordRegulationOpened(
        actor: UserProfile,
        regulation: RegulationDocument,
        actionType: String = "OPEN_PDF"
    ): Result<Unit>

    suspend fun seedInitialRegulationsIfEmpty(
        creatorUid: String,
        departmentId: String? = null
    ): Result<Unit>
}

class FirestoreRegulationsModel(
    private val db: FirebaseFirestore,
    private val auditModel: AuditModel,
    private val cloudStorageModel: CloudStorageModel,
    private val auth: FirebaseAuth = Firebase.auth
) : RegulationsModel {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeRegulationsForStudent(departmentId: String): Flow<List<RegulationDocument>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("regulations")
                .whereEqualTo("active", true)
                .whereIn("departmentId", listOf("", departmentId))
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RegulationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.academicLevel.ordinal }, { it.scope.ordinal }, { it.title }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "regulations")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeRegulationsForDepartmentHead(
        assignedDepartmentIds: List<String>
    ): Flow<List<RegulationDocument>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }

        val universityFlow: Flow<List<RegulationDocument>> = db.collection("regulations")
            .whereEqualTo("active", true)
            .whereEqualTo("departmentId", "")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    RegulationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toDomain() }
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "regulations")
                }
                throw unwrapped
            }

        val deptIds = assignedDepartmentIds.filter { it.isNotBlank() }.take(10)
        val departmentFlow: Flow<List<RegulationDocument>> = if (deptIds.isEmpty()) {
            flowOf(emptyList())
        } else {
            db.collection("regulations")
                .whereEqualTo("active", true)
                .whereIn("departmentId", deptIds)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RegulationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "regulations")
                    }
                    throw unwrapped
                }
        }

        emitAll(
            combine(universityFlow, departmentFlow) { uni, dept ->
                (uni + dept)
                    .distinctBy { it.id }
                    .sortedWith(compareBy({ it.academicLevel.ordinal }, { it.scope.ordinal }, { it.title }))
            }
        )
    }

    override fun observeAllRegulations(): Flow<List<RegulationDocument>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("regulations")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RegulationDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.academicLevel.ordinal }, { it.scope.ordinal }, { it.title }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "regulations")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun saveRegulationWithPolicy(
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
        articleHighlights: String,
        onUploadProgress: (UploadProgressState) -> Unit
    ): Result<String> {
        if (scope == RegulationScope.UNIVERSITY && !actor.isSystemAdmin) {
            return Result.failure(IllegalAccessException("نشر لوائح الجامعة متاح لمشرف النظام فقط."))
        }
        if (scope == RegulationScope.DEPARTMENT && !actor.canManageDepartmentContentIn(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية إدارة لوائح هذا القسم."))
        }
        val cleanTitle = title.trim()
        val cleanDescription = description.trim()
        val cleanCode = documentCode.trim().uppercase()
        val trimmedUrl = pdfUrl.trim()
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
        if (trimmedUrl.isNotBlank() &&
            !trimmedUrl.startsWith("https://", ignoreCase = true) &&
            !trimmedUrl.startsWith("gs://", ignoreCase = true) &&
            !trimmedUrl.startsWith("content://", ignoreCase = true)
        ) {
            return Result.failure(IllegalArgumentException("رابط PDF يجب أن يبدأ بـ https:// أو gs:// أو يكون ملفًا محددًا من الجهاز."))
        }
        if (trimmedUrl.isBlank() && cleanHighlights.length < 10) {
            return Result.failure(IllegalArgumentException("يرجى إرفاق ملف/رابط PDF أو كتابة بنود اللائحة (10 أحرف على الأقل) لإنشاء مستند PDF."))
        }

        val isLocalPdf = trimmedUrl.startsWith("content://", ignoreCase = true)
        var finalPdfUrl = trimmedUrl
        var finalSizeBytes = fileSizeBytes
        var finalFileName = fileName
        var preallocatedId: String? = null

        if (isLocalPdf) {
            val targetId = existingId?.takeIf { it.isNotBlank() }
                ?: db.collection("regulations").document().id
            preallocatedId = targetId
            val targetDept = if (scope == RegulationScope.UNIVERSITY) "" else departmentId
            val sourceName = fileName.trim().ifBlank { "${cleanCode.lowercase()}.pdf" }

            onUploadProgress(
                UploadProgressState(
                    isUploading = true,
                    progress = 0f,
                    statusLabel = "جارٍ رفع ملف اللائحة ($sourceName)...",
                    completedFiles = 0,
                    totalFiles = 1
                )
            )
            val uploadRes = cloudStorageModel.uploadRegulationPdf(
                localUriString = trimmedUrl,
                scope = scope,
                departmentId = targetDept,
                regulationId = targetId,
                originalFileName = sourceName,
                onProgress = { fraction ->
                    onUploadProgress(
                        UploadProgressState(
                            isUploading = true,
                            progress = fraction,
                            statusLabel = "جارٍ رفع ملف اللائحة ($sourceName)...",
                            completedFiles = 0,
                            totalFiles = 1
                        )
                    )
                }
            )
            val uploaded = uploadRes.getOrElse { err ->
                return Result.failure(err)
            }
            finalPdfUrl = uploaded.downloadUrl
            finalSizeBytes = uploaded.sizeBytes
            finalFileName = fileName.trim().ifBlank { uploaded.sanitizedFileName }
            onUploadProgress(
                UploadProgressState(
                    isUploading = true,
                    progress = 1f,
                    statusLabel = "جارٍ حفظ بيانات اللائحة...",
                    completedFiles = 1,
                    totalFiles = 1
                )
            )
        }

        val normalizedFileName = finalFileName.trim()
            .ifBlank { "${cleanCode.lowercase()}.pdf" }
            .let { if (it.endsWith(".pdf", ignoreCase = true)) it else "$it.pdf" }

        val isNew = existingId.isNullOrBlank()
        val effectiveId = existingId?.takeIf { it.isNotBlank() } ?: preallocatedId?.trim().orEmpty()
        val targetDept = if (scope == RegulationScope.UNIVERSITY) "" else departmentId
        val regulation = RegulationDocument(
            id = effectiveId,
            title = cleanTitle,
            description = cleanDescription,
            documentCode = cleanCode,
            scope = scope,
            collegeId = collegeId.ifBlank { "col_eng" },
            departmentId = targetDept,
            academicLevel = academicLevel,
            versionLabel = versionLabel.trim().ifBlank { "2025/2026" },
            fileName = normalizedFileName,
            fileSizeBytes = finalSizeBytes.coerceAtLeast(64_000L),
            pdfUrl = finalPdfUrl,
            articleHighlights = cleanHighlights.ifBlank { cleanDescription },
            active = true,
            createdByUid = actor.uid,
            updatedAtMillis = System.currentTimeMillis()
        )
        val res = saveRegulationDocument(regulation, isNew)
        res.onSuccess { savedId ->
            auditModel.recordLog(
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

    private suspend fun saveRegulationDocument(regulation: RegulationDocument, isNew: Boolean): Result<String> {
        var docPath = "regulations"
        return try {
            val uid = requireUserId()
            val docRef = if (regulation.id.isNotBlank()) {
                db.collection("regulations").document(regulation.id)
            } else {
                db.collection("regulations").document()
            }
            docPath = docRef.path
            if (isNew || regulation.id.isBlank()) {
                docRef.set(RegulationDto.toCreateMap(regulation.copy(createdByUid = uid))).await()
            } else {
                docRef.update(RegulationDto.toUpdateMap(regulation)).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteRegulation(actor: UserProfile, regulation: RegulationDocument): Result<Unit> {
        val allowed = if (regulation.scope == RegulationScope.UNIVERSITY) {
            actor.isSystemAdmin
        } else {
            actor.canManageDepartmentContentIn(regulation.departmentId)
        }
        if (!allowed) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية أرشفة هذه اللائحة."))
        }
        val docPath = "regulations/${regulation.id}"
        val res = try {
            requireUserId()
            require(regulation.id.isNotBlank())
            db.collection("regulations").document(regulation.id).update(
                mapOf(
                    "active" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
        res.onSuccess {
            auditModel.recordLog(
                action = "REGULATION_ARCHIVED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = regulation.departmentId.ifBlank { "SYSTEM" },
                targetType = "REGULATION",
                targetId = regulation.id,
                summary = "أرشفة اللائحة ${regulation.documentCode} (${regulation.title})"
            )
        }
        return res
    }

    override suspend fun recordRegulationOpened(
        actor: UserProfile,
        regulation: RegulationDocument,
        actionType: String
    ): Result<Unit> {
        if (!actor.isApproved) {
            return Result.failure(IllegalAccessException("حسابك غير معتمد بعد."))
        }
        return auditModel.recordLog(
            action = "REGULATION_OPENED",
            actorUid = actor.uid,
            actorName = actor.displayName,
            departmentId = regulation.departmentId.ifBlank { "SYSTEM" },
            targetType = "REGULATION",
            targetId = regulation.id,
            summary = "عرض/تحميل اللائحة ${regulation.documentCode} (${regulation.title}) [$actionType]",
            scope = regulation.scope.name
        )
    }

    override suspend fun seedInitialRegulationsIfEmpty(
        creatorUid: String,
        departmentId: String?
    ): Result<Unit> = try {
        val scopedDept = departmentId?.takeIf { it.isNotBlank() }
        val query = if (scopedDept != null) {
            db.collection("regulations").whereEqualTo("departmentId", scopedDept).limit(1)
        } else {
            db.collection("regulations").limit(1)
        }
        val existing = query.get().await()
        if (existing.isEmpty) {
            val uid = creatorUid.ifBlank { requireUserId() }
            val candidates = DefaultRegulationSeed.entries(uid).let { all ->
                if (scopedDept != null) {
                    all.filter { (_, doc) ->
                        doc.scope == RegulationScope.DEPARTMENT && doc.departmentId == scopedDept
                    }
                } else {
                    all
                }
            }
            if (candidates.isEmpty() && scopedDept != null) {
                return Result.failure(
                    IllegalStateException("لا توجد لوائح نموذجية جاهزة لهذا القسم؛ استخدم زر «إضافة لائحة PDF».")
                )
            }
            val batch = db.batch()
            candidates.forEach { (id, doc) ->
                batch.set(db.collection("regulations").document(id), RegulationDto.toCreateMap(doc))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "regulations")
        Result.failure(e)
    }
}

object DefaultRegulationSeed {
    fun entries(creatorUid: String): List<Pair<String, RegulationDocument>> = listOf(
        "reg_uni_academic_general" to RegulationDocument(
            id = "reg_uni_academic_general",
            title = "اللائحة الأكاديمية العامة للدراسة والامتحانات",
            description = "تنظم نظام الساعات المعتمدة، الحضور والغياب، ضوابط الامتحانات، والتقديرات الأكاديمية لجميع طلبة الجامعة.",
            documentCode = "REG-UNI-01",
            scope = RegulationScope.UNIVERSITY,
            collegeId = "col_eng",
            departmentId = "",
            academicLevel = AcademicYear.ALL,
            versionLabel = "الإصدار 2025/2026",
            fileName = "university_academic_bylaws_2026.pdf",
            fileSizeBytes = 248_000L,
            pdfUrl = "",
            articleHighlights = """
                المادة (1): يلتزم الطالب بالحضور بنسبة لا تقل عن 75% من إجمالي ساعات المحاضرات والمعامل لكل مقرر دراسي.
                المادة (2): الحد الأدنى للعبء الدراسي في الفصل الاعتيادي 12 ساعة معتمدة، والحد الأقصى 18 ساعة معتمدة (أو 21 ساعة للمتفوقين).
                المادة (3): يُحرم الطالب من دخول الاختبار النهائي إذا تجاوزت نسبة غيابه المسموح به دون عذر مقبول لدى عمادة الكلية.
                المادة (4): يحسب المعدل التراكمي من 4.00 نقاط، ويشترط ألا يقل المعدل التراكمي عن 2.00 للبقاء في الوضع الأكاديمي المنتظم.
                المادة (5): تُقدّم طلبات التظلم والمراجعة خلال خمسة أيام عمل من تاريخ إعلان النتائج الرسمية عبر بوابة القسم.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_uni_conduct_integrity" to RegulationDocument(
            id = "reg_uni_conduct_integrity",
            title = "مدونة السلوك الجامعي والنزاهة الأكاديمية",
            description = "القواعد الجامعية المنظمة للأمانة العلمية، توثيق المصادر، ولجان الانضباط داخل الحرم الجامعي.",
            documentCode = "REG-UNI-02",
            scope = RegulationScope.UNIVERSITY,
            collegeId = "col_eng",
            departmentId = "",
            academicLevel = AcademicYear.ALL,
            versionLabel = "الإصدار 2025",
            fileName = "university_integrity_code.pdf",
            fileSizeBytes = 174_000L,
            pdfUrl = "",
            articleHighlights = """
                البند الأول: يلتزم جميع الطلبة بالأمانة العلمية في التكاليف والبحوث والمشاريع البرمجية وتوثيق جميع المراجع المعتمدة.
                البند الثاني: يُعد الانتحال العلمي أو تقديم أعمال الغير مخالفة أكاديمية تستوجب الإحالة إلى لجنة الانضباط.
                البند الثالث: يمنع استخدام الأجهزة الذكية أو المذكرات غير المصرح بها داخل قاعات الاختبارات.
                البند الرابع: يحق للطالب الاطلاع على محضر اللجنة والتظلم وفق الأطر النظامية المعتمدة في الجامعة.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_cs_y1_foundation" to RegulationDocument(
            id = "reg_cs_y1_foundation",
            title = "دليل المستوى الأول - التسجيل والإرشاد الأكاديمي",
            description = "لائحة القسم الخاصة بطلبة السنة الأولى حول المتطلبات الأساسية، المعامل، واختيار التخصص.",
            documentCode = "REG-CS-Y1",
            scope = RegulationScope.DEPARTMENT,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            academicLevel = AcademicYear.YEAR_1,
            versionLabel = "2025/2026",
            fileName = "cs_level1_orientation_guide.pdf",
            fileSizeBytes = 192_000L,
            pdfUrl = "",
            articleHighlights = """
                1. يشترط لاجتياز مقررات البرمجة الأساسية حضور جميع جلسات المعمل الأسبوعية وتسليم التمارين العملية.
                2. يتم توزيع طلبة السنة الأولى على التخصصات الدقيقة (الذكاء الاصطناعي / هندسة البرمجيات) نهاية الفصل الثاني بناءً على الرغبة والمعدل.
                3. يلتزم كل طالب بمقابلة المرشد الأكاديمي قبل تثبيت الجدول الدراسي في أسبوع السحب والإضافة.
                4. الحد الأدنى لدرجة النجاح في المقررات التخصصية الأساسية هو 60%.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_cs_y2_prereq" to RegulationDocument(
            id = "reg_cs_y2_prereq",
            title = "لائحة المتطلبات السابقة ومشاريع السنة الثانية",
            description = "ضوابط التسجيل في مقررات هياكل البيانات، قواعد البيانات، والانتقال بين المسارات في السنة الثانية.",
            documentCode = "REG-CS-Y2",
            scope = RegulationScope.DEPARTMENT,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            academicLevel = AcademicYear.YEAR_2,
            versionLabel = "2025/2026",
            fileName = "cs_level2_prerequisites.pdf",
            fileSizeBytes = 165_000L,
            pdfUrl = "",
            articleHighlights = """
                أولًا: لا يُسمح بتسجيل مقرر هياكل البيانات والخوارزميات قبل اجتياز مقرر البرمجة المهيكلة بنجاح.
                ثانيًا: يُخصص 40% من تقييم مقررات التخصص للمشاريع العملية والاختبارات المعملية المستمرة.
                ثالثًا: يجوز لطالب السنة الثانية التحويل بين مساري هندسة البرمجيات والذكاء الاصطناعي قبل بدء الأسبوع الثالث بموافقة رئيس القسم.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_cs_y3_internship" to RegulationDocument(
            id = "reg_cs_y3_internship",
            title = "لائحة التدريب الميداني وضوابط المعامل المتقدمة",
            description = "شروط قبول جهات التدريب الصيفي، تقييم تقارير التدريب، ومعايير جودة البرمجيات للمستوى الثالث.",
            documentCode = "REG-CS-Y3",
            scope = RegulationScope.DEPARTMENT,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            academicLevel = AcademicYear.YEAR_3,
            versionLabel = "2026",
            fileName = "cs_level3_internship_bylaw.pdf",
            fileSizeBytes = 210_000L,
            pdfUrl = "",
            articleHighlights = """
                المادة (1): يلتزم طالب السنة الثالثة بإتمام 240 ساعة تدريب ميداني معتمدة في جهة تقنية مرخصة بعد إنهاء 90 ساعة دراسية.
                المادة (2): يرفع الطالب تقرير متابعة دوري كل أسبوعين موقّعًا من المشرف الميداني والمشرف الأكاديمي.
                المادة (3): تتم مناقشة التقرير النهائي للتدريب أمام لجنة القسم في الأسبوع الأول من الفصل التالي.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_cs_y4_graduation" to RegulationDocument(
            id = "reg_cs_y4_graduation",
            title = "لائحة مشاريع التخرج والمناقشة النهائية",
            description = "الدليل الرسمي لتشكيل فرق التخرج، مقترحات البحث، هيكلية الرسالة، ومعايير التحكيم للسنة الرابعة.",
            documentCode = "REG-CS-Y4",
            scope = RegulationScope.DEPARTMENT,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            academicLevel = AcademicYear.YEAR_4,
            versionLabel = "الإصدار الثالث",
            fileName = "cs_level4_graduation_project_rules.pdf",
            fileSizeBytes = 285_000L,
            pdfUrl = "",
            articleHighlights = """
                1. يتكون فريق مشروع التخرج من 2 إلى 4 طلاب بحد أقصى تحت إشراف عضو هيئة تدريس من القسم.
                2. يُقدّم مقترح المشروع (Proposal) خلال الأسبوعين الأولين من الفصل السابع متضمنًا خطة التنفيذ والمنهجية.
                3. يلتزم الفريق بتسليم النسخة الأولية للوثيقة والنظام البرمجي قبل موعد المناقشة بعشرة أيام.
                4. توزيع الدرجات: 30% متابعة المشرف، 30% جودة التطبيق العملي، 40% التقرير والعرض والمناقشة أمام اللجنة.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_uni_y5_honors" to RegulationDocument(
            id = "reg_uni_y5_honors",
            title = "لائحة التخرج ومراتب الشرف والبرامج الممتدة",
            description = "ضوابط إتمام متطلبات التخرج، معادلة الساعات، وشروط الحصول على مرتبة الشرف الأولى والثانية.",
            documentCode = "REG-UNI-Y5",
            scope = RegulationScope.UNIVERSITY,
            collegeId = "col_eng",
            departmentId = "",
            academicLevel = AcademicYear.YEAR_5,
            versionLabel = "2025/2026",
            fileName = "university_honors_graduation_rules.pdf",
            fileSizeBytes = 158_000L,
            pdfUrl = "",
            articleHighlights = """
                المادة (1): تمنح مرتبة الشرف الأولى للطالب الحاصل على معدل تراكمي لا يقل عن 3.75 من 4.00 دون رسوب في أي مقرر.
                المادة (2): تمنح مرتبة الشرف الثانية للطالب الحاصل على معدل تراكمي بين 3.25 و3.74 خلال المدة النظامية للتخرج.
                المادة (3): تستكمل إجراءات إخلاء الطرف وبراءة الذمة إلكترونيًا قبل إصدار وثيقة التخرج الرسمية.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        ),
        "reg_is_y2_db" to RegulationDocument(
            id = "reg_is_y2_db",
            title = "لائحة مشاريع نظم المعلومات وقواعد البيانات",
            description = "معايير تصميم النظم وإدارة البيانات المعملية لطلبة السنة الثانية في قسم نظم المعلومات.",
            documentCode = "REG-IS-Y2",
            scope = RegulationScope.DEPARTMENT,
            collegeId = "col_eng",
            departmentId = "dept_is",
            academicLevel = AcademicYear.YEAR_2,
            versionLabel = "2025/2026",
            fileName = "is_level2_database_projects.pdf",
            fileSizeBytes = 148_000L,
            pdfUrl = "",
            articleHighlights = """
                1. يلتزم طلبة مسار نظم المعلومات بتسليم مخططات ERD ووثيقة التحليل وفق معايير القسم.
                2. يُقيّم المشروع العملي بنسبة 35% في المقررات التطبيقية لقواعد البيانات وتحليل النظم.
            """.trimIndent(),
            active = true,
            createdByUid = creatorUid
        )
    )
}
