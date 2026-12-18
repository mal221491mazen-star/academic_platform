package com.example.features.schedule.model

import com.example.core.audit.AuditModel
import com.example.core.catalog.CatalogModel
import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.BatchCommitOutcome
import com.example.core.model.ImportBatchRecord
import com.example.core.model.NotificationDispatchLog
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.SchedulePublishCommitResult
import com.example.core.model.StudentRosterEntry
import com.example.core.model.UserProfile
import com.example.core.model.WeekdayArabic
import com.example.core.notifications.NotificationDispatcher
import com.example.core.roster.RosterModel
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

data class ScheduleImportUiState(
    val isParsing: Boolean = false,
    val isCommitting: Boolean = false,
    val analysis: ScheduleImportAnalysis? = null,
    val estimatedAudienceCount: Int = 0,
    val parseError: String? = null,
    val commitResult: SchedulePublishCommitResult? = null
)

/**
 * Pure Kotlin validation, authorization, and notification copy rules for makeup lectures
 * and temporary schedule exceptions. Reusable across runtime and JVM unit tests.
 */
object ScheduleExceptionPolicy {
    private val DATE_LABEL_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")
    private val ONLINE_URL_REGEX = Regex("^https?://.{4,490}$", RegexOption.IGNORE_CASE)

    fun parseMinutes(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        if (h !in 0..23 || m !in 0..59) return null
        return h * 60 + m
    }

    fun validateAndBuildEntry(
        actor: UserProfile,
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear,
        linkedScheduleId: String = "",
        courseCode: String,
        courseName: String,
        instructorName: String,
        changeType: ScheduleChangeType,
        status: ScheduleChangeStatus = ScheduleChangeStatus.PUBLISHED,
        deliveryMode: ScheduleDeliveryMode = ScheduleDeliveryMode.IN_PERSON,
        onlineMeetingUrl: String = "",
        makeupRelation: MakeupRelationType = MakeupRelationType.ADDITIONAL,
        eventDateMillis: Long,
        eventDateLabel: String,
        dayOfWeek: WeekdayArabic,
        originalTimeRange: String = "",
        originalRoom: String = "",
        newStartTime: String = "",
        newEndTime: String = "",
        newRoom: String = "",
        sessionType: SessionType = SessionType.LECTURE,
        reason: String = "",
        requireReasonByPolicy: Boolean = false,
        notifyAudience: Boolean = true
    ): Result<ScheduleException> {
        val cleanCourseCode = courseCode.trim().uppercase()
        if (!actor.canManageCourse(departmentId, cleanCourseCode)) {
            return Result.failure(
                IllegalAccessException(
                    if (actor.isFacultyMember) {
                        "يمكن لعضو هيئة التدريس تسجيل المحاضرات التعويضية والتغييرات للمقررات المسندة إليه فقط (${actor.assignedCourseCodes.joinToString("، ")})."
                    } else {
                        "ليست لديك صلاحية إدارة المحاضرات التعويضية والتغييرات المؤقتة لهذا القسم."
                    }
                )
            )
        }

        val cleanCourseName = courseName.trim()
        val cleanDateLabel = eventDateLabel.trim()
        val cleanReason = reason.trim()
        val cleanStart = newStartTime.trim()
        val cleanEnd = newEndTime.trim()
        val cleanUrl = onlineMeetingUrl.trim()
        val cleanRoom = if (deliveryMode == ScheduleDeliveryMode.ONLINE) {
            newRoom.trim().ifBlank { "عن بُعد" }
        } else {
            newRoom.trim()
        }
        val cleanInstructor = instructorName.trim()
        val cleanGroupId = groupId.trim()

        if (departmentId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار القسم الأكاديمي."))
        }
        if (cleanCourseCode.isBlank() || cleanCourseCode.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رمز المقرر بشكل صحيح (بحد أقصى 30 حرفًا)."))
        }
        if (cleanCourseName.length < 2 || cleanCourseName.length > 150) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم المقرر الدراسي (حرفان على الأقل)."))
        }
        if (cleanInstructor.length < 2 || cleanInstructor.length > 120) {
            return Result.failure(IllegalArgumentException("يرجى إدخال اسم المدرّس (حرفان على الأقل)."))
        }
        if (eventDateMillis <= 0L || !DATE_LABEL_REGEX.matches(cleanDateLabel)) {
            return Result.failure(IllegalArgumentException("يرجى تحديد تاريخ صالح للحدث الأكاديمي."))
        }
        if (cleanReason.length > 500) {
            return Result.failure(IllegalArgumentException("سبب التغيير يجب ألا يتجاوز 500 حرف."))
        }
        if (requireReasonByPolicy && cleanReason.length < 5) {
            return Result.failure(IllegalArgumentException("سياسة القسم تُلزم بكتابة سبب التغيير (5 أحرف على الأقل)."))
        }

