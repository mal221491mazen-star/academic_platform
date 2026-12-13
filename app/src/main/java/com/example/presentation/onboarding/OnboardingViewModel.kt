package com.example.presentation.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.util.unwrapFirestoreError
import com.example.domain.model.AcademicYear
import com.example.domain.model.College
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.StudyGroup
import com.example.domain.model.UserProfile
import com.example.domain.repository.AcademicCatalogRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthUserSession
import com.example.domain.repository.RosterClaimOutcome
import com.example.domain.repository.UserProfileRepository
import com.example.domain.usecase.BootstrapAcademicDataUseCase
import com.example.domain.usecase.ClaimStudentRosterUseCase
import com.example.domain.usecase.SubmitEnrollmentUseCase
import com.example.presentation.common.UiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EnrollmentCatalogData(
    val profile: UserProfile?,
    val colleges: List<College>,
    val departments: List<Department>,
    val majors: List<Major>,
    val studyGroups: List<StudyGroup> = emptyList()
)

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

class OnboardingViewModel(
    private val session: AuthUserSession,
    private val authRepository: AuthRepository,
    userProfileRepository: UserProfileRepository,
    catalogRepository: AcademicCatalogRepository,
    private val submitEnrollmentUseCase: SubmitEnrollmentUseCase,
    private val claimStudentRosterUseCase: ClaimStudentRosterUseCase,
    private val bootstrapAcademicDataUseCase: BootstrapAcademicDataUseCase
) : ViewModel() {

    val gateState: StateFlow<UiState<EnrollmentCatalogData>> = combine(
        userProfileRepository.observeUserProfile(session.uid),
        catalogRepository.observeColleges(includeInactive = false),
        catalogRepository.observeDepartments(includeInactive = false),
        catalogRepository.observeMajors(includeInactive = false),
        catalogRepository.observeStudyGroups(includeInactive = false)
    ) { profile, colleges, departments, majors, studyGroups ->
        EnrollmentCatalogData(
            profile = profile,
            colleges = colleges,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups
        )
    }
        .map<EnrollmentCatalogData, UiState<EnrollmentCatalogData>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل بيانات الحساب والهيكل الأكاديمي."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _formState = MutableStateFlow(
        EnrollmentFormState(displayName = session.displayName)
    )
    val formState: StateFlow<EnrollmentFormState> = _formState.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            bootstrapAcademicDataUseCase(session)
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
        viewModelScope.launch {
            val result = claimStudentRosterUseCase(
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
        viewModelScope.launch {
            val result = submitEnrollmentUseCase(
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
        viewModelScope.launch {
            authRepository.signOut()
        }
    }
}
