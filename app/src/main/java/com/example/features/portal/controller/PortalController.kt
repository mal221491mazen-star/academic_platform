package com.example.features.portal.controller

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicPost
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.features.portal.model.GovernanceReportExporter
import com.example.features.portal.model.PortalModel
import com.example.features.regulations.model.RegulationDocument
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.tasks.model.AcademicTask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.nio.charset.StandardCharsets

class PortalController(
    initialProfile: UserProfile,
    private val portalModel: PortalModel
) : MvcController() {

    private val _selectedManagementDeptId = MutableStateFlow(
        initialProfile.assignedDepartmentIds.firstOrNull() ?: initialProfile.departmentId
    )
    val selectedManagementDeptId: StateFlow<String> = _selectedManagementDeptId.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val profile: StateFlow<UserProfile> = portalModel.observeUserProfile(initialProfile.uid)
        .map { it ?: initialProfile }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing user profile", root)
            emit(initialProfile)
        }
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), initialProfile)

    val colleges: StateFlow<List<College>> = portalModel.observeColleges()
        .catch { error ->
            Log.w(TAG, "Error observing colleges", unwrapFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val departments: StateFlow<List<Department>> = portalModel.observeDepartments()
        .catch { error ->
            Log.w(TAG, "Error observing departments", unwrapFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val majors: StateFlow<List<Major>> = portalModel.observeMajors()
        .catch { error ->
            Log.w(TAG, "Error observing majors", unwrapFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyGroups: StateFlow<List<StudyGroup>> = portalModel.observeStudyGroups()
        .catch { error ->
            Log.w(TAG, "Error observing study groups", unwrapFirestoreError(error))
            emit(emptyList())
        }
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun selectManagementDepartment(departmentId: String) {
        _selectedManagementDeptId.value = departmentId
    }

    fun showFeedback(message: String) {
        _feedbackMessage.value = message
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun exportCsvToUri(
        context: Context,
        uri: Uri,
        users: List<UserProfile>,
        posts: List<AcademicPost>,
        tasks: List<AcademicTask>,
        schedules: List<CourseScheduleEntry>,
        regulations: List<RegulationDocument>
    ) {
        val currentProfile = profile.value
        val completedIds = tasks
            .filter { it.completed }
            .map { it.id }
            .toSet()
        controllerScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = GovernanceReportExporter.buildRoleScopedCsv(
                        actor = currentProfile,
                        departments = departments.value,
                        users = users,
                        posts = posts,
                        tasks = tasks,
                        schedules = schedules,
                        regulations = regulations,
                        completedTaskIds = completedIds
                    )
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(StandardCharsets.UTF_8))
                        out.flush()
                    } ?: error("تعذر فتح ملف التصدير للكتابة.")
                }
            }
            result.onSuccess {
                _feedbackMessage.value = "تم تصدير التقرير بصيغة CSV بنجاح"
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "تعذر تصدير التقرير"
            }
        }
    }

    companion object {
        private const val TAG = "PortalController"
    }
}