        val requiresTime = changeType == ScheduleChangeType.MAKEUP_LECTURE ||
            changeType == ScheduleChangeType.TIME_CHANGE
        val requiresLocation = changeType == ScheduleChangeType.MAKEUP_LECTURE ||
            changeType == ScheduleChangeType.ROOM_CHANGE

        if (requiresTime) {
            val startMin = parseMinutes(cleanStart)
            val endMin = parseMinutes(cleanEnd)
            if (startMin == null || endMin == null || endMin <= startMin) {
                return Result.failure(IllegalArgumentException("يرجى إدخال وقت البداية والنهاية بصيغة صحيحة (مثلاً 08:30 إلى 10:00)."))
            }
        } else if (cleanStart.isNotBlank() && cleanEnd.isNotBlank()) {
            val startMin = parseMinutes(cleanStart)
            val endMin = parseMinutes(cleanEnd)
            if (startMin == null || endMin == null || endMin <= startMin) {
                return Result.failure(IllegalArgumentException("وقت النهاية يجب أن يكون بعد وقت البداية."))
            }
        }

        if (requiresLocation && deliveryMode == ScheduleDeliveryMode.IN_PERSON && (cleanRoom.isBlank() || cleanRoom.length > 80)) {
            return Result.failure(IllegalArgumentException("يرجى تحديد القاعة أو المعمل البديل."))
        }
        if (requiresLocation && deliveryMode == ScheduleDeliveryMode.ONLINE) {
            if (!ONLINE_URL_REGEX.matches(cleanUrl)) {
                return Result.failure(IllegalArgumentException("يرجى إدخال رابط محاضرة صحيح يبدأ بـ https:// أو http://."))
            }
        } else if (cleanUrl.isNotBlank() && !ONLINE_URL_REGEX.matches(cleanUrl)) {
            return Result.failure(IllegalArgumentException("رابط المحاضرة عن بُعد يجب أن يبدأ بـ https:// أو http://."))
        }

        val audienceKey = AcademicPost.buildAudienceKey(departmentId, majorId, academicYear, cleanGroupId)
        return Result.success(
            ScheduleException(
                id = existingId.orEmpty(),
                collegeId = collegeId.ifBlank { "col_eng" },
                departmentId = departmentId,
                majorId = majorId,
                groupId = cleanGroupId,
                academicYear = academicYear,
                audienceKey = audienceKey,
                linkedScheduleId = linkedScheduleId.trim(),
                courseCode = cleanCourseCode,
                courseName = cleanCourseName,
                instructorName = cleanInstructor,
                changeType = changeType,
                status = status,
                deliveryMode = deliveryMode,
                onlineMeetingUrl = if (deliveryMode == ScheduleDeliveryMode.ONLINE) cleanUrl else "",
                makeupRelation = makeupRelation,
                eventDateMillis = eventDateMillis,
                eventDateLabel = cleanDateLabel,
                dayOfWeek = dayOfWeek,
                originalTimeRange = originalTimeRange.trim().take(60),
                originalRoom = originalRoom.trim().take(80),
                newStartTime = cleanStart.take(20),
                newEndTime = cleanEnd.take(20),
                newRoom = cleanRoom.take(80),
                sessionType = sessionType,
                reason = cleanReason,
                notifyAudience = notifyAudience,
                createdByUid = actor.uid,
                createdByName = actor.displayName,
                updatedByUid = actor.uid,
                updatedAtMillis = System.currentTimeMillis()
            )
        )
    }

    fun buildNotificationTitle(
        changeType: ScheduleChangeType,
        courseName: String,
        isNew: Boolean
    ): String {
        val prefix = if (isNew) changeType.arabicLabel else "تحديث ${changeType.arabicLabel}"
        return "$prefix: $courseName"
    }

    fun buildNotificationBody(
        changeType: ScheduleChangeType,
        courseCode: String,
        dayLabel: String,
        dateLabel: String,
        startTime: String,
        endTime: String,
        room: String,
        deliveryMode: ScheduleDeliveryMode,
        makeupRelation: MakeupRelationType,
        reason: String
    ): String {
        val details = buildList {
            add("$courseCode • $dayLabel ($dateLabel)")
            if (changeType == ScheduleChangeType.MAKEUP_LECTURE) {
                add(makeupRelation.arabicLabel)
            }
            if (changeType != ScheduleChangeType.CANCELLATION && startTime.isNotBlank() && endTime.isNotBlank()) {
                add("الوقت: $startTime - $endTime")
            }
            if (changeType != ScheduleChangeType.CANCELLATION) {
                if (deliveryMode == ScheduleDeliveryMode.ONLINE) {
                    add("عن بُعد (رابط المحاضرة مرفق)")
                } else if (room.isNotBlank()) {
                    add("القاعة: $room")
                }
            }
            if (reason.isNotBlank()) {
                add(reason)
            }
        }
        return details.joinToString(" • ")
    }
}

