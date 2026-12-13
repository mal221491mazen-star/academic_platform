package com.example.presentation.main

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.util.unwrapFirestoreError
import com.example.domain.importer.ScheduleImportAnalysis
import com.example.domain.importer.ScheduleImportAnalyzer
import com.example.domain.importer.ScheduleImportRowStatus
import com.example.domain.importer.StudentRosterImportAnalysis
import com.example.domain.importer.StudentRosterImportAnalyzer
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicPostScope
import com.example.domain.model.AcademicTask
import com.example.domain.model.AcademicTaskType
import com.example.domain.model.AcademicYear
import com.example.domain.model.AffiliationChangeRequest
import com.example.domain.model.AnnouncementType
import com.example.domain.model.AffiliationRequestStatus
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.College
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.ImportBatchRecord
import com.example.domain.model.Major
import com.example.domain.model.NotificationDispatchLog
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.RegulationDocument
import com.example.domain.model.RegulationScope
import com.example.domain.model.SessionType
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.StudyGroup
import com.example.domain.model.TargetedNotification
import com.example.domain.model.TaskPriority
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.domain.model.WeekdayArabic
import com.example.domain.repository.AcademicCatalogRepository
import com.example.domain.repository.AuditLogRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CloudStorageRepository
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.PostRepository
import com.example.domain.repository.RegulationRepository
import com.example.domain.repository.RosterAndImportRepository
import com.example.domain.repository.ScheduleRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserProfileRepository
import com.example.domain.usecase.AssignDepartmentRoleUseCase
import com.example.domain.usecase.ChangePostStatusUseCase
import com.example.domain.usecase.CommitScheduleImportWithNotificationUseCase
import com.example.domain.usecase.CommitStudentRosterImportUseCase
import com.example.domain.usecase.DeleteAcademicTaskUseCase
import com.example.domain.usecase.DeleteCourseScheduleUseCase
import com.example.domain.usecase.DeleteRegulationUseCase
import com.example.domain.usecase.GovernanceReportExporter
import com.example.domain.usecase.RecordRegulationOpenedUseCase
import com.example.domain.usecase.ReviewAffiliationChangeRequestUseCase
import com.example.domain.usecase.ReviewStudentEnrollmentUseCase
import com.example.domain.usecase.SaveAcademicPostUseCase
import com.example.domain.usecase.SaveAcademicTaskUseCase
import com.example.domain.usecase.SaveCourseScheduleUseCase
import com.example.domain.usecase.SaveRegulationUseCase
import com.example.domain.usecase.SaveStudyGroupUseCase
import com.example.domain.usecase.SchedulePublishCommitResult
import com.example.domain.usecase.StudentRosterCommitResult
import com.example.domain.usecase.SubmitAffiliationChangeRequestUseCase
import com.example.domain.usecase.ToggleAnnouncementPinUseCase
import com.example.domain.usecase.ToggleTaskCompletionUseCase
import com.example.presentation.common.AcademicNotificationHelper
import com.example.presentation.common.SpreadsheetUriReader
import com.example.presentation.common.UiState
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

data class StudentImportUiState(
    val isParsing: Boolean = false,
    val isCommitting: Boolean = false,
    val analysis: StudentRosterImportAnalysis? = null,
    val parseError: String? = null,
    val commitResult: StudentRosterCommitResult? = null
)

data class ScheduleImportUiState(
    val isParsing: Boolean = false,
    val isCommitting: Boolean = false,
    val analysis: ScheduleImportAnalysis? = null,
    val parseError: String? = null,
    val estimatedAudienceCount: Int = 0,
    val commitResult: SchedulePublishCommitResult? = null
)

