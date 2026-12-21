package com.example.core.roster

import com.example.core.config.AcademicFunctionsClient
import com.example.core.config.FunctionsCallResult
import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.identity.UserProfileDto
import com.example.core.model.AcademicYear
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.AffiliationRequestStatus
import com.example.core.model.AuthUserSession
import com.example.core.model.BatchCommitOutcome
import com.example.core.model.ImportBatchRecord
import com.example.core.model.RosterClaimOutcome
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudentVerificationMethod
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.spreadsheet.ImportSecurityHasher
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.WriteBatch
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface RosterModel {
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

    suspend fun recordScheduleImportBatch(record: ImportBatchRecord): Result<Unit>
    suspend fun submitAffiliationChangeRequest(request: AffiliationChangeRequest): Result<String>
    suspend fun reviewAffiliationChangeRequest(
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewerUid: String,
        reviewNote: String
    ): Result<Unit>
}

class FirestoreRosterModel(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val functionsClient: AcademicFunctionsClient? = null
) : RosterModel {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before accessing Firestore.")

    override fun observeDepartmentRoster(departmentId: String): Flow<List<StudentRosterEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("student_roster")
                .whereEqualTo("departmentId", departmentId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudentRosterDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedBy { it.studentNumber }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "student_roster")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllRoster(): Flow<List<StudentRosterEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("student_roster")
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        StudentRosterDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedBy { it.studentNumber }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "student_roster")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeImportBatches(departmentId: String?): Flow<List<ImportBatchRecord>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (departmentId.isNullOrBlank()) {
            db.collection("import_batches")
        } else {
            db.collection("import_batches").whereEqualTo("departmentId", departmentId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        ImportBatchDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "import_batches")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAffiliationChangeRequests(departmentId: String?): Flow<List<AffiliationChangeRequest>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (departmentId.isNullOrBlank()) {
            db.collection("affiliation_change_requests")
        } else {
            db.collection("affiliation_change_requests").whereEqualTo("currentDepartmentId", departmentId)
        }
        emitAll(
            query.snapshots()
                .map { snap ->
                    snap.toObjects(
                        AffiliationChangeRequestDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "affiliation_change_requests")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeMyAffiliationChangeRequests(uid: String): Flow<List<AffiliationChangeRequest>> = flow {
        val currentUid = auth.currentUser?.uid
        if (currentUid.isNullOrBlank() || uid.isBlank() || currentUid != uid) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("affiliation_change_requests")
                .whereEqualTo("uid", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        AffiliationChangeRequestDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == currentUid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "affiliation_change_requests")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun attemptRosterSelfBind(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        activationCode: String?
    ): Result<RosterClaimOutcome> {
        val cleanNo = ImportSecurityHasher.normalizeDigits(studentNumber).trim()
        val cleanCode = activationCode?.trim().orEmpty()
        if (cleanNo.isBlank()) {
            return Result.success(RosterClaimOutcome.ConflictBlocked("يرجى إدخال الرقم الجامعي أولًا."))
        }
        return try {
            val uid = requireUserId()
            check(uid == session.uid)
            val userRef = db.collection("users").document(uid)
            val existingUserSnap = userRef.get().await()
            val existingProfile = if (existingUserSnap.exists()) {
                existingUserSnap.toObject(UserProfileDto::class.java)?.toDomain()
            } else null

            if (existingProfile != null && existingProfile.rosterBound && existingProfile.studentNumber.isNotBlank()) {
                if (existingProfile.studentNumber != cleanNo) {
                    return Result.success(
                        RosterClaimOutcome.ConflictBlocked(
                            "هذا الحساب مرتبط مسبقًا برقم جامعي آخر (${existingProfile.studentNumber}). لتغيير الانتساب، قدّم طلب تعديل إداري."
                        )
                    )
                }
            }

            if (cleanCode.isNotBlank()) {
                when (val serverClaim = functionsClient?.claimStudentRosterEnrollment(
                    studentNumber = cleanNo,
                    activationCode = cleanCode,
                    displayName = displayName.ifBlank { session.displayName }
                )) {
                    is FunctionsCallResult.Success -> {
                        val claimed = serverClaim.value
                        if (session.email.isNotBlank()) {
                            runCatching {
                                userRef.collection("private").document("contact").set(
                                    mapOf("email" to session.email, "updatedAt" to FieldValue.serverTimestamp())
                                ).await()
                            }
                        }
                        val entry = StudentRosterEntry(
                            studentNumber = cleanNo,
                            fullName = displayName.ifBlank { session.displayName },
                            collegeId = claimed.collegeId,
                            departmentId = claimed.departmentId,
                            majorId = claimed.majorId,
                            groupId = claimed.groupId,
                            academicYear = claimed.academicYear,
                            boundUid = uid,
                            verificationMethod = claimed.verificationMethod
                        )
                        return Result.success(
                            RosterClaimOutcome.BoundSuccess(entry, claimed.verificationMethod)
                        )
                    }
                    is FunctionsCallResult.Failure -> {
                        val code = serverClaim.codeName?.uppercase().orEmpty()
                        if (code in setOf("PERMISSION_DENIED", "ALREADY_EXISTS", "FAILED_PRECONDITION", "INVALID_ARGUMENT")) {
                            val msg = when (code) {
                                "ALREADY_EXISTS" -> "رمز التفعيل أو الرقم الجامعي مرتبط بحساب آخر مسبقًا."
                                "FAILED_PRECONDITION" -> "سجل الطالب غير نشط حاليًا. راجع إدارة القسم."
                                "PERMISSION_DENIED" -> "رمز التفعيل أو البريد الجامعي غير مطابق لسجل الكلية."
                                else -> "بيانات التحقق غير صالحة. يرجى مراجعة الرقم الجامعي ورمز التفعيل."
                            }
                            return Result.success(RosterClaimOutcome.ConflictBlocked(msg))
                        }
                    }
                    FunctionsCallResult.Unavailable, null -> Unit
                }

                val ticketHash = ImportSecurityHasher.buildActivationTicketKey(cleanNo, cleanCode)
                val ticketRef = db.collection("student_activation_index").document(ticketHash)
                val ticketSnap = try {
                    ticketRef.get().await()
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) null else throw e
                }
                if (ticketSnap != null && ticketSnap.exists()) {
                    val ticketStudentNo = ticketSnap.getString("studentNumber").orEmpty()
                    val used = ticketSnap.getBoolean("used") == true
                    val ticketBoundUid = ticketSnap.getString("boundUid").orEmpty()
                    if (used || ticketBoundUid.isNotBlank()) {
                        return Result.success(
                            RosterClaimOutcome.ConflictBlocked(
                                "رمز التفعيل تم استخدامه مسبقًا أو السجل مرتبط بحساب آخر. تواصل مع رئيس القسم لاسترداد الحساب."
                            )
                        )
                    }
                    if (ticketStudentNo != cleanNo) {
                        return Result.success(
                            RosterClaimOutcome.ConflictBlocked("رمز التفعيل لا يطابق الرقم الجامعي المدخل.")
                        )
                    }
                    val collegeId = ticketSnap.getString("collegeId").orEmpty()
                    val departmentId = ticketSnap.getString("departmentId").orEmpty()
                    val majorId = ticketSnap.getString("majorId").orEmpty()
                    val groupId = ticketSnap.getString("groupId").orEmpty()
                    val academicYear = AcademicYear.fromRaw(ticketSnap.getString("academicYear"))

                    val batch = db.batch()
                    batch.update(
                        ticketRef,
                        mapOf(
                            "used" to true,
                            "boundUid" to uid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        db.collection("student_roster").document(cleanNo),
                        mapOf(
                            "boundUid" to uid,
                            "verificationMethod" to StudentVerificationMethod.ACTIVATION_CODE.name,
                            "lastClaimTicketHash" to ticketHash,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    applyUserBindWrite(
                        batch = batch,
                        userExists = existingUserSnap.exists(),
                        uid = uid,
                        displayName = displayName.ifBlank { session.displayName },
                        studentNumber = cleanNo,
                        collegeId = collegeId,
                        departmentId = departmentId,
                        majorId = majorId,
                        groupId = groupId,
                        academicYear = academicYear,
                        notificationsEnabled = existingProfile?.notificationsEnabled ?: true
                    )
                    batch.commit().await()

                    if (session.email.isNotBlank()) {
                        userRef.collection("private").document("contact").set(
                            mapOf("email" to session.email, "updatedAt" to FieldValue.serverTimestamp())
                        ).await()
                    }
                    val claimedSnap = db.collection("student_roster").document(cleanNo).get().await()
                    val entry = claimedSnap.toObject(StudentRosterDto::class.java)?.toDomain()
                        ?: StudentRosterEntry(
                            studentNumber = cleanNo,
                            fullName = displayName.ifBlank { session.displayName },
                            collegeId = collegeId,
                            departmentId = departmentId,
                            majorId = majorId,
                            groupId = groupId,
                            academicYear = academicYear,
                            boundUid = uid,
                            verificationMethod = StudentVerificationMethod.ACTIVATION_CODE
                        )
                    return Result.success(
                        RosterClaimOutcome.BoundSuccess(entry, StudentVerificationMethod.ACTIVATION_CODE)
                    )
                }
            }

            val rosterRef = db.collection("student_roster").document(cleanNo)
            val rosterSnap = try {
                rosterRef.get().await()
            } catch (e: FirebaseFirestoreException) {
                if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                    return Result.success(
                        RosterClaimOutcome.PendingManualReview(
                            reasonAr = if (cleanCode.isNotBlank()) {
                                "رمز التفعيل غير صالح أو البريد الجامعي غير مطابق لسجل الكلية؛ يمكنك إرسال الطلب لمراجعة رئيس القسم."
                            } else {
                                "تعذر المطابقة التلقائية بالبريد الجامعي؛ أدخل رمز التفعيل الصادر من القسم أو أرسل طلب مراجعة يدوية."
                            }
                        )
                    )
                }
                throw e
            }

            if (!rosterSnap.exists()) {
                return Result.success(
                    RosterClaimOutcome.PendingManualReview(
                        reasonAr = "لم يُعثر على الرقم الجامعي في كشف القسم المستورد بعد؛ سيتم تسجيل طلبك للمراجعة اليدوية."
                    )
                )
            }

            val entry = rosterSnap.toObject(StudentRosterDto::class.java)?.toDomain()
                ?: return Result.success(
                    RosterClaimOutcome.PendingManualReview("تعذر قراءة سجل الطالب من الكشف.")
                )

            if (!entry.active) {
                return Result.success(
                    RosterClaimOutcome.ConflictBlocked("سجل الطالب مجمد أو غير نشط في كشف القسم.")
                )
            }
            if (entry.boundUid.isNotBlank() && entry.boundUid != uid) {
                return Result.success(
                    RosterClaimOutcome.ConflictBlocked("هذا الرقم الجامعي مرتبط مسبقًا بحساب آخر؛ تواصل مع رئيس القسم.")
                )
            }

            val resolvedName = displayName.trim().ifBlank { entry.fullName }.ifBlank { session.displayName }
            val batch = db.batch()
            if (entry.boundUid != uid) {
                batch.update(
                    rosterRef,
                    mapOf(
                        "boundUid" to uid,
                        "verificationMethod" to StudentVerificationMethod.EMAIL_MATCH.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            applyUserBindWrite(
                batch = batch,
                userExists = existingUserSnap.exists(),
                uid = uid,
                displayName = resolvedName,
                studentNumber = entry.studentNumber,
                collegeId = entry.collegeId,
                departmentId = entry.departmentId,
                majorId = entry.majorId,
                groupId = entry.groupId,
                academicYear = entry.academicYear,
                notificationsEnabled = existingProfile?.notificationsEnabled ?: true
            )
            batch.commit().await()

            if (session.email.isNotBlank()) {
                userRef.collection("private").document("contact").set(
                    mapOf("email" to session.email, "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(
                RosterClaimOutcome.BoundSuccess(
                    entry.copy(boundUid = uid, verificationMethod = StudentVerificationMethod.EMAIL_MATCH),
                    StudentVerificationMethod.EMAIL_MATCH
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "student_roster/$cleanNo")
            Result.failure(e)
        }
    }

    private fun applyUserBindWrite(
        batch: WriteBatch,
        userExists: Boolean,
        uid: String,
        displayName: String,
        studentNumber: String,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        notificationsEnabled: Boolean
    ) {
        val userRef = db.collection("users").document(uid)
        if (!userExists) {
            batch.set(
                userRef,
                mapOf(
                    "uid" to uid,
                    "displayName" to displayName,
                    "studentNumber" to studentNumber,
                    "role" to UserRole.STUDENT.name,
                    "verificationStatus" to VerificationStatus.APPROVED.name,
                    "collegeId" to collegeId,
                    "departmentId" to departmentId,
                    "majorId" to majorId,
                    "groupId" to groupId,
                    "academicYear" to academicYear.name,
                    "assignedDepartmentIds" to emptyList<String>(),
                    "canManageDepartmentHeads" to false,
                    "rosterBound" to true,
                    "notificationsEnabled" to notificationsEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        } else {
            batch.update(
                userRef,
                mapOf(
                    "displayName" to displayName,
                    "studentNumber" to studentNumber,
                    "collegeId" to collegeId,
                    "departmentId" to departmentId,
                    "majorId" to majorId,
                    "groupId" to groupId,
                    "academicYear" to academicYear.name,
                    "verificationStatus" to VerificationStatus.APPROVED.name,
                    "rosterBound" to true,
                    "notificationsEnabled" to notificationsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }
    }

    override suspend fun commitStudentRosterBatch(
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
    ): Result<BatchCommitOutcome> = try {
        val uid = requireUserId()
        check(uid == actorUid)
        var savedCount = 0
        var chunkFailedCount = 0
        val failedDetails = mutableListOf<String>()

        entriesToUpsert.chunked(150).forEachIndexed { idx, chunk ->
            try {
                val batch = db.batch()
                chunk.forEach { entry ->
                    val rosterRef = db.collection("student_roster").document(entry.studentNumber)
                    batch.set(rosterRef, StudentRosterDto.toMap(entry, batchId))

                    val plainCode = plainActivationCodesByStudentNumber[entry.studentNumber]
                    if (!plainCode.isNullOrBlank()) {
                        val ticketHash = ImportSecurityHasher.buildActivationTicketKey(entry.studentNumber, plainCode)
                        val ticketRef = db.collection("student_activation_index").document(ticketHash)
                        batch.set(
                            ticketRef,
                            mapOf(
                                "studentNumber" to entry.studentNumber,
                                "collegeId" to entry.collegeId,
                                "departmentId" to entry.departmentId,
                                "majorId" to entry.majorId,
                                "groupId" to entry.groupId,
                                "academicYear" to entry.academicYear.name,
                                "used" to false,
                                "boundUid" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
                savedCount += chunk.size
            } catch (e: CancellationException) {
                throw e
            } catch (chunkErr: Exception) {
                chunkFailedCount += chunk.size
                failedDetails.add("الحزمة ${idx + 1}: ${chunkErr.localizedMessage ?: "فشل الحفظ"}")
            }
        }

        val totalFailed = preFailedCount + chunkFailedCount
        val summary = if (failedDetails.isEmpty()) {
            "تم استيراد $savedCount سجل بنجاح (تخطي $skippedCount سجل مطابق)."
        } else {
            failedDetails.joinToString(" | ").take(580)
        }

        db.collection("import_batches").document(batchId).set(
            mapOf(
                "importType" to "STUDENT_ROSTER",
                "departmentId" to departmentId,
                "fileName" to fileName.take(180),
                "totalRows" to totalRows.toLong(),
                "createdCount" to savedCount.toLong(),
                "updatedCount" to 0L,
                "skippedCount" to skippedCount.toLong(),
                "failedCount" to totalFailed.toLong(),
                "partialFailureSummary" to summary.take(600),
                "uploadedByUid" to uid,
                "uploadedByName" to actorName.take(100),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        Result.success(
            BatchCommitOutcome(
                batchId = batchId,
                createdCount = savedCount,
                updatedCount = 0,
                skippedCount = skippedCount,
                failedCount = totalFailed,
                failedDetails = failedDetails
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "student_roster")
        Result.failure(e)
    }

    override suspend fun recordScheduleImportBatch(record: ImportBatchRecord): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == record.uploadedByUid)
        val batchRef = if (record.id.isBlank()) {
            db.collection("import_batches").document()
        } else {
            db.collection("import_batches").document(record.id)
        }
        batchRef.set(
            mapOf(
                "importType" to "COURSE_SCHEDULE",
                "departmentId" to record.departmentId,
                "fileName" to record.fileName.take(180),
                "totalRows" to record.totalRows.toLong(),
                "createdCount" to record.createdCount.toLong(),
                "updatedCount" to record.updatedCount.toLong(),
                "skippedCount" to record.skippedCount.toLong(),
                "failedCount" to record.failedCount.toLong(),
                "partialFailureSummary" to record.partialFailureSummary.take(600),
                "uploadedByUid" to uid,
                "uploadedByName" to record.uploadedByName.take(100),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "import_batches")
        Result.failure(e)
    }

    override suspend fun submitAffiliationChangeRequest(request: AffiliationChangeRequest): Result<String> = try {
        val uid = requireUserId()
        check(uid == request.uid)
        val ref = if (request.id.isBlank()) {
            db.collection("affiliation_change_requests").document()
        } else {
            db.collection("affiliation_change_requests").document(request.id)
        }
        ref.set(
            mapOf(
                "uid" to uid,
                "studentName" to request.studentName.take(100),
                "currentStudentNumber" to request.currentStudentNumber.take(30),
                "currentDepartmentId" to request.currentDepartmentId,
                "requestedStudentNumber" to request.requestedStudentNumber.take(30),
                "requestedCollegeId" to request.requestedCollegeId,
                "requestedDepartmentId" to request.requestedDepartmentId,
                "requestedMajorId" to request.requestedMajorId,
                "requestedGroupId" to request.requestedGroupId,
                "requestedAcademicYear" to request.requestedAcademicYear.name,
                "reason" to request.reason.take(500),
                "status" to AffiliationRequestStatus.PENDING.name,
                "reviewedByUid" to "",
                "reviewNote" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "affiliation_change_requests")
        Result.failure(e)
    }

    override suspend fun reviewAffiliationChangeRequest(
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewerUid: String,
        reviewNote: String
    ): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == reviewerUid)
        require(decision in listOf(AffiliationRequestStatus.APPROVED, AffiliationRequestStatus.REJECTED))
        val batch = db.batch()
        val reqRef = db.collection("affiliation_change_requests").document(request.id)
        batch.update(
            reqRef,
            mapOf(
                "status" to decision.name,
                "reviewedByUid" to uid,
                "reviewNote" to reviewNote.take(400),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )
        if (decision == AffiliationRequestStatus.APPROVED) {
            val userRef = db.collection("users").document(request.uid)
            val updates = mutableMapOf<String, Any>(
                "verificationStatus" to VerificationStatus.APPROVED.name,
                "studentNumber" to request.requestedStudentNumber,
                "majorId" to request.requestedMajorId,
                "groupId" to request.requestedGroupId,
                "academicYear" to request.requestedAcademicYear.name,
                "rosterBound" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (request.requestedDepartmentId != request.currentDepartmentId) {
                updates["collegeId"] = request.requestedCollegeId
                updates["departmentId"] = request.requestedDepartmentId
            }
            batch.update(userRef, updates)
        }
        batch.commit().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "affiliation_change_requests/${request.id}")
        Result.failure(e)
    }
}