interface ScheduleModel {
    fun observeStudentSchedule(profile: UserProfile): Flow<List<CourseScheduleEntry>>
    fun observeDepartmentSchedule(departmentId: String, includeInactive: Boolean = false): Flow<List<CourseScheduleEntry>>
    fun observeAllSchedules(): Flow<List<CourseScheduleEntry>>

    fun observeStudentScheduleExceptions(profile: UserProfile): Flow<List<ScheduleException>>
    fun observeDepartmentScheduleExceptions(departmentId: String, includeClosed: Boolean = true): Flow<List<ScheduleException>>
    fun observeAllScheduleExceptions(): Flow<List<ScheduleException>>

    suspend fun saveScheduleEntryWithPolicy(
        actor: UserProfile,
        entry: CourseScheduleEntry,
        isNew: Boolean
    ): Result<String>

    suspend fun deleteScheduleEntryWithPolicy(
        actor: UserProfile,
        entry: CourseScheduleEntry
    ): Result<Unit>

    suspend fun saveScheduleExceptionWithPolicy(
        actor: UserProfile,
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear,
        linkedScheduleId: String = "",
        courseCode: String,
        courseName: String,
        instructorName: String,
        changeType: ScheduleChangeType,
        status: ScheduleChangeStatus = ScheduleChangeStatus.PUBLISHED,
        deliveryMode: ScheduleDeliveryMode = ScheduleDeliveryMode.IN_PERSON,
        onlineMeetingUrl: String = "",
        makeupRelation: MakeupRelationType = MakeupRelationType.ADDITIONAL,
        eventDateMillis: Long,
        eventDateLabel: String,
        dayOfWeek: WeekdayArabic,
        originalTimeRange: String = "",
        originalRoom: String = "",
        newStartTime: String = "",
        newEndTime: String = "",
        newRoom: String = "",
        sessionType: SessionType = SessionType.LECTURE,
        reason: String = "",
        requireReasonByPolicy: Boolean = false,
        notifyAudience: Boolean = true
    ): Result<String>

    suspend fun updateScheduleExceptionStatusWithPolicy(
        actor: UserProfile,
        exception: ScheduleException,
        newStatus: ScheduleChangeStatus,
        notifyAudience: Boolean = false
    ): Result<Unit>

    suspend fun commitScheduleImportWithNotification(
        actor: UserProfile,
        authorizedDepartmentId: String,
        collegeId: String,
        preview: ScheduleImportAnalysis,
        sendNotification: Boolean,
        customNotificationTitle: String,
        customNotificationBody: String,
        approvedDepartmentUsers: List<UserProfile>,
        departmentRoster: List<StudentRosterEntry>
    ): Result<SchedulePublishCommitResult>

    suspend fun updateDepartmentReasonPolicy(
        actor: UserProfile,
        departmentId: String,
        requireReason: Boolean
    ): Result<Unit>

    suspend fun seedInitialScheduleIfEmpty(
        creatorUid: String,
        departmentId: String? = null
    ): Result<Unit>
}