data class UploadProgressState(
    val isUploading: Boolean = false,
    val progress: Float = 0f,
    val statusLabel: String = "",
    val completedFiles: Int = 0,
    val totalFiles: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainPortalViewModel(
    private val initialProfile: UserProfile,
    private val authRepository: AuthRepository,
    private val catalogRepository: AcademicCatalogRepository,
    private val userProfileRepository: UserProfileRepository,
    private val postRepository: PostRepository,
    private val notificationRepository: NotificationRepository,
    private val auditLogRepository: AuditLogRepository,
    private val scheduleRepository: ScheduleRepository,
    private val regulationRepository: RegulationRepository,
    private val taskRepository: TaskRepository,
    private val rosterAndImportRepository: RosterAndImportRepository,
    private val cloudStorageRepository: CloudStorageRepository,
    private val saveAcademicPostUseCase: SaveAcademicPostUseCase,
    private val changePostStatusUseCase: ChangePostStatusUseCase,
    private val toggleAnnouncementPinUseCase: ToggleAnnouncementPinUseCase,
    private val reviewStudentEnrollmentUseCase: ReviewStudentEnrollmentUseCase,
    private val assignDepartmentRoleUseCase: AssignDepartmentRoleUseCase,
    private val saveCourseScheduleUseCase: SaveCourseScheduleUseCase,
    private val deleteCourseScheduleUseCase: DeleteCourseScheduleUseCase,
    private val saveRegulationUseCase: SaveRegulationUseCase,
    private val deleteRegulationUseCase: DeleteRegulationUseCase,
    private val saveAcademicTaskUseCase: SaveAcademicTaskUseCase,
    private val deleteAcademicTaskUseCase: DeleteAcademicTaskUseCase,
    private val toggleTaskCompletionUseCase: ToggleTaskCompletionUseCase,
    private val saveStudyGroupUseCase: SaveStudyGroupUseCase,
    private val commitStudentRosterImportUseCase: CommitStudentRosterImportUseCase,
    private val commitScheduleImportWithNotificationUseCase: CommitScheduleImportWithNotificationUseCase,
    private val submitAffiliationChangeRequestUseCase: SubmitAffiliationChangeRequestUseCase,
    private val reviewAffiliationChangeRequestUseCase: ReviewAffiliationChangeRequestUseCase,
    private val recordRegulationOpenedUseCase: RecordRegulationOpenedUseCase
) : ViewModel() {

    private val _selectedManagementDeptId = MutableStateFlow(
        initialProfile.assignedDepartmentIds.firstOrNull() ?: initialProfile.departmentId
    )
    val selectedManagementDeptId: StateFlow<String> = _selectedManagementDeptId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<PostCategory?>(null)
    val selectedCategory: StateFlow<PostCategory?> = _selectedCategory.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

    private val _studentImportUiState = MutableStateFlow(StudentImportUiState())
    val studentImportUiState: StateFlow<StudentImportUiState> = _studentImportUiState.asStateFlow()

    private val _scheduleImportUiState = MutableStateFlow(ScheduleImportUiState())
    val scheduleImportUiState: StateFlow<ScheduleImportUiState> = _scheduleImportUiState.asStateFlow()

    private val seenNotificationIds = mutableSetOf<String>()

    val profile: StateFlow<UserProfile> = userProfileRepository.observeUserProfile(initialProfile.uid)
        .map { it ?: initialProfile }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing profile", root)
            emit(initialProfile)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), initialProfile)

    init {
        viewModelScope.launch {
            profile.collect { current ->
                if (current.isDepartmentHead || current.isDean || current.isFacultyMember) {
                    val active = _selectedManagementDeptId.value
                    if (active.isBlank() || active !in current.assignedDepartmentIds) {
                        _selectedManagementDeptId.value = current.assignedDepartmentIds.firstOrNull().orEmpty()
                    }
                } else if (current.isSystemAdmin && _selectedManagementDeptId.value.isBlank()) {
                    _selectedManagementDeptId.value = current.departmentId
                }
            }
        }
    }

    private fun resolveActiveManagementDepartmentId(current: UserProfile): String = when {
        current.isSystemAdmin -> _selectedManagementDeptId.value.ifBlank {
            current.departmentId.ifBlank { departments.value.firstOrNull()?.id.orEmpty() }
        }
        current.isDepartmentHead || current.isDean || current.isFacultyMember -> _selectedManagementDeptId.value
            .takeIf { it in current.assignedDepartmentIds }
            ?: current.assignedDepartmentIds.firstOrNull().orEmpty()
        else -> current.departmentId
    }

    private fun resolveStaffScopedDeptId(current: UserProfile, mgmtDeptId: String): String =
        mgmtDeptId.takeIf { it in current.assignedDepartmentIds }
            ?: current.assignedDepartmentIds.firstOrNull().orEmpty()

    val colleges: StateFlow<List<College>> = catalogRepository.observeColleges(includeInactive = initialProfile.isSystemAdmin)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val departments: StateFlow<List<Department>> = catalogRepository.observeDepartments(includeInactive = initialProfile.isSystemAdmin)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val majors: StateFlow<List<Major>> = catalogRepository.observeMajors(includeInactive = initialProfile.isSystemAdmin)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyGroups: StateFlow<List<StudyGroup>> = catalogRepository.observeStudyGroups(includeInactive = initialProfile.isSystemAdmin)
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val postsState: StateFlow<UiState<List<AcademicPost>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> postRepository.observeAllPosts()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else postRepository.observeDepartmentPosts(targetDept)
                }
                else -> postRepository.observePublishedPostsForStudent(currentProfile)
            }
        }
        .map<List<AcademicPost>, UiState<List<AcademicPost>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing posts", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل المنشورات."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<TargetedNotification>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> notificationRepository.observeAllNotifications()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else notificationRepository.observeDepartmentNotifications(targetDept)
                }
                else -> notificationRepository.observeNotificationsForStudent(currentProfile)
            }
        }
        .map<List<TargetedNotification>, UiState<List<TargetedNotification>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing notifications", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل التنبيهات."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val managedUsersState: StateFlow<UiState<List<UserProfile>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> userProfileRepository.observeAllUsers()
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else userProfileRepository.observeDepartmentUsers(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<UserProfile>, UiState<List<UserProfile>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing managed users", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل قائمة المستخدمين."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AuditLogEntry>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> auditLogRepository.observeAuditLogs(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else auditLogRepository.observeAuditLogs(targetDept)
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
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val schedulesState: StateFlow<UiState<List<CourseScheduleEntry>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> scheduleRepository.observeAllSchedules()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else scheduleRepository.observeDepartmentSchedule(targetDept, includeInactive = currentProfile.isStaff)
                }
                else -> scheduleRepository.observeStudentSchedule(currentProfile)
            }
        }
        .map<List<CourseScheduleEntry>, UiState<List<CourseScheduleEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing schedules", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل الجدول الأسبوعي."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcementsState: StateFlow<UiState<List<AcademicPost>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            postRepository.observeRecentAnnouncements(currentProfile, mgmtDeptId)
        }
        .map<List<AcademicPost>, UiState<List<AcademicPost>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing announcements", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل إعلانات القسم."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val regulationsState: StateFlow<UiState<List<RegulationDocument>>> = profile
        .flatMapLatest { currentProfile ->
            when {
                currentProfile.isSystemAdmin -> regulationRepository.observeAllRegulations()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember ->
                    regulationRepository.observeRegulationsForDepartmentHead(currentProfile.assignedDepartmentIds)
                else -> regulationRepository.observeRegulationsForStudent(currentProfile.departmentId)
            }
        }
        .map<List<RegulationDocument>, UiState<List<RegulationDocument>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing regulations", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل اللوائح الأكاديمية."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val tasksState: StateFlow<UiState<List<AcademicTask>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> taskRepository.observeAllTasks()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else taskRepository.observeDepartmentTasks(targetDept)
                }
                else -> taskRepository.observeTasksForStudent(currentProfile)
            }
        }
        .map<List<AcademicTask>, UiState<List<AcademicTask>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing tasks", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل المهام الأكاديمية."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val departmentRosterState: StateFlow<UiState<List<StudentRosterEntry>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> rosterAndImportRepository.observeAllRoster()
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else rosterAndImportRepository.observeDepartmentRoster(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<StudentRosterEntry>, UiState<List<StudentRosterEntry>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing roster", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل كشف طلاب القسم."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val importBatchesState: StateFlow<UiState<List<ImportBatchRecord>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> rosterAndImportRepository.observeImportBatches(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else rosterAndImportRepository.observeImportBatches(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<ImportBatchRecord>, UiState<List<ImportBatchRecord>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing import batches", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل سجل الاستيراد."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val affiliationRequestsState: StateFlow<UiState<List<AffiliationChangeRequest>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> rosterAndImportRepository.observeAffiliationChangeRequests(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else rosterAndImportRepository.observeAffiliationChangeRequests(targetDept)
                }
                else -> rosterAndImportRepository.observeMyAffiliationChangeRequests(currentProfile.uid)
            }
        }
        .map<List<AffiliationChangeRequest>, UiState<List<AffiliationChangeRequest>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing affiliation change requests", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل طلبات تعديل الانتساب."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationDispatchesState: StateFlow<UiState<List<NotificationDispatchLog>>> = combine(
        profile,
        _selectedManagementDeptId
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> notificationRepository.observeNotificationDispatches(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else notificationRepository.observeNotificationDispatches(targetDept)
                }
                else -> flowOf(emptyList())
            }
        }
        .map<List<NotificationDispatchLog>, UiState<List<NotificationDispatchLog>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing dispatch logs", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل تقارير الإشعارات."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun dispatchDeviceAlertsIfNeeded(context: Context, notifications: List<TargetedNotification>, notificationsEnabled: Boolean) {
        if (!notificationsEnabled || !AcademicNotificationHelper.hasNotificationPermission(context)) return

        val uid = profile.value.uid.ifBlank { initialProfile.uid }
        val persistedIds = AcademicNotificationHelper.getDispatchedNotificationIds(context, uid)
        val isInitialEmission = seenNotificationIds.isEmpty()
        val now = System.currentTimeMillis()
        val recentWindowMs = 7L * 24L * 3600L * 1000L

        val candidates = notifications.filter { item ->
            !item.isRead &&
                item.createdByUid != uid &&
                item.id !in persistedIds &&
                item.id !in seenNotificationIds
        }

        val toNotify = if (isInitialEmission) {
            candidates.filter { item ->
                item.createdAtMillis == 0L || (now - item.createdAtMillis) <= recentWindowMs
            }.take(3)
        } else {
            candidates
        }

        toNotify.forEach { item ->
            AcademicNotificationHelper.showLocalAlertIfPermitted(context, item)
        }

        val allIds = notifications.map { it.id }
        seenNotificationIds.addAll(allIds)
        AcademicNotificationHelper.markNotificationsDispatched(context, uid, allIds)
    }

    fun resolvePostForNotification(
        postId: String,
        onResult: (AcademicPost?) -> Unit
    ) {
        if (postId.isBlank()) {
            onResult(null)
            return
        }
        viewModelScope.launch {
            val result = postRepository.getPostById(postId)
            onResult(result.getOrNull())
        }
    }

    fun selectManagementDepartment(departmentId: String) {
        _selectedManagementDeptId.value = departmentId
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategoryFilter(category: PostCategory?) {
        _selectedCategory.value = category
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        viewModelScope.launch {
            notificationRepository.markNotificationRead(profile.value.uid, notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<TargetedNotification>) {
        val unread = notifications.filter { !it.isRead }
        if (unread.isEmpty()) return
        viewModelScope.launch {
            var failed = 0
            unread.forEach { item ->
                val res = notificationRepository.markNotificationRead(profile.value.uid, item.id)
                if (res.isFailure) failed++
            }
            _feedbackMessage.value = if (failed == 0) {
                "تم تحديد جميع التنبيهات كمقروءة"
            } else {
                "تعذر تحديد $failed تنبيهات كمقروءة"
            }
        }
    }

    fun toggleNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            userProfileRepository.updateNotificationsEnabled(profile.value.uid, enabled)
                .onSuccess { _feedbackMessage.value = if (enabled) "تم تفعيل التنبيهات" else "تم إيقاف التنبيهات" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "تعذر تحديث الإعداد" }
        }
    }

    fun estimateAudienceCount(
        scope: AcademicPostScope,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        isSharedCourse: Boolean
    ): Int {
        val approvedUsers = (managedUsersState.value as? UiState.Success)?.data.orEmpty()
        val roster = (departmentRosterState.value as? UiState.Success)?.data.orEmpty()
        return CommitScheduleImportWithNotificationUseCase.estimateTargetAudienceCount(
            departmentId = departmentId,
            majorId = majorId,
            groupId = groupId,
            academicYear = academicYear,
            approvedUsers = approvedUsers,
            roster = roster,
            scope = scope,
            isSharedCourse = isSharedCourse
        )
    }

    fun savePost(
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
        scope: AcademicPostScope = existingPost?.scope ?: AcademicPostScope.DEPARTMENT,
        courseCode: String = existingPost?.courseCode.orEmpty(),
        isSharedCourse: Boolean = existingPost?.isSharedCourse ?: false,
        onSaved: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val localAttachments = attachments.filter {
                    it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
                }
                if (localAttachments.isEmpty()) {
                    val result = saveAcademicPostUseCase(
                        actor = profile.value,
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
                        existingPublishedAtMillis = existingPost?.publishedAtMillis
                    )
                    result.onSuccess { postId ->
                        _feedbackMessage.value = when (status) {
                            PostStatus.PUBLISHED -> if (notifyAudience) "تم نشر المنشور وإرسال التنبيه للجمهور المستهدف" else "تم نشر المنشور بنجاح"
                            PostStatus.DRAFT -> "تم حفظ المسودة"
                            else -> "تم تحديث المنشور"
                        }
                        onSaved(postId)
                    }.onFailure { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ المنشور"
                    }
                    return@launch
                }

                // Validate attachment count, sizes, and MIME types upfront before creating a draft or uploading
                if (attachments.size > AcademicPost.MAX_ATTACHMENTS) {
                    _feedbackMessage.value = "الحد الأقصى للمرفقات هو ${AcademicPost.MAX_ATTACHMENTS} ملفات."
                    return@launch
                }
                for (att in attachments) {
                    if (att.sizeBytes > AcademicPost.MAX_ATTACHMENT_SIZE_BYTES) {
                        _feedbackMessage.value = "الملف ${att.fileName} يتجاوز الحد الأقصى المسموح (10 م.ب)."
                        return@launch
                    }
                    if (att.mimeType !in AcademicPost.ALLOWED_MIME_TYPES && !att.mimeType.startsWith("image/")) {
                        _feedbackMessage.value = "نوع الملف ${att.fileName} غير مسموح به."
                        return@launch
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
                    val draftResult = saveAcademicPostUseCase(
                        actor = profile.value,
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
                    draftResult.getOrElse { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ المنشور"
                        return@launch
                    }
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
                    _uploadProgress.value = UploadProgressState(
                        isUploading = true,
                        progress = (uploadedLocalCount.toFloat() / totalFiles.toFloat()).coerceIn(0f, 1f),
                        statusLabel = "جارٍ رفع المرفق ($currentFileNumber من $totalFiles): ${att.fileName}",
                        completedFiles = uploadedLocalCount,
                        totalFiles = totalFiles
                    )
                    val uploadRes = cloudStorageRepository.uploadPostAttachment(
                        localUriString = att.urlOrReference.trim(),
                        scope = scope,
                        departmentId = effectiveDeptId,
                        postId = targetPostId,
                        originalFileName = att.fileName,
                        mimeType = att.mimeType,
                        onProgress = { fileFraction ->
                            val overall = ((uploadedLocalCount + fileFraction) / totalFiles.toFloat())
                                .coerceIn(0f, 1f)
                            _uploadProgress.value = UploadProgressState(
                                isUploading = true,
                                progress = overall,
                                statusLabel = "جارٍ رفع المرفق ($currentFileNumber من $totalFiles): ${att.fileName}",
                                completedFiles = uploadedLocalCount,
                                totalFiles = totalFiles
                            )
                        }
                    )
                    val uploaded = uploadRes.getOrElse { err ->
                        _feedbackMessage.value = if (createdNewDraft) {
                            "تعذر رفع المرفق «${att.fileName}»: ${err.localizedMessage ?: "خطأ غير متوقع"}. تم حفظ النص كمسودة."
                        } else {
                            "تعذر رفع المرفق «${att.fileName}»: ${err.localizedMessage ?: "خطأ غير متوقع"}."
                        }
                        return@launch
                    }
                    uploadedLocalCount++
                    resolvedAttachments += att.copy(
                        sizeBytes = uploaded.sizeBytes.coerceAtLeast(1L),
                        mimeType = uploaded.mimeType,
                        urlOrReference = uploaded.downloadUrl
                    )
                }

                _uploadProgress.value = UploadProgressState(
                    isUploading = true,
                    progress = 1f,
                    statusLabel = "جارٍ حفظ المنشور والمرفقات...",
                    completedFiles = totalFiles,
                    totalFiles = totalFiles
                )

                val finalResult = saveAcademicPostUseCase(
                    actor = profile.value,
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
                    existingCreatedByUid = existingPost?.createdByUid ?: profile.value.uid,
                    existingCreatedByName = existingPost?.createdByName ?: profile.value.displayName,
                    existingCreatedAtMillis = existingPost?.createdAtMillis ?: 0L,
                    existingPublishedAtMillis = existingPost?.publishedAtMillis,
                    recordAudit = true
                )
                finalResult.onSuccess { postId ->
                    _feedbackMessage.value = when (status) {
                        PostStatus.PUBLISHED -> if (notifyAudience) "تم نشر المنشور ورفع المرفقات وإرسال التنبيه للجمهور المستهدف" else "تم نشر المنشور ورفع المرفقات بنجاح"
                        PostStatus.DRAFT -> "تم حفظ المسودة ورفع المرفقات"
                        else -> "تم تحديث المنشور"
                    }
                    onSaved(postId)
                }.onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ المنشور بعد رفع المرفقات"
                }
            } finally {
                _uploadProgress.value = UploadProgressState()
                _isBusy.value = false
            }
        }
    }

    fun toggleAnnouncementPinned(post: AcademicPost, pinned: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = toggleAnnouncementPinUseCase(profile.value, post, pinned)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = if (pinned) "تم تثبيت الإعلان أعلى اللوحة" else "تم إلغاء تثبيت الإعلان"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تحديث حالة التثبيت"
            }
        }
    }

    fun changePostStatus(post: AcademicPost, newStatus: PostStatus, sendNotification: Boolean = false) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = changePostStatusUseCase(profile.value, post, newStatus, sendNotification)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تم تحديث حالة المنشور إلى ${newStatus.arabicLabel}"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تحديث الحالة"
            }
        }
    }

    fun reviewStudent(student: UserProfile, newStatus: VerificationStatus, reason: String = "") {
        viewModelScope.launch {
            _isBusy.value = true
            val res = reviewStudentEnrollmentUseCase(profile.value, student, newStatus, reason)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تم تحديث حالة ${student.displayName} إلى ${newStatus.arabicLabel}"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تحديث حالة الطالب"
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
        viewModelScope.launch {
            _isBusy.value = true
            val res = assignDepartmentRoleUseCase(
                actor = profile.value,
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
                _feedbackMessage.value = "تم تحديث صلاحية ${targetUser.displayName}"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تحديث الصلاحية"
            }
        }
    }

    fun saveDepartment(collegeId: String, nameAr: String, code: String) {
        if (!profile.value.isSystemAdmin) {
            _feedbackMessage.value = "إضافة الأقسام متاحة لمسؤول النظام فقط."
            return
        }
        if (nameAr.trim().length < 2 || code.trim().isBlank()) {
            _feedbackMessage.value = "يرجى إدخال اسم القسم والرمز."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = catalogRepository.saveDepartment(
                Department(
                    id = "",
                    collegeId = collegeId,
                    nameAr = nameAr.trim(),
                    code = code.trim().uppercase(),
                    active = true,
                    sortOrder = departments.value.size + 1
                )
            )
            _isBusy.value = false
            res.onSuccess { _feedbackMessage.value = "تمت إضافة القسم إلى الهيكل الأكاديمي" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "تعذر إضافة القسم" }
        }
    }

    fun saveMajor(collegeId: String, departmentId: String, nameAr: String) {
        val current = profile.value
        if (!current.canManageDepartment(departmentId)) {
            _feedbackMessage.value = "ليست لديك صلاحية إدارة تخصصات هذا القسم."
            return
        }
        if (nameAr.trim().length < 2 || departmentId.isBlank()) {
            _feedbackMessage.value = "يرجى اختيار القسم وإدخال اسم التخصص."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = catalogRepository.saveMajor(
                Major(
                    id = "",
                    collegeId = collegeId,
                    departmentId = departmentId,
                    nameAr = nameAr.trim(),
                    active = true,
                    sortOrder = majors.value.size + 1
                )
            )
            _isBusy.value = false
            res.onSuccess { _feedbackMessage.value = "تمت إضافة التخصص بنجاح" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "تعذر إضافة التخصص" }
        }
    }

    fun saveStudyGroup(collegeId: String, departmentId: String, majorId: String, nameAr: String, code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = saveStudyGroupUseCase(
                actor = profile.value,
                studyGroup = StudyGroup(
                    id = "",
                    collegeId = collegeId,
                    departmentId = departmentId,
                    majorId = majorId,
                    nameAr = nameAr.trim(),
                    code = code.trim().uppercase(),
                    active = true,
                    sortOrder = studyGroups.value.size + 1
                )
            )
            _isBusy.value = false
            res.onSuccess { _feedbackMessage.value = "تمت إضافة المجموعة الدراسية بنجاح" }
                .onFailure { _feedbackMessage.value = it.localizedMessage ?: "تعذر إضافة المجموعة الدراسية" }
        }
    }

    fun loadStudentImportFile(context: Context, uri: Uri, departmentId: String) {
        viewModelScope.launch {
            val current = profile.value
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
                SpreadsheetUriReader.readAndParse(context, uri)
            }
            parsedResult.onSuccess { spreadsheet ->
                val existingRoster = (departmentRosterState.value as? UiState.Success)?.data.orEmpty()
                val deptList = departments.value
                val majorList = majors.value
                val groupList = studyGroups.value
                val analysis = withContext(Dispatchers.Default) {
                    StudentRosterImportAnalyzer.analyze(
                        spreadsheet = spreadsheet,
                        actor = current,
                        authorizedDepartmentId = departmentId,
                        departments = deptList,
                        majors = majorList,
                        groups = groupList,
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
        viewModelScope.launch {
            _studentImportUiState.update { it.copy(isCommitting = true, parseError = null) }
            val result = commitStudentRosterImportUseCase(
                actor = profile.value,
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
                _feedbackMessage.value = "تم اعتماد استيراد ${commitResult.batchOutcome.createdCount} طالبًا بنجاح"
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

    fun loadScheduleImportFile(context: Context, uri: Uri, departmentId: String, defaultAcademicTerm: String) {
        viewModelScope.launch {
            val current = profile.value
            if (!current.canManageDepartment(departmentId)) {
                _scheduleImportUiState.update {
                    it.copy(parseError = "ليست لديك صلاحية استيراد جدول هذا القسم.")
                }
                return@launch
            }
            _scheduleImportUiState.update {
                it.copy(isParsing = true, parseError = null, commitResult = null)
            }
            val parsedResult = withContext(Dispatchers.IO) {
                SpreadsheetUriReader.readAndParse(context, uri)
            }
            parsedResult.onSuccess { spreadsheet ->
                val existingSchedules = (schedulesState.value as? UiState.Success)?.data.orEmpty()
                val deptList = departments.value
                val majorList = majors.value
                val groupList = studyGroups.value
                val approvedUsers = (managedUsersState.value as? UiState.Success)?.data.orEmpty()
                val deptRoster = (departmentRosterState.value as? UiState.Success)?.data.orEmpty()
                val (analysis, estCount) = withContext(Dispatchers.Default) {
                    val analyzed = ScheduleImportAnalyzer.analyze(
                        spreadsheet = spreadsheet,
                        actor = current,
                        authorizedDepartmentId = departmentId,
                        departments = deptList,
                        majors = majorList,
                        groups = groupList,
                        existingSchedules = existingSchedules,
                        defaultAcademicTerm = defaultAcademicTerm.trim().ifBlank { "الفصل الحالي" }
                    )

                    val actionable = analyzed.publishableEntries.mapNotNull { it.resolvedEntry }
                    val singleGroup = actionable.map { it.groupId }.distinct().let { if (it.size == 1) it.first() else "" }
                    val singleMajor = actionable.map { it.majorId }.distinct().let { if (it.size == 1) it.first() else "" }
                    val singleYear = actionable.map { it.academicYear }.distinct().let { if (it.size == 1) it.first() else AcademicYear.ALL }
                    val count = CommitScheduleImportWithNotificationUseCase.estimateTargetAudienceCount(
                        departmentId = departmentId,
                        majorId = singleMajor,
                        groupId = singleGroup,
                        academicYear = singleYear,
                        approvedUsers = approvedUsers,
                        roster = deptRoster
                    )
                    analyzed to count
                }

                _scheduleImportUiState.update {
                    it.copy(
                        isParsing = false,
                        analysis = analysis,
                        estimatedAudienceCount = estCount,
                        parseError = null
                    )
                }
            }.onFailure { err ->
                _scheduleImportUiState.update {
                    it.copy(
                        isParsing = false,
                        analysis = null,
                        parseError = err.localizedMessage ?: "تعذر قراءة ملف الجدول."
                    )
                }
            }
        }
    }

    fun commitScheduleImport(
        departmentId: String,
        sendNotification: Boolean,
        customTitle: String,
        customBody: String
    ) {
        val analysis = _scheduleImportUiState.value.analysis ?: return
        val collegeId = departments.value.firstOrNull { it.id == departmentId }?.collegeId
            ?: profile.value.collegeId.ifBlank { "col_eng" }
        val approvedUsers = (managedUsersState.value as? UiState.Success)?.data.orEmpty()
        val deptRoster = (departmentRosterState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _scheduleImportUiState.update { it.copy(isCommitting = true, parseError = null) }
            val result = commitScheduleImportWithNotificationUseCase(
                actor = profile.value,
                authorizedDepartmentId = departmentId,
                collegeId = collegeId,
                preview = analysis,
                sendNotification = sendNotification,
                customNotificationTitle = customTitle,
                customNotificationBody = customBody,
                approvedDepartmentUsers = approvedUsers,
                departmentRoster = deptRoster
            )
            result.onSuccess { commitResult ->
                _scheduleImportUiState.update {
                    it.copy(
                        isCommitting = false,
                        analysis = null,
                        commitResult = commitResult
                    )
                }
                val totalSaved = commitResult.batchOutcome.createdCount + commitResult.batchOutcome.updatedCount
                _feedbackMessage.value = if (commitResult.dispatchAttempted && !commitResult.dispatchSucceeded) {
                    "تم حفظ $totalSaved حصة في الجدول، لكن تعذر إرسال الإشعار."
                } else {
                    "تم اعتماد ونشر $totalSaved حصة في جدول القسم بنجاح"
                }
            }.onFailure { err ->
                _scheduleImportUiState.update {
                    it.copy(
                        isCommitting = false,
                        parseError = err.localizedMessage ?: "تعذر حفظ ونشر الجدول."
                    )
                }
            }
        }
    }

    fun clearScheduleImportPreview() {
        _scheduleImportUiState.value = ScheduleImportUiState()
    }

    fun submitAffiliationChangeRequest(
        requestedStudentNumber: String,
        requestedCollegeId: String,
        requestedDepartmentId: String,
        requestedMajorId: String,
        requestedGroupId: String,
        requestedAcademicYear: AcademicYear,
        reason: String,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = submitAffiliationChangeRequestUseCase(
                actor = profile.value,
                requestedStudentNumber = requestedStudentNumber,
                requestedCollegeId = requestedCollegeId,
                requestedDepartmentId = requestedDepartmentId,
                requestedMajorId = requestedMajorId,
                requestedGroupId = requestedGroupId,
                requestedAcademicYear = requestedAcademicYear,
                reason = reason
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تم إرسال طلب تعديل الانتساب للمراجعة الإدارية بنجاح"
                onSubmitted()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر إرسال طلب تعديل الانتساب"
            }
        }
    }

    fun reviewAffiliationChangeRequest(
        request: AffiliationChangeRequest,
        decision: AffiliationRequestStatus,
        reviewNote: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = reviewAffiliationChangeRequestUseCase(
                actor = profile.value,
                request = request,
                decision = decision,
                reviewNote = reviewNote
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = if (decision == AffiliationRequestStatus.APPROVED) {
                    "تم اعتماد طلب تعديل انتساب ${request.studentName}"
                } else {
                    "تم رفض طلب تعديل انتساب ${request.studentName}"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر معالجة الطلب"
            }
        }
    }

    fun seedSampleDepartmentPosts() {
        val current = profile.value
        val deptId = resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(deptId)) {
            _feedbackMessage.value = "ليست لديك صلاحية النشر في هذا القسم."
            return
        }
        val dept = departments.value.firstOrNull { it.id == deptId }
        val collegeId = dept?.collegeId ?: current.collegeId.ifBlank { "col_eng" }
        val majorId = majors.value.firstOrNull { it.departmentId == deptId }?.id.orEmpty()

        viewModelScope.launch {
            _isBusy.value = true
            saveAcademicPostUseCase(
                actor = current,
                existingPostId = null,
                title = "بدء التسجيل في مشاريع التخرج للفصل الدراسي",
                content = "يرجى من جميع طلبة القسم مراجعة مرشديهم الأكاديميين وتثبيت مقترحات المشاريع عبر بوابة القسم قبل نهاية الأسبوع القادم.",
                category = PostCategory.ANNOUNCEMENT,
                status = PostStatus.PUBLISHED,
                collegeId = collegeId,
                departmentId = deptId,
                majorId = "",
                groupId = "",
                academicYear = AcademicYear.ALL,
                dueAtMillis = null,
                courseName = null,
                taskInstructions = null,
                attachments = emptyList(),
                notifyAudience = true
            )
            saveAcademicPostUseCase(
                actor = current,
                existingPostId = null,
                title = "الجدول الدراسي المحدّث لقسم ${dept?.nameAr ?: "علوم الحاسوب"}",
                content = "تم اعتماد النسخة المحدّثة من جدول المحاضرات والمختبرات العملية بعد تعديل القاعات. يرجى الالتزام بالمواعيد الموضحة.",
                category = PostCategory.SCHEDULE,
                status = PostStatus.PUBLISHED,
                collegeId = collegeId,
                departmentId = deptId,
                majorId = "",
                groupId = "",
                academicYear = AcademicYear.YEAR_2,
                dueAtMillis = null,
                courseName = null,
                taskInstructions = null,
                attachments = emptyList(),
                notifyAudience = false
            )
            saveAcademicPostUseCase(
                actor = current,
                existingPostId = null,
                title = "تسليم تقرير تحليل المتطلبات - مشروع المادة",
                content = "المطلوب إعداد وثيقة تحليل المتطلبات الوظيفية وغير الوظيفية ومصفوفة الصلاحيات وفق القالب المعتمد في القسم.",
                category = PostCategory.TASK,
                status = PostStatus.PUBLISHED,
                collegeId = collegeId,
                departmentId = deptId,
                majorId = majorId,
                groupId = "",
                academicYear = AcademicYear.ALL,
                dueAtMillis = System.currentTimeMillis() + 5L * 24L * 3600L * 1000L,
                courseName = "هندسة البرمجيات",
                taskInstructions = "يرفق التقرير بصيغة PDF مع ذكر أسماء أعضاء الفريق وأرقامهم الجامعية في الصفحة الأولى.",
                attachments = emptyList(),
                notifyAudience = true
            )
            _isBusy.value = false
            _feedbackMessage.value = "تم نشر منشورات تجريبية في القسم"
        }
    }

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
        viewModelScope.launch {
            _isBusy.value = true
            val res = saveCourseScheduleUseCase(
                actor = profile.value,
                existingId = existingId,
                collegeId = collegeId,
                departmentId = departmentId,
                majorId = majorId,
                groupId = groupId,
                academicYear = academicYear,
                dayOfWeek = dayOfWeek,
                startTime = startTime,
                endTime = endTime,
                courseCode = courseCode,
                courseName = courseName,
                instructorName = instructorName,
                room = room,
                sessionType = sessionType,
                academicTerm = academicTerm,
                notes = notes
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = if (existingId.isNullOrBlank()) "تمت إضافة المقرر إلى الجدول" else "تم تحديث المقرر في الجدول"
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ الحصة الدراسية"
            }
        }
    }

    fun deleteScheduleEntry(entry: CourseScheduleEntry) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = deleteCourseScheduleUseCase(profile.value, entry)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تمت أرشفة المقرر من الجدول"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر أرشفة المقرر"
            }
        }
    }

    fun seedSampleSchedule() {
        val current = profile.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            _feedbackMessage.value = "ليست لديك صلاحية تهيئة جدول هذا القسم."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = scheduleRepository.seedInitialScheduleIfEmpty(current.uid, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تم التحقق من بيانات الجدول الأسبوعي"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تهيئة الجدول"
            }
        }
    }

    fun seedSampleAnnouncements() {
        val current = profile.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            _feedbackMessage.value = "ليست لديك صلاحية تهيئة إعلانات هذا القسم."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = postRepository.seedInitialAnnouncementsIfEmpty(current.uid, current.displayName, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تمت تهيئة إعلانات القسم بنجاح"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تهيئة الإعلانات"
            }
        }
    }

    fun saveRegulation(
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
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val actor = profile.value
                val trimmedUrl = pdfUrl.trim()
                val isLocalPdf = trimmedUrl.startsWith("content://", ignoreCase = true)

                var finalPdfUrl = trimmedUrl
                var finalSizeBytes = fileSizeBytes
                var finalFileName = fileName
                var preallocatedId: String? = null

                if (isLocalPdf) {
                    if (scope == RegulationScope.UNIVERSITY && !actor.isSystemAdmin) {
                        _feedbackMessage.value = "نشر لوائح الجامعة متاح لمشرف النظام فقط."
                        return@launch
                    }
                    if (scope == RegulationScope.DEPARTMENT && !actor.canManageDepartmentContentIn(departmentId)) {
                        _feedbackMessage.value = "ليست لديك صلاحية إدارة لوائح هذا القسم."
                        return@launch
                    }
                    if (title.trim().length !in 3..180) {
                        _feedbackMessage.value = "يرجى إدخال عنوان واضح للائحة (3 أحرف على الأقل)."
                        return@launch
                    }
                    if (description.trim().length !in 5..600) {
                        _feedbackMessage.value = "يرجى إدخال وصف موجز للائحة (5 أحرف على الأقل)."
                        return@launch
                    }
                    if (documentCode.trim().isBlank()) {
                        _feedbackMessage.value = "يرجى إدخال رمز الوثيقة (مثال: REG-CS-01)."
                        return@launch
                    }

                    val targetId = existingId?.takeIf { it.isNotBlank() }
                        ?: regulationRepository.allocateRegulationId()
                    preallocatedId = targetId
                    val targetDept = if (scope == RegulationScope.UNIVERSITY) "" else departmentId
                    val sourceName = fileName.trim().ifBlank { "${documentCode.trim().lowercase()}.pdf" }

                    _uploadProgress.value = UploadProgressState(
                        isUploading = true,
                        progress = 0f,
                        statusLabel = "جارٍ رفع ملف اللائحة ($sourceName)...",
                        completedFiles = 0,
                        totalFiles = 1
                    )
                    val uploadRes = cloudStorageRepository.uploadRegulationPdf(
                        localUriString = trimmedUrl,
                        scope = scope,
                        departmentId = targetDept,
                        regulationId = targetId,
                        originalFileName = sourceName,
                        onProgress = { fraction ->
                            _uploadProgress.value = UploadProgressState(
                                isUploading = true,
                                progress = fraction,
                                statusLabel = "جارٍ رفع ملف اللائحة ($sourceName)...",
                                completedFiles = 0,
                                totalFiles = 1
                            )
                        }
                    )
                    val uploaded = uploadRes.getOrElse { err ->
                        _feedbackMessage.value = err.localizedMessage ?: "تعذر رفع ملف اللائحة PDF إلى السحابة."
                        return@launch
                    }
                    finalPdfUrl = uploaded.downloadUrl
                    finalSizeBytes = uploaded.sizeBytes
                    finalFileName = fileName.trim().ifBlank { uploaded.sanitizedFileName }
                    _uploadProgress.value = UploadProgressState(
                        isUploading = true,
                        progress = 1f,
                        statusLabel = "جارٍ حفظ بيانات اللائحة...",
                        completedFiles = 1,
                        totalFiles = 1
                    )
                }

                val res = saveRegulationUseCase(
                    actor = actor,
                    existingId = existingId,
                    title = title,
                    description = description,
                    documentCode = documentCode,
                    scope = scope,
                    collegeId = collegeId,
                    departmentId = departmentId,
                    academicLevel = academicLevel,
                    versionLabel = versionLabel,
                    fileName = finalFileName,
                    fileSizeBytes = finalSizeBytes,
                    pdfUrl = finalPdfUrl,
                    articleHighlights = articleHighlights,
                    preallocatedId = preallocatedId
                )
                res.onSuccess {
                    _feedbackMessage.value = if (existingId.isNullOrBlank()) {
                        if (isLocalPdf) "تم رفع ملف PDF وحفظ اللائحة بنجاح" else "تمت إضافة اللائحة بنجاح"
                    } else {
                        if (isLocalPdf) "تم رفع ملف PDF وتحديث اللائحة بنجاح" else "تم تحديث اللائحة"
                    }
                    onSaved()
                }.onFailure { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ اللائحة"
                }
            } finally {
                _uploadProgress.value = UploadProgressState()
                _isBusy.value = false
            }
        }
    }

    fun deleteRegulation(regulation: RegulationDocument) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = deleteRegulationUseCase(profile.value, regulation)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تمت أرشفة اللائحة بنجاح"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر أرشفة اللائحة"
            }
        }
    }

    fun trackRegulationOpened(regulation: RegulationDocument, actionType: String) {
        viewModelScope.launch {
            recordRegulationOpenedUseCase(profile.value, regulation, actionType)
        }
    }

    fun seedSampleRegulations() {
        val current = profile.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            _feedbackMessage.value = "ليست لديك صلاحية تهيئة لوائح هذا القسم."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = regulationRepository.seedInitialRegulationsIfEmpty(current.uid, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = if (scopedDept == null) {
                    "تمت تهيئة لوائح الجامعة والقسم بنجاح"
                } else {
                    "تمت تهيئة لوائح القسم بنجاح"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تهيئة اللوائح"
            }
        }
    }

    fun toggleTaskCompleted(task: AcademicTask, completed: Boolean) {
        viewModelScope.launch {
            val res = toggleTaskCompletionUseCase(profile.value.uid, task.id, completed)
            res.onSuccess {
                _feedbackMessage.value = if (completed) {
                    "تم تحديد «${task.title}» كمكتملة"
                } else {
                    "تمت إعادة فتح «${task.title}»"
                }
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تحديث حالة المهمة"
            }
        }
    }

    fun saveTask(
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
        notifyAudience: Boolean = true,
        onSaved: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = saveAcademicTaskUseCase(
                actor = profile.value,
                existingId = existingId,
                title = title,
                description = description,
                courseCode = courseCode,
                courseName = courseName,
                taskType = taskType,
                priority = priority,
                collegeId = collegeId,
                departmentId = departmentId,
                majorId = majorId,
                groupId = groupId,
                academicYear = academicYear,
                dueAtMillis = dueAtMillis,
                points = points,
                instructorName = instructorName,
                submissionMethod = submissionMethod,
                notifyAudience = notifyAudience
            )
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = when {
                    existingId.isNullOrBlank() && notifyAudience -> "تمت إضافة المهمة وإرسال التنبيه للطلاب"
                    existingId.isNullOrBlank() -> "تمت إضافة المهمة بنجاح"
                    notifyAudience -> "تم تحديث المهمة وإرسال التنبيه للطلاب"
                    else -> "تم تحديث المهمة"
                }
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ المهمة"
            }
        }
    }

    fun deleteTask(task: AcademicTask) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = deleteAcademicTaskUseCase(profile.value, task)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تمت أرشفة المهمة بنجاح"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر أرشفة المهمة"
            }
        }
    }

    fun buildRoleScopedCsvReport(): Pair<String, String> {
        val current = profile.value
        val users = (managedUsersState.value as? UiState.Success)?.data.orEmpty()
        val posts = (postsState.value as? UiState.Success)?.data.orEmpty()
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val schedules = (schedulesState.value as? UiState.Success)?.data.orEmpty()
        val regulations = (regulationsState.value as? UiState.Success)?.data.orEmpty()
        val completedTaskIds = tasks.filter { it.completed }.map { it.id }.toSet()
        val csvContent = GovernanceReportExporter.buildRoleScopedCsv(
            actor = current,
            departments = departments.value,
            users = users,
            posts = posts,
            tasks = tasks,
            schedules = schedules,
            regulations = regulations,
            completedTaskIds = completedTaskIds
        )
        val fileName = "academic_report_${current.role.name.lowercase()}.csv"
        return fileName to csvContent
    }

    fun exportCsvToUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val (_, csvContent) = buildRoleScopedCsvReport()
            val writeResult = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csvContent.toByteArray(Charsets.UTF_8))
                        out.flush()
                    } ?: error("تعذر فتح ملف التصدير")
                }
            }
            writeResult.onSuccess {
                _feedbackMessage.value = "تم تصدير التقرير بصيغة CSV الخالية من البيانات الحساسة بنجاح"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر حفظ ملف التقرير CSV"
            }
        }
    }

    fun seedSampleTasks() {
        val current = profile.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            _feedbackMessage.value = "ليست لديك صلاحية تهيئة مهام هذا القسم."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val res = taskRepository.seedInitialTasksIfEmpty(current.uid, current.displayName, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                _feedbackMessage.value = "تمت تهيئة المهام والمواعيد الأكاديمية بنجاح"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تهيئة المهام"
            }
        }
    }

    fun signOut() {
        viewModelScope.launch {
            authRepository.signOut()
        }
    }

    companion object {
        private const val TAG = "MainPortalVM"
    }
}
