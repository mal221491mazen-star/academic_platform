package com.example.features.regulations.controller

import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.RegulationScope
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.features.regulations.model.RegulationDocument
import com.example.features.regulations.model.RegulationsModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class RegulationsController(
    private val profileFlow: StateFlow<UserProfile>,
    private val selectedDeptIdFlow: StateFlow<String>,
    private val departmentsFlow: StateFlow<List<Department>>,
    private val regulationsModel: RegulationsModel,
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

    val regulationsState: StateFlow<UiState<List<RegulationDocument>>> = profileFlow
        .flatMapLatest { currentProfile ->
            when {
                currentProfile.isSystemAdmin -> regulationsModel.observeAllRegulations()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember ->
                    regulationsModel.observeRegulationsForDepartmentHead(currentProfile.assignedDepartmentIds)
                else -> regulationsModel.observeRegulationsForStudent(currentProfile.departmentId)
            }
        }
        .map<List<RegulationDocument>, UiState<List<RegulationDocument>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing regulations", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل اللوائح الأكاديمية."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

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
        controllerScope.launch {
            _isBusy.value = true
            try {
                val isLocalPdf = pdfUrl.trim().startsWith("content://", ignoreCase = true)
                val res = regulationsModel.saveRegulationWithPolicy(
                    actor = profileFlow.value,
                    existingId = existingId,
                    title = title,
                    description = description,
                    documentCode = documentCode,
                    scope = scope,
                    collegeId = collegeId,
                    departmentId = departmentId,
                    academicLevel = academicLevel,
                    versionLabel = versionLabel,
                    fileName = fileName,
                    fileSizeBytes = fileSizeBytes,
                    pdfUrl = pdfUrl,
                    articleHighlights = articleHighlights,
                    onUploadProgress = { _uploadProgress.value = it }
                )
                res.onSuccess {
                    onFeedback(
                        if (existingId.isNullOrBlank()) {
                            if (isLocalPdf) "تم رفع ملف PDF وحفظ اللائحة بنجاح" else "تمت إضافة اللائحة بنجاح"
                        } else {
                            if (isLocalPdf) "تم رفع ملف PDF وتحديث اللائحة بنجاح" else "تم تحديث اللائحة"
                        }
                    )
                    onSaved()
                }.onFailure { err ->
                    onFeedback(err.localizedMessage ?: "تعذر حفظ اللائحة")
                }
            } finally {
                _uploadProgress.value = UploadProgressState()
                _isBusy.value = false
            }
        }
    }

    fun deleteRegulation(regulation: RegulationDocument) {
        controllerScope.launch {
            _isBusy.value = true
            val res = regulationsModel.deleteRegulation(profileFlow.value, regulation)
            _isBusy.value = false
            res.onSuccess {
                onFeedback("تمت أرشفة اللائحة بنجاح")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر أرشفة اللائحة")
            }
        }
    }

    fun trackRegulationOpened(regulation: RegulationDocument, actionType: String) {
        controllerScope.launch {
            regulationsModel.recordRegulationOpened(profileFlow.value, regulation, actionType)
        }
    }

    fun seedSampleRegulations() {
        val current = profileFlow.value
        val scopedDept = if (current.isSystemAdmin) null else resolveActiveManagementDepartmentId(current)
        if (!current.canManageDepartment(scopedDept ?: resolveActiveManagementDepartmentId(current))) {
            onFeedback("ليست لديك صلاحية تهيئة لوائح هذا القسم.")
            return
        }
        controllerScope.launch {
            _isBusy.value = true
            val res = regulationsModel.seedInitialRegulationsIfEmpty(current.uid, scopedDept)
            _isBusy.value = false
            res.onSuccess {
                onFeedback(
                    if (scopedDept == null) {
                        "تمت تهيئة لوائح الجامعة والقسم بنجاح"
                    } else {
                        "تمت تهيئة لوائح القسم بنجاح"
                    }
                )
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر تهيئة اللوائح")
            }
        }
    }

    companion object {
        private const val TAG = "RegulationsController"
    }
}
