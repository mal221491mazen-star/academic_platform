package com.example.features.onboarding.controller

import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicYear
import com.example.core.model.AuthUserSession
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.RosterClaimOutcome
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.features.onboarding.model.EnrollmentCatalogData
import com.example.features.onboarding.model.OnboardingModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EnrollmentFormState(
    val displayName: String = "",
    val studentNumber: String = "",
    val activationCode: String = "",
    val selectedCollegeId: String = "",
    val selectedDepartmentId: String = "",
    val selectedMajorId: String = "",
    val selectedGroupId: String = "",
    val selectedAcademicYear: AcademicYear = AcademicYear.YEAR_1,
    val isSubmitting: Boolean = false,
    val isClaimingRoster: Boolean = false,
    val isEditingAffiliation: Boolean = false,
    val errorMessage: String? = null,
    val claimOutcomeMessage: String? = null
)

class OnboardingController(
    private val session: AuthUserSession,
    private val model: OnboardingModel
) : MvcController() {

    val gateState: StateFlow<UiState<EnrollmentCatalogData>> = model.observeEnrollmentGate(session.uid)
        .map<EnrollmentCatalogData, UiState<EnrollmentCatalogData>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل بيانات الحساب والهيكل الأكاديمي."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = controllerScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _formState = MutableStateFlow(
        EnrollmentFormState(displayName = session.displayName)
    )
    val formState: StateFlow<EnrollmentFormState> = _formState.asStateFlow()

    init {
        controllerScope.launch(Dispatchers.IO) {
            model.bootstrapAcademicDataIfEligible(session)
        }
    }

    fun prefillFromExisting(
        profile: UserProfile?,
        colleges: List<College>,
        departments: List<Department>,
        majors: List<Major>,
        studyGroups: List<StudyGroup> = emptyList()
    ) {
        _formState.update { current ->
            val collegeId = current.selectedCollegeId.ifBlank {
                profile?.collegeId?.takeIf { it.isNotBlank() } ?: colleges.firstOrNull()?.id.orEmpty()
            }
            val deptCandidates = departments.filter { it.collegeId == collegeId }
            val departmentId = current.selectedDepartmentId.takeIf { id -> deptCandidates.any { it.id == id } }
                ?: profile?.departmentId?.takeIf { id -> deptCandidates.any { it.id == id } }
                ?: deptCandidates.firstOrNull()?.id.orEmpty()
            val majorCandidates = majors.filter { it.departmentId == departmentId }
            val majorId = current.selectedMajorId.takeIf { id -> majorCandidates.any { it.id == id } }
                ?: profile?.majorId?.takeIf { id -> majorCandidates.any { it.id == id } }
                ?: majorCandidates.firstOrNull()?.id.orEmpty()
            val groupCandidates = studyGroups.filter {
                it.departmentId == departmentId && (it.majorId.isBlank() || it.majorId == majorId)
            }
            val groupId = current.selectedGroupId.takeIf { id -> groupCandidates.any { it.id == id } }
                ?: profile?.groupId?.takeIf { id -> groupCandidates.any { it.id == id } }
                ?: groupCandidates.firstOrNull()?.id.orEmpty()

            current.copy(
                displayName = if (current.displayName.isBlank() || current.displayName == session.displayName) {
                    profile?.displayName?.ifBlank { session.displayName } ?: session.displayName
                } else current.displayName,
                studentNumber = current.studentNumber.ifBlank { profile?.studentNumber.orEmpty() },
                selectedCollegeId = collegeId,
                selectedDepartmentId = departmentId,
                selectedMajorId = majorId,
                selectedGroupId = groupId,
                selectedAcademicYear = if (profile != null && profile.academicYear != AcademicYear.ALL && !current.isEditingAffiliation) {
                    profile.academicYear
                } else current.selectedAcademicYear
            )
        }
    }

    fun onDisplayNameChanged(value: String) {
        _formState.update { it.copy(displayName = value, errorMessage = null) }
    }

    fun onStudentNumberChanged(value: String) {
        _formState.update { it.copy(studentNumber = value, errorMessage = null, claimOutcomeMessage = null) }
    }

    fun onActivationCodeChanged(value: String) {
        _formState.update { it.copy(activationCode = value, errorMessage = null, claimOutcomeMessage = null) }
    }

    fun onCollegeSelected(
        collegeId: String,
        departments: List<Department>,
        majors: List<Major>,
        studyGroups: List<StudyGroup> = emptyList()
    ) {
        val nextDepts = departments.filter { it.collegeId == collegeId }
        val nextDeptId = nextDepts.firstOrNull()?.id.orEmpty()
        val nextMajors = majors.filter { it.departmentId == nextDeptId }
        val nextMajorId = nextMajors.firstOrNull()?.id.orEmpty()
        val nextGroupId = studyGroups.firstOrNull {
            it.departmentId == nextDeptId && (it.majorId.isBlank() || it.majorId == nextMajorId)
        }?.id.orEmpty()
        _formState.update {
            it.copy(
                selectedCollegeId = collegeId,
                selectedDepartmentId = nextDeptId,
                selectedMajorId = nextMajorId,
                selectedGroupId = nextGroupId,
                errorMessage = null
            )
        }
    }

    fun onDepartmentSelected(
        departmentId: String,
        majors: List<Major>,
        studyGroups: List<StudyGroup> = emptyList()
    ) {
        val nextMajors = majors.filter { it.departmentId == departmentId }
        val nextMajorId = nextMajors.firstOrNull()?.id.orEmpty()
        val nextGroupId = studyGroups.firstOrNull {
            it.departmentId == departmentId && (it.majorId.isBlank() || it.majorId == nextMajorId)
        }?.id.orEmpty()
        _formState.update {
            it.copy(
                selectedDepartmentId = departmentId,
                selectedMajorId = nextMajorId,
                selectedGroupId = nextGroupId,
                errorMessage = null
            )
        }
    }

    fun onMajorSelected(majorId: String, studyGroups: List<StudyGroup> = emptyList()) {
        val deptId = _formState.value.selectedDepartmentId
        val nextGroupId = studyGroups.firstOrNull {
            it.departmentId == deptId && (it.majorId.isBlank() || it.majorId == majorId)
        }?.id.orEmpty()
        _formState.update {
            it.copy(
                selectedMajorId = majorId,
                selectedGroupId = nextGroupId,
                errorMessage = null
            )
        }
    }

    fun onGroupSelected(groupId: String) {
        _formState.update { it.copy(selectedGroupId = groupId, errorMessage = null) }
    }

    fun onAcademicYearSelected(year: AcademicYear) {
        _formState.update { it.copy(selectedAcademicYear = year, errorMessage = null) }
    }

    fun startEditingAffiliation() {
        _formState.update { it.copy(isEditingAffiliation = true, errorMessage = null) }
    }

    fun cancelEditingAffiliation() {
        _formState.update { it.copy(isEditingAffiliation = false, errorMessage = null) }
    }

    fun claimWithStudentNumberAndSecondFactor() {
        val state = _formState.value
        _formState.update {
            it.copy(isClaimingRoster = true, errorMessage = null, claimOutcomeMessage = null)
        }
        controllerScope.launch {
            val result = model.claimStudentRoster(
                session = session,
                displayName = state.displayName,
                studentNumber = state.studentNumber,
                activationCode = state.activationCode.ifBlank { null }
            )
            result.onSuccess { outcome ->
                when (outcome) {
                    is RosterClaimOutcome.BoundSuccess -> {
                        val e = outcome.rosterEntry
                        _formState.update {
                            it.copy(
                                isClaimingRoster = false,
                                isEditingAffiliation = false,
                                displayName = e.fullName.ifBlank { it.displayName },
                                selectedCollegeId = e.collegeId.ifBlank { it.selectedCollegeId },
                                selectedDepartmentId = e.departmentId.ifBlank { it.selectedDepartmentId },
                                selectedMajorId = e.majorId.ifBlank { it.selectedMajorId },
                                selectedGroupId = e.groupId.ifBlank { it.selectedGroupId },
                                selectedAcademicYear = if (e.academicYear != AcademicYear.ALL) e.academicYear else it.selectedAcademicYear,
                                claimOutcomeMessage = "تم التحقق التلقائي وربط سجل الطالب (${e.fullName}) بنجاح."
                            )
                        }
                    }
                    is RosterClaimOutcome.ConflictBlocked -> {
                        _formState.update {
                            it.copy(
                                isClaimingRoster = false,
                                errorMessage = outcome.reasonAr
                            )
                        }
                    }
                    is RosterClaimOutcome.PendingManualReview -> {
                        _formState.update {
                            it.copy(
                                isClaimingRoster = false,
                                claimOutcomeMessage = outcome.reasonAr
                            )
                        }
                    }
                }
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        isClaimingRoster = false,
                        errorMessage = err.localizedMessage ?: "تعذر التحقق التلقائي من الرقم الجامعي."
                    )
                }
            }
        }
    }

    fun submitEnrollment() {
        val state = _formState.value
        _formState.update { it.copy(isSubmitting = true, errorMessage = null) }
        controllerScope.launch {
            val result = model.submitEnrollment(
                session = session,
                displayName = state.displayName,
                studentNumber = state.studentNumber,
                collegeId = state.selectedCollegeId,
                departmentId = state.selectedDepartmentId,
                majorId = state.selectedMajorId,
                groupId = state.selectedGroupId,
                academicYear = state.selectedAcademicYear
            )
            result.onSuccess {
                _formState.update { it.copy(isSubmitting = false, isEditingAffiliation = false) }
            }.onFailure { err ->
                _formState.update {
                    it.copy(
                        isSubmitting = false,
                        errorMessage = err.localizedMessage ?: "تعذر حفظ طلب الانتساب الأكاديمي."
                    )
                }
            }
        }
    }

    fun signOut() {
        controllerScope.launch {
            model.signOut()
        }
    }
}
