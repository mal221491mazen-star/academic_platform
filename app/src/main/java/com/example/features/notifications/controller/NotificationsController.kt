package com.example.features.notifications.controller

import android.content.Context
import android.util.Log
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.NotificationDispatchLog
import com.example.core.model.TargetedNotification
import com.example.core.model.UserProfile
import com.example.core.mvc.MvcController
import com.example.core.mvc.UiState
import com.example.core.notifications.AcademicNotificationHelper
import com.example.features.notifications.model.NotificationsModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsController(
    private val profileFlow: StateFlow<UserProfile>,
    private val selectedDeptIdFlow: StateFlow<String>,
    private val notificationsModel: NotificationsModel,
    private val onFeedback: (String) -> Unit
) : MvcController() {

    private val seenNotificationIds = mutableSetOf<String>()

    private fun resolveStaffScopedDeptId(current: UserProfile, mgmtDeptId: String): String =
        mgmtDeptId.takeIf { it in current.assignedDepartmentIds }
            ?: current.assignedDepartmentIds.firstOrNull().orEmpty()

    val notificationsState: StateFlow<UiState<List<TargetedNotification>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> notificationsModel.observeAllNotifications()
                currentProfile.isDepartmentHead || currentProfile.isDean || currentProfile.isFacultyMember -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else notificationsModel.observeDepartmentNotifications(targetDept)
                }
                else -> notificationsModel.observeNotificationsForStudent(currentProfile)
            }
        }
        .map<List<TargetedNotification>, UiState<List<TargetedNotification>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError(error)
            Log.w(TAG, "Error observing notifications", root)
            emit(UiState.Error(root.localizedMessage ?: "تعذر تحميل التنبيهات."))
        }
        .flowOn(Dispatchers.Default)
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationDispatchesState: StateFlow<UiState<List<NotificationDispatchLog>>> = combine(
        profileFlow,
        selectedDeptIdFlow
    ) { currentProfile, mgmtDeptId -> currentProfile to mgmtDeptId }
        .flatMapLatest { (currentProfile, mgmtDeptId) ->
            when {
                currentProfile.isSystemAdmin -> notificationsModel.observeNotificationDispatches(null)
                currentProfile.isDepartmentHead || currentProfile.isDean -> {
                    val targetDept = resolveStaffScopedDeptId(currentProfile, mgmtDeptId)
                    if (targetDept.isBlank()) flowOf(emptyList())
                    else notificationsModel.observeNotificationDispatches(targetDept)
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
        .stateIn(controllerScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun dispatchDeviceAlertsIfNeeded(
        context: Context,
        notifications: List<TargetedNotification>,
        notificationsEnabled: Boolean
    ) {
        if (!notificationsEnabled || !AcademicNotificationHelper.hasNotificationPermission(context)) return

        val uid = profileFlow.value.uid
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

    fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        controllerScope.launch {
            notificationsModel.markNotificationRead(profileFlow.value.uid, notificationId)
        }
    }

    fun markAllNotificationsRead(notifications: List<TargetedNotification>) {
        val unread = notifications.filter { !it.isRead }
        if (unread.isEmpty()) return
        controllerScope.launch {
            var failed = 0
            unread.forEach { item ->
                val res = notificationsModel.markNotificationRead(profileFlow.value.uid, item.id)
                if (res.isFailure) failed++
            }
            onFeedback(
                if (failed == 0) {
                    "تم تحديد جميع التنبيهات كمقروءة"
                } else {
                    "تعذر تحديد $failed تنبيهات كمقروءة"
                }
            )
        }
    }

    companion object {
        private const val TAG = "NotificationsCtrl"
    }
}
