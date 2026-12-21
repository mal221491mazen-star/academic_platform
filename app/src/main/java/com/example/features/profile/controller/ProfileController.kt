package com.example.features.profile.controller

import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AcademicYear
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.features.profile.model.ProfileModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileController(
    private val profileFlow: StateFlow<UserProfile>,
    private val profileModel: ProfileModel,
    private val onFeedback: (String) -> Unit
) : MvcController() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val myAffiliationRequestsState: StateFlow<UiState<List<AffiliationChangeRequest>>> = profileFlow
        .flatMapLatest { current ->
            if (current.isStaff || current.isFacultyMember) flowOf(emptyList())
            else profileModel.observeMyAffiliationChangeRequests(current.uid)
        }
        .map<List<AffiliationChangeRequest>, UiState<List<AffiliationChangeRequest>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing my affiliation requests", root)
            emit(UiState.Success(emptyList()))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    fun toggleNotificationsEnabled(enabled: Boolean) {
        controllerScope.launch {
            val res = profileModel.updateNotificationsEnabled(profileFlow.value.uid, enabled)
            res.onSuccess {
                onFeedback(if (enabled) "تم تفعيل استلام تنبيهات القسم" else "تم إيقاف تنبيهات القسم")
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر حفظ إعداد التنبيهات")
            }
        }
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
        controllerScope.launch {
            _isBusy.value = true
            val res = profileModel.submitAffiliationChangeRequest(
                actor = profileFlow.value,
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
                onFeedback("تم إرسال طلب تعديل الانتساب للمراجعة الإدارية")
                onSubmitted()
            }.onFailure { err ->
                onFeedback(err.localizedMessage ?: "تعذر إرسال طلب تعديل الانتساب")
            }
        }
    }

    fun signOut() {
        controllerScope.launch {
            profileModel.signOut(profileFlow.value.uid)
        }
    }

    companion object {
        private const val TAG = "ProfileController"
    }
}
