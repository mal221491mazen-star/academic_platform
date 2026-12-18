package com.example.features.schedule.controller

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.WeekdayArabic
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.core.spreadsheet.SpreadsheetParser
import com.example.core.spreadsheet.SpreadsheetUriReader
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.schedule.model.MakeupRelationType
import com.example.features.schedule.model.ScheduleChangeStatus
import com.example.features.schedule.model.ScheduleChangeType
import com.example.features.schedule.model.ScheduleDeliveryMode
import com.example.features.schedule.model.ScheduleException
import com.example.features.schedule.model.ScheduleImportAnalyzer
import com.example.features.schedule.model.ScheduleImportUiState
import com.example.features.schedule.model.ScheduleModel
import com.example.features.schedule.model.SessionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalCoroutinesApi::class)
class ScheduleController(
    private val profileFlow: StateFlow<UserProfile>,
    private val selectedDeptIdFlow: StateFlow<String>,
    private val departmentsFlow: StateFlow<List<Department>>,
    private val majorsFlow: StateFlow<List<Major>>,
    private val studyGroupsFlow: StateFlow<List<StudyGroup>>,
    private val approvedUsersProvider: () -> List<UserProfile>,
    private val departmentRosterProvider: () -> List<StudentRosterEntry>,
    private val scheduleModel: ScheduleModel,
    private val onFeedback: (String) -> Unit
) : MvcController() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _scheduleImportUiState = MutableStateFlow(ScheduleImportUiState())
    val scheduleImportUiState: StateFlow<ScheduleImportUiState> = _scheduleImportUiState.asStateFlow()

    private fun resolveActiveManagementDepartmentId(current: UserProfile): String = when {
        current.isSystemAdmin -> selectedDeptIdFlow.value.ifBlank {
            current.departmentId.ifBlank { departmentsFlow.value.firstOrNull()?.id.orEmpty() }
        }
        current.isDepartmentHead || current.isDean || current.isFacultyMember -> selectedDeptIdFlow.value
            .takeIf { it in current.assignedDepartmentIds }
            ?: current.assignedDepartmentIds.firstOrNull().orEmpty()
        else -> current.departmentId
    }

    private fun resolveStaffScopedDeptId(current: UserProfile, mgmtDeptId: String): String =
        mgmtDeptId.takeIf { it in current.assignedDepartmentIds }
            ?: current.assignedDepartmentIds.firstOrNull().orEmpty()

    val schedulesState: StateFlow<UiState<List<CourseScheduleEntry>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> scheduleModel.observeAllSchedules()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else scheduleModel.observeDepartmentSchedule(targetDept)
                }
                else -> scheduleModel.observeStudentSchedule(currentProfile)
            }
        }
        .map<List<CourseScheduleEntry>, UiState<List<CourseScheduleEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing schedules", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل الجدول الدراسي."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val scheduleExceptionsState: StateFlow<UiState<List<ScheduleException>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> scheduleModel.observeAllScheduleExceptions()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else scheduleModel.observeDepartmentScheduleExceptions(targetDept, includeClosed = true)
                }
                else -> scheduleModel.observeStudentScheduleExceptions(currentProfile)
            }
        }
        .map<List<ScheduleException>, UiState<List<ScheduleException>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing schedule exceptions", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل المحاضرات التعويضية والتغييرات المؤقتة."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun saveScheduleEntry(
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
        notes: String,
        onSaved: () -> Unit
    ) {
        controllerScope.launch {
            _isBusy.value = true
            val entry = CourseScheduleEntry(
                id = existingId.orEmpty(),
                collegeId = collegeId.ifBlank { "col_eng" },
                departmentId = departmentId,
                majorId = majorId,
                groupId = groupId,
                academicYear = academicYear,
                dayOfWeek = dayOfWeek,
                startTime = startTime.trim(),
                endTime = endTime.trim(),
                courseCode = courseCode,
                courseName = courseName,
                instructorName = instructorName,
                room = room,
                sessionType = sessionType,
                academicTerm = academicTerm.trim().ifBlank { "الفصل الحالي" },
                notes = notes
            )
            val res = scheduleModel.saveScheduleEntryWithPolicy(
                actor = profileFlow.value,
                entry = entry,
                isNew = existingId.isNullOrBlank()
            )
            _isBusy.value = false
            res.onSuccess {
                onFeedback(if (existingId.isNullOrBlank()) "تمت إضافة الحصة للجدول بنجاح" else "تم تحديث بيانات الحصة")
                onSaved()
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر حفظ الحصة الدراسية")
            }
        }
    }

    fun deleteScheduleEntry(entry: CourseScheduleEntry) {
        controllerScope.launch {
            _isBusy.value = true
            val res = scheduleModel.deleteScheduleEntryWithPolicy(profileFlow.value, entry)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تمت أرشفة الحصة من الجدول")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر حذف الحصة")
            }
        }
    }

    fun saveScheduleException(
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
        notifyAudience: Boolean,
        onSaved: () -> Unit
    ) {
        val requireReasonByPolicy = departmentsFlow.value
            .firstOrNull { it.id == departmentId }
            ?.requireScheduleChangeReason ?: false

        controllerScope.launch {
            _isBusy.value = true
            val res = scheduleModel.saveScheduleExceptionWithPolicy(
                actor = profileFlow.value,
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
            )
            _isBusy.value = false
            res.onSuccess {
                onFeedback(
                    when {
                        status == ScheduleChangeStatus.DRAFT -> "تم حفظ المحاضرة التعويضية كمسودة بنجاح"
                        existingId.isNullOrBlank() && notifyAudience && status == ScheduleChangeStatus.PUBLISHED ->
                            "تم نشر المحاضرة التعويضية وإرسال تنبيه للطلاب"
                        existingId.isNullOrBlank() -> "تم حفظ ${changeType.arabicLabel} بنجاح"
                        else -> "تم تحديث ${changeType.arabicLabel} بنجاح"
                    }
                )
                onSaved()
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر حفظ المحاضرة التعويضية")
            }
        }
    }

    fun updateScheduleExceptionStatus(
        exception: ScheduleException,
        newStatus: ScheduleChangeStatus,
        notifyAudience: Boolean = false
    ) {
        controllerScope.launch {
            _isBusy.value = true
            val res = scheduleModel.updateScheduleExceptionStatusWithPolicy(
                actor = profileFlow.value,
                exception = exception,
                newStatus = newStatus,
                notifyAudience = notifyAudience
            )
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تم تغيير حالة ${exception.changeType.arabicLabel} إلى «${newStatus.arabicLabel}»")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث حالة المحاضرة التعويضية")
            }
        }
    }

    fun toggleDepartmentChangeReasonPolicy(departmentId: String, requireReason: Boolean) {
        controllerScope.launch {
            _isBusy.value = true
            val res = scheduleModel.updateDepartmentReasonPolicy(profileFlow.value, departmentId, requireReason)
            _isBusy.value = false
            res.onSuccess {
                onFeedback(
                    if (requireReason) "أصبح ذكر سبب التغيير إلزاميًا في القسم"
                    else "أصبح ذكر سبب التغيير اختياريًا في القسم"
                )
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث سياسة القسم")
            }
        }
    }

    fun seedSampleSchedule() {
        val current = profileFlow.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            onFeedback("ليست لديك صلاحية تهيئة جدول هذا القسم.")
            return
        }
        controllerScope.launch {
            _isBusy.value = true
            val res = scheduleModel.seedInitialScheduleIfEmpty(current.uid, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تمت تهيئة الجدول الدراسي النموذجي بنجاح")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تهيئة الجدول")
            }
        }
    }

    fun loadScheduleImportFile(
        context: Context,
        uri: Uri,
        targetDepartmentId: String,
        defaultAcademicTerm: String
    ) {
        controllerScope.launch {
            _scheduleImportUiState.update {
                it.copy(isParsing = true, parseError = null, commitResult = null)
            }
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val parsed = SpreadsheetUriReader.readAndParse(context, uri).getOrThrow()
                    val existing = (schedulesState.value as? UiState.Success)?.data.orEmpty()
                    val analysis = ScheduleImportAnalyzer.analyze(
                        spreadsheet = parsed,
                        actor = profileFlow.value,
                        authorizedDepartmentId = targetDepartmentId,
                        departments = departmentsFlow.value,
                        majors = majorsFlow.value,
                        groups = studyGroupsFlow.value,
                        existingSchedules = existing,
                        defaultAcademicTerm = defaultAcademicTerm
                    )
                    val impacted = analysis.publishableEntries.mapNotNull { it.resolvedEntry }
                    val singleGroup = impacted.map { it.groupId }.distinct().let { if (it.size == 1) it.first() else "" }
                    val singleMajor = impacted.map { it.majorId }.distinct().let { if (it.size == 1) it.first() else "" }
                    val singleYear = impacted.map { it.academicYear }.distinct().let { if (it.size == 1) it.first() else AcademicYear.ALL }
                    val audienceEstimate = AcademicPost.estimateTargetAudienceCount(
                        departmentId = targetDepartmentId,
                        majorId = singleMajor,
                        groupId = singleGroup,
                        academicYear = singleYear,
                        approvedUsers = approvedUsersProvider(),
                        roster = departmentRosterProvider()
                    )
                    analysis to audienceEstimate
                }
            }
            result.onSuccess { (analysis, audienceEstimate) ->
                _scheduleImportUiState.update {
                    it.copy(
                        isParsing = false,
                        analysis = analysis,
                        estimatedAudienceCount = audienceEstimate,
                        parseError = null
                    )
                }
            }.onFailure { err ->
                _scheduleImportUiState.update {
                    it.copy(
                        isParsing = false,
                        analysis = null,
                        estimatedAudienceCount = 0,
                        parseError = err.localizedMessage ?: "تعذر قراءة ملف جدول المحاضرات."
                    )
                }
            }
        }
    }

    fun clearScheduleImportPreview() {
        _scheduleImportUiState.value = ScheduleImportUiState()
    }

    fun commitScheduleImport(
        targetDepartmentId: String,
        sendNotification: Boolean,
        notificationTitle: String,
        notificationBody: String
    ) {
        val analysis = _scheduleImportUiState.value.analysis ?: return
        val collegeId = departmentsFlow.value.firstOrNull { it.id == targetDepartmentId }?.collegeId
            ?: profileFlow.value.collegeId.ifBlank { "col_eng" }
        controllerScope.launch {
            _scheduleImportUiState.update { it.copy(isCommitting = true, parseError = null) }
            val res = scheduleModel.commitScheduleImportWithNotification(
                actor = profileFlow.value,
                authorizedDepartmentId = targetDepartmentId,
                collegeId = collegeId,
                preview = analysis,
                sendNotification = sendNotification,
                customNotificationTitle = notificationTitle,
                customNotificationBody = notificationBody,
                approvedDepartmentUsers = approvedUsersProvider(),
                departmentRoster = departmentRosterProvider()
            )
            res.onSuccess { commitRes ->
                _scheduleImportUiState.update {
                    it.copy(
                        isCommitting = false,
                        commitResult = commitRes,
                        analysis = null
                    )
                }
                val batch = commitRes.batchOutcome
                val baseMsg = "تم حفظ الجدول: مضاف ${batch.createdCount}، محدّث ${batch.updatedCount}"
                val tailMsg = when {
                    !commitRes.dispatchAttempted -> ""
                    commitRes.dispatchSucceeded -> " • تم إرسال الإشعار بنجاح"
                    else -> " • ${commitRes.dispatchErrorMessage ?: "فشل إرسال الإشعار"}"
                }
                onFeedback(baseMsg + tailMsg)
            }.onFailure { err ->
                _scheduleImportUiState.update {
                    it.copy(isCommitting = false, parseError = err.localizedMessage ?: "تعذر اعتماد الجدول")
                }
                onFeedback(err.localizedMessage ?: "تعذر اعتماد الجدول")
            }
        }
    }

    companion object {
        private const val TAG = "ScheduleController"
    }
}