class FirestoreScheduleModel(
    private val db: FirebaseFirestore,
    private val auditModel: AuditModel,
    private val notificationDispatcher: NotificationDispatcher,
    private val rosterModel: RosterModel,
    private val catalogModel: CatalogModel,
    private val publishScheduleAnnouncement: suspend (actor: UserProfile, post: AcademicPost) -> Result<String>,
    private val auth: FirebaseAuth = Firebase.auth
) : ScheduleModel {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeStudentSchedule(profile: UserProfile): Flow<List<CourseScheduleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || !profile.isApproved || profile.departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val base = db.collection("course_schedules")
            .whereEqualTo("departmentId", profile.departmentId)
            .whereEqualTo("active", true)
        val query = if (profile.groupId.isNotBlank()) {
            base.whereIn("groupId", listOf("", profile.groupId))
        } else {
            base.whereEqualTo("groupId", "")
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CourseScheduleDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "course_schedules")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeDepartmentSchedule(
        departmentId: String,
        includeInactive: Boolean
    ): Flow<List<CourseScheduleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (includeInactive) {
            db.collection("course_schedules").whereEqualTo("departmentId", departmentId)
        } else {
            db.collection("course_schedules")
                .whereEqualTo("departmentId", departmentId)
                .whereEqualTo("active", true)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CourseScheduleDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "course_schedules")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllSchedules(): Flow<List<CourseScheduleEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("course_schedules")
                .whereEqualTo("active", true)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CourseScheduleDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "course_schedules")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeStudentScheduleExceptions(profile: UserProfile): Flow<List<ScheduleException>> = flow {
        val uid = auth.currentUser?.uid
        val keys = profile.studentAudienceKeys().take(10)
        if (uid.isNullOrBlank() || !profile.isApproved || profile.departmentId.isBlank() || keys.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val query = db.collection("schedule_exceptions")
            .whereEqualTo("departmentId", profile.departmentId)
            .whereEqualTo("status", ScheduleChangeStatus.PUBLISHED.name)
            .whereIn("audienceKey", keys)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleExceptionDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(compareBy({ it.eventDateMillis }, { it.newStartTime }, { it.courseCode }))
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "schedule_exceptions")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeDepartmentScheduleExceptions(
        departmentId: String,
        includeClosed: Boolean
    ): Flow<List<ScheduleException>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val base = db.collection("schedule_exceptions").whereEqualTo("departmentId", departmentId)
        val query = if (includeClosed) base else base.whereEqualTo("status", ScheduleChangeStatus.PUBLISHED.name)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleExceptionDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(
                            compareBy<ScheduleException> { statusRank(it.status) }
                                .thenBy { it.eventDateMillis }
                                .thenByDescending { it.updatedAtMillis }
                        )
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "schedule_exceptions")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllScheduleExceptions(): Flow<List<ScheduleException>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("schedule_exceptions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ScheduleExceptionDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedWith(
                            compareBy<ScheduleException> { statusRank(it.status) }
                                .thenBy { it.eventDateMillis }
                                .thenByDescending { it.updatedAtMillis }
                        )
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "schedule_exceptions")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun saveScheduleEntryWithPolicy(
        actor: UserProfile,
        entry: CourseScheduleEntry,
        isNew: Boolean
    ): Result<String> {
        if (!actor.canManageDepartmentContentIn(entry.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية إدارة جدول محاضرات هذا القسم."))
        }
        if (entry.courseCode.trim().isBlank() || entry.courseName.trim().length < 2) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رمز واسم المقرر الدراسي."))
        }
        val startMin = ScheduleExceptionPolicy.parseMinutes(entry.startTime)
        val endMin = ScheduleExceptionPolicy.parseMinutes(entry.endTime)
        if (startMin == null || endMin == null || endMin <= startMin) {
            return Result.failure(IllegalArgumentException("يرجى إدخال وقت البداية والنهاية بصيغة صحيحة (مثلاً 08:30 إلى 10:00)."))
        }
        if (entry.room.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى إدخال القاعة أو المختبر."))
        }
        var docPath = "course_schedules"
        return try {
            val uid = requireUserId()
            val prepared = entry.copy(
                courseCode = entry.courseCode.trim().uppercase(),
                courseName = entry.courseName.trim(),
                instructorName = entry.instructorName.trim(),
                room = entry.room.trim(),
                notes = entry.notes.trim(),
                createdByUid = if (isNew) uid else entry.createdByUid.ifBlank { uid },
                updatedByUid = uid
            )
            val docRef = if (isNew || prepared.id.isBlank()) {
                db.collection("course_schedules").document()
            } else {
                db.collection("course_schedules").document(prepared.id)
            }
            docPath = docRef.path
            if (isNew || prepared.id.isBlank()) {
                docRef.set(CourseScheduleDto.toCreateMap(prepared)).await()
            } else {
                docRef.update(CourseScheduleDto.toUpdateMap(prepared)).await()
            }
            auditModel.recordLog(
                action = if (isNew) "SCHEDULE_CREATED" else "SCHEDULE_UPDATED",
                actorUid = uid,
                actorName = actor.displayName,
                departmentId = prepared.departmentId,
                targetType = "SCHEDULE",
                targetId = docRef.id,
                summary = "${if (isNew) "إضافة" else "تحديث"} حصة ${prepared.courseName} (${prepared.courseCode}) - ${prepared.dayOfWeek.arabicLabel}",
                scope = prepared.departmentId
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteScheduleEntryWithPolicy(
        actor: UserProfile,
        entry: CourseScheduleEntry
    ): Result<Unit> {
        if (!actor.canManageDepartmentContentIn(entry.departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية أرشفة حصة من هذا القسم."))
        }
        val docPath = "course_schedules/${entry.id}"
        return try {
            val uid = requireUserId()
            require(entry.id.isNotBlank())
            db.collection("course_schedules").document(entry.id).update(
                mapOf(
                    "active" to false,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            auditModel.recordLog(
                action = "SCHEDULE_ARCHIVED",
                actorUid = uid,
                actorName = actor.displayName,
                departmentId = entry.departmentId,
                targetType = "SCHEDULE",
                targetId = entry.id,
                summary = "أرشفة حصة ${entry.courseName} (${entry.courseCode})",
                scope = entry.departmentId
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun saveScheduleExceptionWithPolicy(
        actor: UserProfile,
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        linkedScheduleId: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        changeType: ScheduleChangeType,
        status: ScheduleChangeStatus,
        deliveryMode: ScheduleDeliveryMode,
        onlineMeetingUrl: String,
        makeupRelation: MakeupRelationType,
        eventDateMillis: Long,
        eventDateLabel: String,
        dayOfWeek: WeekdayArabic,
        originalTimeRange: String,
        originalRoom: String,
        newStartTime: String,
        newEndTime: String,
        newRoom: String,
        sessionType: SessionType,
        reason: String,
        requireReasonByPolicy: Boolean,
        notifyAudience: Boolean
    ): Result<String> {
        val validated = ScheduleExceptionPolicy.validateAndBuildEntry(
            actor = actor,
            existingId = existingId,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = majorId,
            groupId = groupId,
            academicYear = academicYear,
            linkedScheduleId = linkedScheduleId,
            courseCode = courseCode,
            courseName = courseName,
            instructorName = instructorName,
            changeType = changeType,
            status = status,
            deliveryMode = deliveryMode,
            onlineMeetingUrl = onlineMeetingUrl,
            makeupRelation = makeupRelation,
            eventDateMillis = eventDateMillis,
            eventDateLabel = eventDateLabel,
            dayOfWeek = dayOfWeek,
            originalTimeRange = originalTimeRange,
            originalRoom = originalRoom,
            newStartTime = newStartTime,
            newEndTime = newEndTime,
            newRoom = newRoom,
            sessionType = sessionType,
            reason = reason,
            requireReasonByPolicy = requireReasonByPolicy,
            notifyAudience = notifyAudience
        ).getOrElse { return Result.failure(it) }

        val isNew = existingId.isNullOrBlank()
        var docPath = "schedule_exceptions"
        return try {
            val uid = requireUserId()
            val docRef = if (isNew || validated.id.isBlank()) {
                db.collection("schedule_exceptions").document()
            } else {
                db.collection("schedule_exceptions").document(validated.id)
            }
            docPath = docRef.path
            if (isNew || validated.id.isBlank()) {
                docRef.set(
                    ScheduleExceptionDto.toCreateMap(validated.copy(createdByUid = uid, updatedByUid = uid))
                ).await()
            } else {
                docRef.update(
                    ScheduleExceptionDto.toUpdateMap(validated.copy(updatedByUid = uid))
                ).await()
            }
            val savedId = docRef.id
            val actionLabel = when {
                isNew && status == ScheduleChangeStatus.DRAFT -> "SCHEDULE_EXCEPTION_DRAFT_CREATED"
                isNew -> "SCHEDULE_EXCEPTION_CREATED"
                else -> "SCHEDULE_EXCEPTION_UPDATED"
            }
            auditModel.recordLog(
                action = actionLabel,
                actorUid = uid,
                actorName = actor.displayName,
                departmentId = validated.departmentId,
                targetType = "SCHEDULE_EXCEPTION",
                targetId = savedId,
                summary = "${if (isNew) "تسجيل" else "تحديث"} ${changeType.arabicLabel} (${status.arabicLabel}): ${validated.courseName} (${validated.courseCode}) بتاريخ ${validated.eventDateLabel}",
                scope = validated.audienceKey
            )
            if (notifyAudience && status == ScheduleChangeStatus.PUBLISHED) {
                val title = ScheduleExceptionPolicy.buildNotificationTitle(changeType, validated.courseName, isNew)
                val body = ScheduleExceptionPolicy.buildNotificationBody(
                    changeType = changeType,
                    courseCode = validated.courseCode,
                    dayLabel = dayOfWeek.arabicLabel,
                    dateLabel = validated.eventDateLabel,
                    startTime = validated.newStartTime,
                    endTime = validated.newEndTime,
                    room = validated.newRoom,
                    deliveryMode = deliveryMode,
                    makeupRelation = makeupRelation,
                    reason = validated.reason
                )
                notificationDispatcher.createTargetedNotification(
                    postId = savedId,
                    title = title.take(180),
                    body = body.take(400),
                    category = PostCategory.SCHEDULE,
                    departmentId = validated.departmentId,
                    majorId = validated.majorId,
                    groupId = validated.groupId,
                    academicYear = validated.academicYear,
                    createdByUid = uid,
                    scope = AcademicPostScope.DEPARTMENT
                )
            }
            Result.success(savedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isNew) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateScheduleExceptionStatusWithPolicy(
        actor: UserProfile,
        exception: ScheduleException,
        newStatus: ScheduleChangeStatus,
        notifyAudience: Boolean
    ): Result<Unit> {
        if (!actor.canManageCourse(exception.departmentId, exception.courseCode)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تعديل حالة هذا التغيير."))
        }
        val docPath = "schedule_exceptions/${exception.id}"
        return try {
            val uid = requireUserId()
            require(exception.id.isNotBlank())
            db.collection("schedule_exceptions").document(exception.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "updatedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val action = when (newStatus) {
                ScheduleChangeStatus.DRAFT -> "SCHEDULE_EXCEPTION_DRAFTED"
                ScheduleChangeStatus.PUBLISHED -> "SCHEDULE_EXCEPTION_PUBLISHED"
                ScheduleChangeStatus.CANCELLED -> "SCHEDULE_EXCEPTION_CANCELLED"
                ScheduleChangeStatus.COMPLETED -> "SCHEDULE_EXCEPTION_COMPLETED"
            }
            auditModel.recordLog(
                action = action,
                actorUid = uid,
                actorName = actor.displayName,
                departmentId = exception.departmentId,
                targetType = "SCHEDULE_EXCEPTION",
                targetId = exception.id,
                summary = "تغيير حالة ${exception.changeType.arabicLabel} لمقرر ${exception.courseName} إلى ${newStatus.arabicLabel}",
                scope = exception.audienceKey
            )
            if (notifyAudience && (newStatus == ScheduleChangeStatus.PUBLISHED || newStatus == ScheduleChangeStatus.CANCELLED)) {
                val notifTitle = if (newStatus == ScheduleChangeStatus.PUBLISHED) {
                    "${exception.changeType.arabicLabel}: ${exception.courseName}"
                } else {
                    "إلغاء ${exception.changeType.arabicLabel}: ${exception.courseName}"
                }
                val notifBody = if (newStatus == ScheduleChangeStatus.PUBLISHED) {
                    "${exception.courseCode} • ${exception.dayOfWeek.arabicLabel} (${exception.eventDateLabel}) • ${exception.newStartTime.ifBlank { exception.originalTimeRange }} • ${exception.newRoom.ifBlank { exception.originalRoom }}"
                } else {
                    "تم إلغاء ${exception.changeType.arabicLabel} المقرر بتاريخ ${exception.eventDateLabel} (${exception.courseCode})."
                }
                notificationDispatcher.createTargetedNotification(
                    postId = exception.id,
                    title = notifTitle.take(180),
                    body = notifBody.take(400),
                    category = PostCategory.SCHEDULE,
                    departmentId = exception.departmentId,
                    majorId = exception.majorId,
                    groupId = exception.groupId,
                    academicYear = exception.academicYear,
                    createdByUid = uid,
                    scope = AcademicPostScope.DEPARTMENT
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun commitScheduleImportWithNotification(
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
        val saveOutcome = saveScheduleEntriesBatch(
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

        rosterModel.recordScheduleImportBatch(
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

        auditModel.recordLog(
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

        val estimatedCount = AcademicPost.estimateTargetAudienceCount(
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

        val postResult = publishScheduleAnnouncement(
            actor,
            AcademicPost(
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
            )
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

        val notifResult = notificationDispatcher.createTargetedNotification(
            postId = savedPostId,
            title = postTitle.take(180),
            body = postBody.take(400),
            category = PostCategory.SCHEDULE,
            departmentId = authorizedDepartmentId,
            majorId = singleMajorId,
            groupId = singleGroupId,
            academicYear = singleYear,
            createdByUid = actor.uid,
            scope = AcademicPostScope.DEPARTMENT
        )

        return notifResult.fold(
            onSuccess = { notificationId ->
                notificationDispatcher.recordNotificationDispatchLog(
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
                auditModel.recordLog(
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

    override suspend fun updateDepartmentReasonPolicy(
        actor: UserProfile,
        departmentId: String,
        requireReason: Boolean
    ): Result<Unit> {
        if (!actor.canManageDepartment(departmentId)) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تعديل سياسة هذا القسم."))
        }
        val res = catalogModel.updateDepartmentScheduleChangePolicy(departmentId, requireReason)
        res.onSuccess {
            auditModel.recordLog(
                action = "DEPT_REASON_POLICY_UPDATED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = departmentId,
                targetType = "DEPARTMENT",
                targetId = departmentId,
                summary = if (requireReason) "تفعيل إلزامية ذكر سبب تغيير المحاضرة" else "جعل ذكر سبب تغيير المحاضرة اختياريًا",
                scope = departmentId
            )
        }
        return res
    }

    private suspend fun saveScheduleEntriesBatch(
        creates: List<CourseScheduleEntry>,
        updates: List<CourseScheduleEntry>,
        actorUid: String,
        batchId: String
    ): Result<BatchCommitOutcome> = try {
        val uid = requireUserId()
        check(uid == actorUid)
        var createdCount = 0
        var updatedCount = 0
        var failedCount = 0
        val failedDetails = mutableListOf<String>()

        val ops = creates.map { true to it } + updates.map { false to it }
        ops.chunked(350).forEachIndexed { chunkIdx, chunk ->
            try {
                val batch = db.batch()
                chunk.forEach { (isCreate, entry) ->
                    val prepared = entry.copy(
                        importBatchId = batchId,
                        updatedByUid = uid
                    )
                    if (isCreate || prepared.id.isBlank()) {
                        val ref = db.collection("course_schedules").document()
                        batch.set(ref, CourseScheduleDto.toCreateMap(prepared.copy(createdByUid = uid)))
                    } else {
                        val ref = db.collection("course_schedules").document(prepared.id)
                        batch.update(ref, CourseScheduleDto.toUpdateMap(prepared))
                    }
                }
                batch.commit().await()
                createdCount += chunk.count { it.first }
                updatedCount += chunk.count { !it.first }
            } catch (e: CancellationException) {
                throw e
            } catch (chunkErr: Exception) {
                failedCount += chunk.size
                failedDetails.add("الحزمة ${chunkIdx + 1}: ${chunkErr.localizedMessage ?: "فشل الحفظ"}")
            }
        }
        Result.success(
            BatchCommitOutcome(
                batchId = batchId,
                createdCount = createdCount,
                updatedCount = updatedCount,
                skippedCount = 0,
                failedCount = failedCount,
                failedDetails = failedDetails
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "course_schedules")
        Result.failure(e)
    }

    override suspend fun seedInitialScheduleIfEmpty(
        creatorUid: String,
        departmentId: String?
    ): Result<Unit> = try {
        val scopedDept = departmentId?.takeIf { it.isNotBlank() }
        val query = if (scopedDept != null) {
            db.collection("course_schedules").whereEqualTo("departmentId", scopedDept).limit(1)
        } else {
            db.collection("course_schedules").limit(1)
        }
        val existing = query.get().await()
        if (existing.isEmpty) {
            val uid = creatorUid.ifBlank { requireUserId() }
            val candidates = DefaultScheduleSeed.entries(uid).let { all ->
                if (scopedDept != null) all.filter { it.second.departmentId == scopedDept } else all
            }
            if (candidates.isEmpty() && scopedDept != null) {
                return Result.failure(
                    IllegalStateException("لا توجد حصص نموذجية جاهزة لهذا القسم؛ استخدم زر «إضافة مقرر للجدول» لإدخال المقررات.")
                )
            }
            val batch = db.batch()
            candidates.forEach { (id, entry) ->
                batch.set(db.collection("course_schedules").document(id), CourseScheduleDto.toCreateMap(entry))
            }
            batch.commit().await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "course_schedules")
        Result.failure(e)
    }

    private fun statusRank(status: ScheduleChangeStatus): Int = when (status) {
        ScheduleChangeStatus.PUBLISHED -> 0
        ScheduleChangeStatus.DRAFT -> 1
        ScheduleChangeStatus.COMPLETED -> 2
        ScheduleChangeStatus.CANCELLED -> 3
    }
}

object DefaultScheduleSeed {
    fun entries(creatorUid: String): List<Pair<String, CourseScheduleEntry>> = listOf(
        "sched_cs101_sat" to CourseScheduleEntry(
            id = "sched_cs101_sat",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_1,
            dayOfWeek = WeekdayArabic.SATURDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "CS101",
            courseName = "مقدمة في البرمجة المهيكلة",
            instructorName = "د. خالد السالم",
            room = "قاعة 101 - المبنى أ",
            sessionType = SessionType.LECTURE,
            notes = "إحضار الكتاب المقرر للفصل الأول",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_cs102_sun" to CourseScheduleEntry(
            id = "sched_cs102_sun",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_1,
            dayOfWeek = WeekdayArabic.SUNDAY,
            startTime = "10:15",
            endTime = "12:00",
            courseCode = "CS102L",
            courseName = "معمل البرمجة بلغة Kotlin",
            instructorName = "م. ريم العتيبي",
            room = "معمل الحاسوب 2",
            sessionType = SessionType.LAB,
            notes = "تطبيق عملي أسبوعي",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_cs201_sun" to CourseScheduleEntry(
            id = "sched_cs201_sun",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_se",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.SUNDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "CS201",
            courseName = "هياكل البيانات والخوارزميات",
            instructorName = "د. طارق المنصور",
            room = "قاعة 204 - الهندسة",
            sessionType = SessionType.LECTURE,
            notes = "",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_ai202_mon" to CourseScheduleEntry(
            id = "sched_ai202_mon",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.MONDAY,
            startTime = "09:00",
            endTime = "10:30",
            courseCode = "AI202",
            courseName = "مبادئ الذكاء الاصطناعي",
            instructorName = "د. سارة الحربي",
            room = "مدرج الخوارزمي",
            sessionType = SessionType.LECTURE,
            notes = "مراجعة نماذج البحث الذكي",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_ai202_lab_tue" to CourseScheduleEntry(
            id = "sched_ai202_lab_tue",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.TUESDAY,
            startTime = "11:00",
            endTime = "12:30",
            courseCode = "AI202L",
            courseName = "تطبيقات تعلم الآلة العملي",
            instructorName = "م. فيصل الدوسري",
            room = "معمل الذكاء الاصطناعي",
            sessionType = SessionType.LAB,
            notes = "",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_se305_wed" to CourseScheduleEntry(
            id = "sched_se305_wed",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_se",
            academicYear = AcademicYear.YEAR_3,
            dayOfWeek = WeekdayArabic.WEDNESDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "SE305",
            courseName = "معمارية البرمجيات وجودتها",
            instructorName = "د. عمر الشريف",
            room = "قاعة 305",
            sessionType = SessionType.LECTURE,
            notes = "مناقشة مشاريع MVC والمعمارية النظيفة",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_cs410_thu" to CourseScheduleEntry(
            id = "sched_cs410_thu",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.YEAR_4,
            dayOfWeek = WeekdayArabic.THURSDAY,
            startTime = "10:30",
            endTime = "12:00",
            courseCode = "CS410",
            courseName = "ندوة مشاريع التخرج",
            instructorName = "لجنة الإشراف الأكاديمي",
            room = "قاعة الاجتماعات الكبرى",
            sessionType = SessionType.TUTORIAL,
            notes = "عرض التقدم الأسبوعي للفرق",
            active = true,
            createdByUid = creatorUid
        ),
        "sched_is201_mon" to CourseScheduleEntry(
            id = "sched_is201_mon",
            collegeId = "col_eng",
            departmentId = "dept_is",
            majorId = "major_bis",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.MONDAY,
            startTime = "10:00",
            endTime = "11:30",
            courseCode = "IS201",
            courseName = "نظم إدارة قواعد البيانات",
            instructorName = "د. نورة القحطاني",
            room = "قاعة 112",
            sessionType = SessionType.LECTURE,
            notes = "",
            active = true,
            createdByUid = creatorUid
        )
    )
}
