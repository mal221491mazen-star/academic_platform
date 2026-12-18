package com.example.features.tasks.controller

import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.PostAttachment
import com.example.core.model.StudentRosterEntry
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.features.tasks.model.AcademicTask
import com.example.features.tasks.model.AcademicTaskType
import com.example.features.tasks.model.TaskPriority
import com.example.features.tasks.model.TasksModel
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
class TasksController(
    private val profileFlow: StateFlow<UserProfile>,
    private val selectedDeptIdFlow: StateFlow<String>,
    private val departmentsFlow: StateFlow<List<Department>>,
    private val approvedUsersProvider: () -> List<UserProfile>,
    private val departmentRosterProvider: () -> List<StudentRosterEntry>,
    private val tasksModel: TasksModel,
    private val onFeedback: (String) -> Unit
) : MvcController() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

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

    val tasksState: StateFlow<UiState<List<AcademicTask>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> tasksModel.observeAllTasks()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else tasksModel.observeDepartmentTasks(targetDept)
                }
                else -> tasksModel.observeTasksForStudent(currentProfile)
            }
        }
        .map<List<AcademicTask>, UiState<List<AcademicTask>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing tasks", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل المهام الأكاديمية."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun estimateAudienceCount(
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear
    ): Int = AcademicPost.estimateTargetAudienceCount(
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = academicYear,
        approvedUsers = approvedUsersProvider(),
        roster = departmentRosterProvider()
    )

    fun toggleTaskCompleted(task: AcademicTask, completed: Boolean) {
        controllerScope.launch {
            val res = tasksModel.toggleTaskCompleted(profileFlow.value.uid, task.id, completed)
            res.onSuccess {
                onFeedback(
                    if (completed) "تم تحديد «${task.title}» كمكتملة"
                    else "تمت إعادة فتح «${task.title}»"
                )
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تحديث حالة المهمة")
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
        attachments: List<PostAttachment> = emptyList(),
        notifyAudience: Boolean = true,
        onSaved: () -> Unit
    ) {
        controllerScope.launch {
            _isBusy.value = true
            try {
                val hasLocalFiles = attachments.any {
                    it.urlOrReference.trim().startsWith("content://", ignoreCase = true)
                }
                val res = tasksModel.saveTaskWithPolicy(
                    actor = profileFlow.value,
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
                    attachments = attachments,
                    notifyAudience = notifyAudience,
                    onUploadProgress = { _uploadProgress.value = it }
                )
                res.onSuccess {
                    onFeedback(
                        when {
                            existingId.isNullOrBlank() && hasLocalFiles && notifyAudience ->
                                "تم رفع المرفقات وإضافة المهمة وإرسال التنبيه"
                            existingId.isNullOrBlank() && notifyAudience ->
                                "تمت إضافة المهمة وإرسال التنبيه للطلاب"
                            existingId.isNullOrBlank() ->
                                "تمت إضافة المهمة بنجاح"
                            hasLocalFiles ->
                                "تم رفع المرفقات وتحديث المهمة بنجاح"
                            notifyAudience ->
                                "تم تحديث المهمة وإرسال التنبيه للطلاب"
                            else -> "تم تحديث المهمة"
                        }
                    )
                    onSaved()
                }.onFailure { err ->
                    onFeedback(err.localizedMessage ?: "تعذر حفظ المهمة")
                }
            } finally {
                _uploadProgress.value = UploadProgressState()
                _isBusy.value = false
            }
        }
    }

    fun deleteTask(task: AcademicTask) {
        controllerScope.launch {
            _isBusy.value = true
            val res = tasksModel.deleteTask(profileFlow.value, task)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تمت أرشفة المهمة بنجاح")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر أرشفة المهمة")
            }
        }
    }

    fun seedSampleTasks() {
        val current = profileFlow.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            onFeedback("ليست لديك صلاحية تهيئة مهام هذا القسم.")
            return
        }
        controllerScope.launch {
            _isBusy.value = true
            val res = tasksModel.seedInitialTasksIfEmpty(current.uid, current.displayName, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تمت تهيئة المهام والمواعيد الأكاديمية بنجاح")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تهيئة المهام")
            }
        }
    }

    companion object {
        private const val TAG = "TasksController"
    }
}
