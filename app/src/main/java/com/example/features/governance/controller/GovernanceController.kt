package com.example.features.governance.controller

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.AffiliationRequestStatus
import com.example.core.model.AuditLogEntry
import com.example.core.model.Department
import com.example.core.model.ImportBatchRecord
import com.example.core.model.Major
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.core.spreadsheet.SpreadsheetParser
import com.example.core.spreadsheet.SpreadsheetUriReader
import com.example.features.governance.model.GovernanceModel
import com.example.features.governance.model.StudentImportUiState
import com.example.features.governance.model.StudentRosterImportAnalyzer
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
class GovernanceController(
    private val profileFlow: StateFlow<UserProfile>,
    private val selectedDeptIdFlow: StateFlow<String>,
    private val departmentsFlow: StateFlow<List<Department>>,
    private val majorsFlow: StateFlow<List<Major>>,
    private val studyGroupsFlow: StateFlow<List<StudyGroup>>,
    private val governanceModel: GovernanceModel,
    private val onFeedback: (String) -> Unit
) : MvcController() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _studentImportUiState = MutableStateFlow(StudentImportUiState())
    val studentImportUiState: StateFlow<StudentImportUiState> = _studentImportUiState.asStateFlow()

    private fun resolveStaffScopedDeptId(current: UserProfile, mgmtDeptId: String): String =
        mgmtDeptId.takeIf { it in current.assignedDepartmentIds }
            ?: current.assignedDepartmentIds.firstOrNull().orEmpty()

    val managedUsersState: StateFlow<UiState<List<UserProfile>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> governanceModel.observeAllUsers()
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else governanceModel.observeDepartmentUsers(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<UserProfile>, UiState<List<UserProfile>>> { users ->
            val sorted = users.sortedWith(
                compareBy<UserProfile> {
                    when (it.verificationStatus) {
                        VerificationStatus.PENDING -> 0
                        VerificationStatus.APPROVED -> 1
                        VerificationStatus.SUSPENDED -> 2
                        VerificationStatus.REJECTED -> 3
                    }
                }.thenBy { it.displayName }
            )
            UiState.Success(sorted)
        }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing managed users", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل قائمة المستخدمين."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val departmentRosterState: StateFlow<UiState<List<StudentRosterEntry>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> governanceModel.observeAllRoster()
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else governanceModel.observeDepartmentRoster(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<StudentRosterEntry>, UiState<List<StudentRosterEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing student roster", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل كشف الطلاب المعتمد."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val affiliationRequestsState: StateFlow<UiState<List<AffiliationChangeRequest>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> governanceModel.observeAffiliationChangeRequests(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else governanceModel.observeAffiliationChangeRequests(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<AffiliationChangeRequest>, UiState<List<AffiliationChangeRequest>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing affiliation requests", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل طلبات تعديل الانتساب."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val importBatchesState: StateFlow<UiState<List<ImportBatchRecord>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> governanceModel.observeImportBatches(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else governanceModel.observeImportBatches(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<ImportBatchRecord>, UiState<List<ImportBatchRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing import batches", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل سجل دفعات الاستيراد."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> governanceModel.observeAuditLogs(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else governanceModel.observeAuditLogs(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<AuditLogEntry>, UiState<List<AuditLogEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing audit logs", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل سجل التدقيق."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun reviewStudent(student: UserProfile, newStatus: VerificationStatus, reason: String = "") {
        controllerScope.launch {
            _isBusy.value = true
            val res = governanceModel.reviewStudentWithPolicy(profileFlow.value, student, newStatus, reason)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تم تحديث حالة ${student.displayName} إلى ${newStatus.arabicLabel}")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث حالة الطالب")
            }
        }
    }

    fun assignRole(
        targetUser: UserProfile,
        role: UserRole,
        status: VerificationStatus,
        deptIds: List<String>,
        canManageDepartmentHeads: Boolean = false,
        assignedCourseCodes: List<String> = emptyList(),
        canApproveStudents: Boolean = false,
        canManageContentAndSchedules: Boolean = false,
        delegationExpiresAtMillis: Long = 0L
    ) {
        controllerScope.launch {
            _isBusy.value = true
            val res = governanceModel.assignRoleWithPolicy(
                actor = profileFlow.value,
                targetUser = targetUser,
                newRole = role,
                newStatus = status,
                assignedDepartmentIds = deptIds,
                canManageDepartmentHeads = canManageDepartmentHeads,
                assignedCourseCodes = assignedCourseCodes,
                canApproveStudents = canApproveStudents,
                canManageContentAndSchedules = canManageContentAndSchedules,
                delegationExpiresAtMillis = delegationExpiresAtMillis
            )
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تم تحديث صلاحية ${targetUser.displayName}")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث الصلاحية")
            }
        }
    }

    fun saveDepartment(collegeId: String, nameAr: String, code: String) {
        controllerScope.launch {
            _isBusy.value = true
            val res = governanceModel.saveDepartment(
                actor = profileFlow.value,
                department = Department(
                    id = "",
                    collegeId = collegeId,
                    nameAr = nameAr.trim(),
                    code = code.trim().uppercase(),
                    active = true,
                    sortOrder = departmentsFlow.value.size + 1
                )
            )
            _isBusy.value = false
            res.onSuccess { onFeedback("تمت إضافة القسم إلى الهيكل الأكاديمي") }
                .onFailure { onFeedback(it.localizedMessage ?: "تعذر إضافة القسم") }
        }
    }

    fun saveMajor(collegeId: String, departmentId: String, nameAr: String) {
        controllerScope.launch {
            _isBusy.value = true
            val res = governanceModel.saveMajor(
                actor = profileFlow.value,
                major = Major(
                    id = "",
                    collegeId = collegeId,
                    departmentId = departmentId,
                    nameAr = nameAr.trim(),
                    active = true,
                    sortOrder = majorsFlow.value.size + 1
                )
            )
            _isBusy.value = false
            res.onSuccess { onFeedback("تمت إضافة التخصص بنجاح") }
                .onFailure { onFeedback(it.localizedMessage ?: "تعذر إضافة التخصص") }
        }
    }

    fun saveStudyGroup(collegeId: String, departmentId: String, majorId: String, nameAr: String, code: String) {
        controllerScope.launch {
            _isBusy.value = true
            val res = governanceModel.saveStudyGroup(
                actor = profileFlow.value,
                studyGroup = StudyGroup(
                    id = "",
                    collegeId = collegeId,
                    departmentId = departmentId,
                    majorId = majorId,
                    nameAr = nameAr.trim(),
                    code = code.trim().uppercase(),
                    active = true,
                    sortOrder = studyGroupsFlow.value.size + 1
                )
            )
            _isBusy.value = false
            res.onSuccess { onFeedback("تمت إضافة المجموعة الدراسية بنجاح") }
                .onFailure { onFeedback(it.localizedMessage ?: "تعذر إضافة المجموعة الدراسية") }
        }
    }

    fun loadStudentImportFile(context: Context, uri: Uri, departmentId: String) {
        controllerScope.launch {
            val current = profileFlow.value
            if (!current.canManageDepartment(departmentId)) {
                _studentImportUiState.update {
                    it.copy(parseError = "ليست لديك صلاحية استيراد كشوف طلاب هذا القسم.")
                }
                return@launch
            }
            _studentImportUiState.update {
                it.copy(isParsing = true, parseError = null, commitResult = null)
            }
            val parsedResult = withContext(Dispatchers.IO) {
                runCatching {
                    SpreadsheetUriReader.readAndParse(context, uri).getOrThrow()
                }
            }
            parsedResult.onSuccess { spreadsheet ->
                val existingRoster = (departmentRosterState.value as? UiState.Success)?.data.orEmpty()
                val analysis = withContext(Dispatchers.Default) {
                    StudentRosterImportAnalyzer.analyze(
                        spreadsheet = spreadsheet,
                        actor = current,
                        authorizedDepartmentId = departmentId,
                        departments = departmentsFlow.value,
                        majors = majorsFlow.value,
                        groups = studyGroupsFlow.value,
                        existingRoster = existingRoster
                    )
                }
                _studentImportUiState.update {
                    it.copy(isParsing = false, analysis = analysis, parseError = null)
                }
            }.onFailure { err ->
                _studentImportUiState.update {
                    it.copy(
                        isParsing = false,
                        analysis = null,
                        parseError = err.localizedMessage ?: "تعذر قراءة ملف الطلاب المختار."
                    )
                }
            }
        }
    }

    fun commitStudentImport(departmentId: String) {
        val analysis = _studentImportUiState.value.analysis ?: return
        controllerScope.launch {
            _studentImportUiState.update { it.copy(isCommitting = true, parseError = null) }
            val result = governanceModel.commitStudentRosterImport(
                actor = profileFlow.value,
                authorizedDepartmentId = departmentId,
                preview = analysis
            )
            result.onSuccess { commitResult ->
                _studentImportUiState.update {
                    it.copy(
                        isCommitting = false,
                        analysis = null,
                        commitResult = commitResult
                    )
                }
                onFeedback("تم اعتماد استيراد ${commitResult.batchOutcome.createdCount} طالبًا بنجاح")
            }.onFailure { err ->
                _studentImportUiState.update {
                    it.copy(
                        isCommitting = false,
                        parseError = err.localizedMessage ?: "تعذر اعتماد استيراد الطلاب."
                    )
                }
            }
        }
    }

    fun clearStudentImportPreview() {
        _studentImportUiState.value = StudentImportUiState()
    }

    fun reviewAffiliationChangeRequest(
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewNote: String
    ) {
        controllerScope.launch {
            _isBusy.value = true
            val res = governanceModel.reviewAffiliationChangeRequest(
                actor = profileFlow.value,
                request = request,
                decision = decision,
                reviewNote = reviewNote
            )
            _isBusy.value = false
            res.onSuccess {
                onFeedback(
                    if (decision == AffiliationRequestStatus.APPROVED) {
                        "تم اعتماد طلب تعديل انتساب ${request.studentName}"
                    } else {
                        "تم رفض طلب تعديل انتساب ${request.studentName}"
                    }
                )
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر معالجة الطلب")
            }
        }
    }

    companion object {
        private const val TAG = "GovernanceController"
    }
}
