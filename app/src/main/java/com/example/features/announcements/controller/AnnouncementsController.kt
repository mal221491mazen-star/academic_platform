package com.example.features.announcements.controller

import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.AnnouncementType
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.PostAttachment
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.StudentRosterEntry
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.features.announcements.model.AnnouncementsModel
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
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class AnnouncementsController(
    private val profileFlow: StateFlow<UserProfile>,
    private val selectedDeptIdFlow: StateFlow<String>,
    private val departmentsFlow: StateFlow<List<Department>>,
    private val majorsFlow: StateFlow<List<Major>>,
    private val approvedUsersProvider: () -> List<UserProfile>,
    private val departmentRosterProvider: () -> List<StudentRosterEntry>,
    private val announcementsModel: AnnouncementsModel,
    private val onFeedback: (String) -> Unit
) : MvcController() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<PostCategory?>(null)
    val selectedCategory: StateFlow<PostCategory?> = _selectedCategory.asStateFlow()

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

    val postsState: StateFlow<UiState<List<AcademicPost>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> announcementsModel.observeAllPosts()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else announcementsModel.observeDepartmentPosts(targetDept)
                }
                else -> announcementsModel.observePublishedPostsForStudent(currentProfile)
            }
        }
        .map<List<AcademicPost>, UiState<List<AcademicPost>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing posts", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل المنشورات."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val announcementsState: StateFlow<UiState<List<AcademicPost>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            announcementsModel.observeRecentAnnouncements(currentProfile, mgmtDeptId)
        }
        .map<List<AcademicPost>, UiState<List<AcademicPost>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing announcements", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل إعلانات القسم."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategoryFilter(category: PostCategory?) {
        _selectedCategory.value = category
    }

    fun estimateAudienceCount(
        scope: AcademicPostScope,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        isSharedCourse: Boolean
    ): Int = AcademicPost.estimateTargetAudienceCount(
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = academicYear,
        approvedUsers = approvedUsersProvider(),
        roster = departmentRosterProvider(),
        scope = scope,
        isSharedCourse = isSharedCourse
    )

    fun resolvePostForNotification(
        postId: String,
        onResult: (AcademicPost?) -> Unit
    ) {
        if (postId.isBlank()) {
            onResult(null)
            return
        }
        controllerScope.launch {
            val result = announcementsModel.getPostById(postId)
            onResult(result.getOrNull())
        }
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
        controllerScope.launch {
            _isBusy.value = true
            try {
                val hasLocalAttachments = attachments.any {
                    it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
                }
                val result = announcementsModel.savePostWithPolicy(
                    actor = profileFlow.value,
                    existingPost = existingPost,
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
                    onUploadProgress = { _uploadProgress.value = it }
                )
                result.onSuccess { postId ->
                    onFeedback(
                        when (status) {
                            PostStatus.PUBLISHED -> when {
                                hasLocalAttachments && notifyAudience -> "تم نشر المنشور ورفع المرفقات وإرسال التنبيه للجمهور المستهدف"
                                hasLocalAttachments -> "تم نشر المنشور ورفع المرفقات بنجاح"
                                notifyAudience -> "تم نشر المنشور وإرسال التنبيه للجمهور المستهدف"
                                else -> "تم نشر المنشور بنجاح"
                            }
                            PostStatus.DRAFT -> if (hasLocalAttachments) "تم حفظ المسودة ورفع المرفقات" else "تم حفظ المسودة"
                            else -> "تم تحديث المنشور"
                        }
                    )
                    onSaved(postId)
                }.onFailure { err ->
                    onFeedback(err.localizedMessage ?: "تعذر حفظ المنشور")
                }
            } finally {
                _uploadProgress.value = UploadProgressState()
                _isBusy.value = false
            }
        }
    }

    fun toggleAnnouncementPinned(post: AcademicPost, pinned: Boolean) {
        controllerScope.launch {
            _isBusy.value = true
            val res = announcementsModel.toggleAnnouncementPin(profileFlow.value, post, pinned)
            _isBusy.value = false
            res.onSuccess {
                onFeedback(if (pinned) "تم تثبيت الإعلان أعلى اللوحة" else "تم إلغاء تثبيت الإعلان")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث حالة التثبيت")
            }
        }
    }

    fun changePostStatus(post: AcademicPost, newStatus: PostStatus, sendNotification: Boolean = false) {
        controllerScope.launch {
            _isBusy.value = true
            val res = announcementsModel.changePostStatus(profileFlow.value, post, newStatus, sendNotification)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تم تحديث حالة المنشور إلى ${newStatus.arabicLabel}")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث الحالة")
            }
        }
    }

    fun seedSampleAnnouncements() {
        val current = profileFlow.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            onFeedback("ليست لديك صلاحية تهيئة إعلانات هذا القسم.")
            return
        }
        controllerScope.launch {
            _isBusy.value = true
            val res = announcementsModel.seedInitialAnnouncementsIfEmpty(current.uid, current.displayName, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تمت تهيئة إعلانات القسم بنجاح")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تهيئة الإعلانات")
            }
        }
    }

    fun seedSampleDepartmentPosts() {
        val current = profileFlow.value
        val deptId = resolveActiveManagementDepartmentId(current)
        val dept = departmentsFlow.value.firstOrNull { it.id == deptId }
        val collegeId = dept?.collegeId ?: current.collegeId.ifBlank { "col_eng" }
        val majorId = majorsFlow.value.firstOrNull { it.departmentId == deptId }?.id.orEmpty()

        controllerScope.launch {
            _isBusy.value = true
            val res = announcementsModel.seedSampleDepartmentPosts(
                actor = current,
                departmentId = deptId,
                deptName = dept?.nameAr.orEmpty(),
                collegeId = collegeId,
                firstMajorId = majorId
            )
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تم نشر منشورات تجريبية في القسم")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "ليست لديك صلاحية النشر في هذا القسم.")
            }
        }
    }

    companion object {
        private const val TAG = "AnnouncementsCtrl"
    }
}
