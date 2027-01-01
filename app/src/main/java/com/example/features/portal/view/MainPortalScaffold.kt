package com.example.features.portal.view

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.AppContainer
import com.example.R
import com.example.core.config.NetworkConnectivityObserver
import kotlinx.coroutines.launch
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AuthUserSession
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.TargetedNotification
import com.example.core.model.UserProfile
import com.example.core.model.VerificationStatus
import com.example.core.model.WeekdayArabic
import com.example.core.mvc.UiState
import com.example.core.mvc.rememberMvcController
import com.example.core.notifications.AcademicNotificationHelper
import com.example.core.notifications.TaskReminderItem
import com.example.core.preferences.ThemePreference
import com.example.core.preferences.UserPreferencesState
import com.example.core.ui.PortalTab
import com.example.features.announcements.controller.AnnouncementsController
import com.example.features.announcements.view.AnnouncementBoardComposerScreen
import com.example.features.announcements.view.AnnouncementFeedScreen
import com.example.features.announcements.view.PostDetailScreen
import com.example.features.announcements.view.PostEditorScreen
import com.example.features.governance.controller.GovernanceController
import com.example.features.governance.view.AdminManagementScreen
import com.example.features.governance.view.DeanDashboardScreen
import com.example.features.governance.view.RoleAssignmentDialog
import com.example.features.governance.view.StudentImportScreen
import com.example.features.notifications.controller.NotificationsController
import com.example.features.notifications.view.NotificationsScreen
import com.example.features.portal.controller.PortalController
import com.example.features.profile.controller.ProfileController
import com.example.features.profile.view.ProfileScreen
import com.example.features.regulations.controller.RegulationsController
import com.example.features.regulations.view.RegulationsScreen
import com.example.features.schedule.controller.ScheduleController
import com.example.features.schedule.view.ScheduleImportScreen
import com.example.features.schedule.view.ScheduleScreen
import com.example.features.tasks.controller.TasksController
import com.example.features.tasks.view.TasksScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPortalHost(
    session: AuthUserSession,
    initialProfile: UserProfile,
    appContainer: AppContainer,
    initialPostIdToOpen: String? = null,
    onConsumedInitialPost: () -> Unit = {},
    initialTaskIdToOpen: String? = null,
    onConsumedInitialTask: () -> Unit = {},
    initialNotificationIdToMarkRead: String? = null,
    onConsumedInitialNotification: () -> Unit = {},
    initialTabToOpen: PortalTab? = null,
    onConsumedInitialTab: () -> Unit = {}
) {
    val controllerKey = "${initialProfile.uid}_${initialProfile.role.name}"

    val portalController = rememberMvcController("portal_$controllerKey") {
        PortalController(
            initialProfile = initialProfile,
            portalModel = appContainer.portalModel
        )
    }

    val notificationsController = rememberMvcController("notifications_$controllerKey") {
        NotificationsController(
            profileFlow = portalController.profile,
            selectedDeptIdFlow = portalController.selectedManagementDeptId,
            notificationsModel = appContainer.notificationsModel,
            onFeedback = portalController::showFeedback
        )
    }

    val governanceController = rememberMvcController("governance_$controllerKey") {
        GovernanceController(
            profileFlow = portalController.profile,
            selectedDeptIdFlow = portalController.selectedManagementDeptId,
            departmentsFlow = portalController.departments,
            majorsFlow = portalController.majors,
            studyGroupsFlow = portalController.studyGroups,
            governanceModel = appContainer.governanceModel,
            onFeedback = portalController::showFeedback
        )
    }

    val announcementsController = rememberMvcController("announcements_$controllerKey") {
        AnnouncementsController(
            profileFlow = portalController.profile,
            selectedDeptIdFlow = portalController.selectedManagementDeptId,
            departmentsFlow = portalController.departments,
            majorsFlow = portalController.majors,
            approvedUsersProvider = { (governanceController.managedUsersState.value as? UiState.Success)?.data.orEmpty() },
            departmentRosterProvider = { (governanceController.departmentRosterState.value as? UiState.Success)?.data.orEmpty() },
            announcementsModel = appContainer.announcementsModel,
            onFeedback = portalController::showFeedback
        )
    }

    val tasksController = rememberMvcController("tasks_$controllerKey") {
        TasksController(
            profileFlow = portalController.profile,
            selectedDeptIdFlow = portalController.selectedManagementDeptId,
            departmentsFlow = portalController.departments,
            approvedUsersProvider = { (governanceController.managedUsersState.value as? UiState.Success)?.data.orEmpty() },
            departmentRosterProvider = { (governanceController.departmentRosterState.value as? UiState.Success)?.data.orEmpty() },
            tasksModel = appContainer.tasksModel,
            onFeedback = portalController::showFeedback
        )
    }

    val regulationsController = rememberMvcController("regulations_$controllerKey") {
        RegulationsController(
            profileFlow = portalController.profile,
            selectedDeptIdFlow = portalController.selectedManagementDeptId,
            departmentsFlow = portalController.departments,
            regulationsModel = appContainer.regulationsModel,
            onFeedback = portalController::showFeedback
        )
    }

    val scheduleController = rememberMvcController("schedule_$controllerKey") {
        ScheduleController(
            profileFlow = portalController.profile,
            selectedDeptIdFlow = portalController.selectedManagementDeptId,
            departmentsFlow = portalController.departments,
            majorsFlow = portalController.majors,
            studyGroupsFlow = portalController.studyGroups,
            approvedUsersProvider = { (governanceController.managedUsersState.value as? UiState.Success)?.data.orEmpty() },
            departmentRosterProvider = { (governanceController.departmentRosterState.value as? UiState.Success)?.data.orEmpty() },
            scheduleModel = appContainer.scheduleModel,
            onFeedback = portalController::showFeedback
        )
    }

    val profileController = rememberMvcController("profile_$controllerKey") {
        ProfileController(
            profileFlow = portalController.profile,
            profileModel = appContainer.profileModel,
            onFeedback = portalController::showFeedback
        )
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val profile by portalController.profile.collectAsStateWithLifecycle()
    val colleges by portalController.colleges.collectAsStateWithLifecycle()
    val departments by portalController.departments.collectAsStateWithLifecycle()
    val majors by portalController.majors.collectAsStateWithLifecycle()
    val studyGroups by portalController.studyGroups.collectAsStateWithLifecycle()
    val selectedDeptId by portalController.selectedManagementDeptId.collectAsStateWithLifecycle()
    val feedbackMessage by portalController.feedbackMessage.collectAsStateWithLifecycle()

    val postsState by announcementsController.postsState.collectAsStateWithLifecycle()
    val announcementsState by announcementsController.announcementsState.collectAsStateWithLifecycle()
    val announcementsBusy by announcementsController.isBusy.collectAsStateWithLifecycle()
    val announcementsUploadProgress by announcementsController.uploadProgress.collectAsStateWithLifecycle()

    val schedulesState by scheduleController.schedulesState.collectAsStateWithLifecycle()
    val scheduleExceptionsState by scheduleController.scheduleExceptionsState.collectAsStateWithLifecycle()
    val scheduleImportUiState by scheduleController.scheduleImportUiState.collectAsStateWithLifecycle()
    val scheduleBusy by scheduleController.isBusy.collectAsStateWithLifecycle()

    val regulationsState by regulationsController.regulationsState.collectAsStateWithLifecycle()
    val regulationsBusy by regulationsController.isBusy.collectAsStateWithLifecycle()
    val regulationsUploadProgress by regulationsController.uploadProgress.collectAsStateWithLifecycle()

    val tasksState by tasksController.tasksState.collectAsStateWithLifecycle()
    val tasksBusy by tasksController.isBusy.collectAsStateWithLifecycle()
    val tasksUploadProgress by tasksController.uploadProgress.collectAsStateWithLifecycle()
    val isOnline by remember(context) {
        NetworkConnectivityObserver.observeIsOnline(context)
    }.collectAsStateWithLifecycle(initialValue = true)
    val coroutineScope = rememberCoroutineScope()
    var isSeedingSampleData by remember { mutableStateOf(false) }

    val notificationsState by notificationsController.notificationsState.collectAsStateWithLifecycle()
    val notificationDispatchesState by notificationsController.notificationDispatchesState.collectAsStateWithLifecycle()

    val managedUsersState by governanceController.managedUsersState.collectAsStateWithLifecycle()
    val departmentRosterState by governanceController.departmentRosterState.collectAsStateWithLifecycle()
    val affiliationRequestsState by governanceController.affiliationRequestsState.collectAsStateWithLifecycle()
    val importBatchesState by governanceController.importBatchesState.collectAsStateWithLifecycle()
    val auditLogsState by governanceController.auditLogsState.collectAsStateWithLifecycle()
    val studentImportUiState by governanceController.studentImportUiState.collectAsStateWithLifecycle()
    val governanceBusy by governanceController.isBusy.collectAsStateWithLifecycle()

    val myAffiliationRequestsState by profileController.myAffiliationRequestsState.collectAsStateWithLifecycle()
    val profileBusy by profileController.isBusy.collectAsStateWithLifecycle()

    val isBusy = announcementsBusy || scheduleBusy || regulationsBusy || tasksBusy || governanceBusy || profileBusy || isSeedingSampleData

    val exportCsvAction: (android.content.Context, Uri) -> Unit = remember(
        portalController,
        managedUsersState,
        postsState,
        tasksState,
        schedulesState,
        regulationsState
    ) {
        { ctx, uri ->
            portalController.exportCsvToUri(
                context = ctx,
                uri = uri,
                users = (managedUsersState as? UiState.Success)?.data.orEmpty(),
                posts = (postsState as? UiState.Success)?.data.orEmpty(),
                tasks = (tasksState as? UiState.Success)?.data.orEmpty(),
                schedules = (schedulesState as? UiState.Success)?.data.orEmpty(),
                regulations = (regulationsState as? UiState.Success)?.data.orEmpty()
            )
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val userPreferences by remember(appContainer, profile.uid) {
        appContainer.userPreferencesStore.observePreferences(profile.uid)
    }.collectAsStateWithLifecycle(initialValue = UserPreferencesState())

    val selectThemeAction: (ThemePreference) -> Unit = remember(appContainer, coroutineScope) {
        { preference ->
            coroutineScope.launch {
                appContainer.userPreferencesStore.setThemePreference(preference)
            }
        }
    }
    val toggleAnnouncementBookmarkAction: (AcademicPost) -> Unit = remember(appContainer, profile.uid, coroutineScope, context) {
        { post ->
            coroutineScope.launch {
                val added = appContainer.userPreferencesStore.toggleAnnouncementBookmark(profile.uid, post.id)
                portalController.showFeedback(
                    context.getString(if (added) R.string.bookmark_added_feedback else R.string.bookmark_removed_feedback)
                )
            }
        }
    }
    val toggleRegulationBookmarkAction: (com.example.features.regulations.model.RegulationDocument) -> Unit = remember(appContainer, profile.uid, coroutineScope, context) {
        { doc ->
            coroutineScope.launch {
                val added = appContainer.userPreferencesStore.toggleRegulationBookmark(profile.uid, doc.id)
                portalController.showFeedback(
                    context.getString(if (added) R.string.bookmark_added_feedback else R.string.bookmark_removed_feedback)
                )
            }
        }
    }

    var currentTab by remember { mutableStateOf(PortalTab.FEED) }
    var openSavedAnnouncementsOnly by remember { mutableStateOf(false) }
    var openSavedRegulationsOnly by remember { mutableStateOf(false) }
    var activeDetailPost by remember { mutableStateOf<AcademicPost?>(null) }
    var isEditingPost by remember { mutableStateOf(false) }
    var isComposingAnnouncement by remember { mutableStateOf(false) }
    var editingTargetPost by remember { mutableStateOf<AcademicPost?>(null) }
    var showNotificationsOverlay by remember { mutableStateOf(false) }
    var showProfileOverlayForStaff by remember { mutableStateOf(false) }
    var showDeanDashboardOverlay by remember { mutableStateOf(false) }
    var showStudentImportOverlay by remember { mutableStateOf(false) }
    var showScheduleImportOverlay by remember { mutableStateOf(false) }
    var deanRoleDialogTarget by remember { mutableStateOf<UserProfile?>(null) }
    var pendingTaskIdForScreen by remember { mutableStateOf<String?>(null) }
    var hasNotificationPermission by remember {
        mutableStateOf(AcademicNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || AcademicNotificationHelper.hasNotificationPermission(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = AcademicNotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val unreadCount = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.isRead } ?: 0
    }
    val pendingStudentsCount = remember(managedUsersState, profile) {
        if (!profile.isStaff) 0
        else (managedUsersState as? UiState.Success)?.data
            ?.count { it.verificationStatus == VerificationStatus.PENDING } ?: 0
    }
    val deptName = remember(departments, profile, selectedDeptId) {
        val id = if (profile.isStaff) {
            selectedDeptId.ifBlank { profile.assignedDepartmentIds.firstOrNull() ?: profile.departmentId }
        } else {
            profile.departmentId
        }
        departments.firstOrNull { it.id == id }?.nameAr.orEmpty()
    }
    val myAffiliationRequests = remember(myAffiliationRequestsState) {
        (myAffiliationRequestsState as? UiState.Success)?.data.orEmpty()
    }
    val todayClassesCount = remember(schedulesState) {
        val today = WeekdayArabic.todayOrSaturday()
        (schedulesState as? UiState.Success)?.data?.count { it.dayOfWeek == today } ?: 0
    }
    val activeTasksCount = remember(tasksState) {
        (tasksState as? UiState.Success)?.data?.count { !it.completed } ?: 0
    }
    val regulationsCount = remember(regulationsState) {
        (regulationsState as? UiState.Success)?.data?.size ?: 0
    }

    LaunchedEffect(profile.uid, profile.notificationsEnabled, hasNotificationPermission) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            profile.uid.isNotBlank() &&
            profile.notificationsEnabled &&
            !hasNotificationPermission &&
            !AcademicNotificationHelper.hasPromptedNotificationPermission(context, profile.uid)
        ) {
            AcademicNotificationHelper.markPromptedNotificationPermission(context, profile.uid)
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(profile.uid, profile.notificationsEnabled) {
        if (profile.uid.isNotBlank()) {
            appContainer.fcmTokenModel.syncCurrentDeviceToken(
                uid = profile.uid,
                notificationsEnabled = profile.notificationsEnabled
            )
        }
    }

    LaunchedEffect(notificationsState, profile.notificationsEnabled, hasNotificationPermission) {
        val list = (notificationsState as? UiState.Success)?.data
        if (list != null) {
            notificationsController.dispatchDeviceAlertsIfNeeded(context, list, profile.notificationsEnabled)
        }
    }

    LaunchedEffect(tasksState, profile.isStaff, profile.notificationsEnabled, hasNotificationPermission) {
        if (!profile.isStaff) {
            val tasks = (tasksState as? UiState.Success)?.data ?: return@LaunchedEffect
            val remindersEnabled = AcademicNotificationHelper.isTaskRemindersEnabled(context) && profile.notificationsEnabled
            AcademicNotificationHelper.sync24HourTaskReminders(
                context = context,
                tasks = tasks.map {
                    TaskReminderItem(
                        id = it.id,
                        title = it.title,
                        courseName = it.courseName,
                        dueAtMillis = it.dueAtMillis,
                        active = it.active,
                        completed = it.completed
                    )
                },
                enabled = remindersEnabled
            )
        }
    }

    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            portalController.clearFeedback()
        }
    }

    LaunchedEffect(initialNotificationIdToMarkRead, profile.uid) {
        if (!initialNotificationIdToMarkRead.isNullOrBlank() && profile.uid.isNotBlank()) {
            notificationsController.markNotificationRead(initialNotificationIdToMarkRead)
            onConsumedInitialNotification()
        }
    }

    LaunchedEffect(initialTaskIdToOpen) {
        if (!initialTaskIdToOpen.isNullOrBlank()) {
            currentTab = PortalTab.TASKS
            pendingTaskIdForScreen = initialTaskIdToOpen
            showNotificationsOverlay = false
            showProfileOverlayForStaff = false
            showDeanDashboardOverlay = false
            showStudentImportOverlay = false
            showScheduleImportOverlay = false
            activeDetailPost = null
            if (initialPostIdToOpen == initialTaskIdToOpen) {
                onConsumedInitialPost()
            }
            onConsumedInitialTask()
        }
    }

    LaunchedEffect(initialPostIdToOpen, postsState, initialTabToOpen, initialTaskIdToOpen) {
        val targetPostId = initialPostIdToOpen?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        if (targetPostId == initialTaskIdToOpen) return@LaunchedEffect
        if (postsState is UiState.Success) {
            val found = (postsState as UiState.Success<List<AcademicPost>>).data
                .firstOrNull { it.id == targetPostId }
            if (found != null && (profile.isStaff || profile.isFacultyMember || found.status == PostStatus.PUBLISHED)) {
                showNotificationsOverlay = false
                showProfileOverlayForStaff = false
                activeDetailPost = found
                onConsumedInitialPost()
            } else if (initialTabToOpen == PortalTab.SCHEDULE || initialTabToOpen == PortalTab.REGULATIONS || initialTabToOpen == PortalTab.TASKS) {
                onConsumedInitialPost()
            } else {
                announcementsController.resolvePostForNotification(targetPostId) { resolved ->
                    if (resolved != null && (profile.isStaff || profile.isFacultyMember || resolved.status == PostStatus.PUBLISHED)) {
                        showNotificationsOverlay = false
                        showProfileOverlayForStaff = false
                        activeDetailPost = resolved
                    } else {
                        portalController.showFeedback("عذرًا، هذا المنشور لم يعد متاحًا حاليًا.")
                    }
                    onConsumedInitialPost()
                }
            }
        }
    }

    LaunchedEffect(initialTabToOpen) {
        if (initialTabToOpen != null) {
            currentTab = initialTabToOpen
            showNotificationsOverlay = false
            showProfileOverlayForStaff = false
            showDeanDashboardOverlay = false
            showStudentImportOverlay = false
            showScheduleImportOverlay = false
            activeDetailPost = null
            onConsumedInitialTab()
        }
    }

    val handleNotificationClick: (TargetedNotification) -> Unit = { notification ->
        notificationsController.markNotificationRead(notification.id)
        val cachedPost = (postsState as? UiState.Success)?.data?.firstOrNull { it.id == notification.postId }
        val isCachedViewable = cachedPost != null && (profile.isStaff || profile.isFacultyMember || cachedPost.status == PostStatus.PUBLISHED)
        when {
            isCachedViewable -> {
                showNotificationsOverlay = false
                activeDetailPost = cachedPost
            }
            notification.category == PostCategory.TASK -> {
                showNotificationsOverlay = false
                activeDetailPost = null
                currentTab = PortalTab.TASKS
                if (notification.postId.isNotBlank()) {
                    pendingTaskIdForScreen = notification.postId
                }
            }
            notification.category == PostCategory.SCHEDULE -> {
                showNotificationsOverlay = false
                activeDetailPost = null
                currentTab = PortalTab.SCHEDULE
            }
            notification.category == PostCategory.REGULATION -> {
                showNotificationsOverlay = false
                activeDetailPost = null
                currentTab = PortalTab.REGULATIONS
            }
            else -> {
                announcementsController.resolvePostForNotification(notification.postId) { resolved ->
                    if (resolved != null && (profile.isStaff || profile.isFacultyMember || resolved.status == PostStatus.PUBLISHED)) {
                        showNotificationsOverlay = false
                        activeDetailPost = resolved
                    } else {
                        portalController.showFeedback("عذرًا، هذا المنشور لم يعد متاحًا حاليًا.")
                    }
                }
            }
        }
    }

    LaunchedEffect(postsState) {
        val current = activeDetailPost ?: return@LaunchedEffect
        val updated = (postsState as? UiState.Success)?.data?.firstOrNull { it.id == current.id }
        if (updated != null) {
            activeDetailPost = updated
        }
    }

    val bottomTabs = remember(profile.isStaff) {
        if (profile.isStaff) {
            listOf(PortalTab.FEED, PortalTab.SCHEDULE, PortalTab.TASKS, PortalTab.REGULATIONS, PortalTab.ADMIN)
        } else {
            listOf(PortalTab.FEED, PortalTab.SCHEDULE, PortalTab.TASKS, PortalTab.REGULATIONS, PortalTab.PROFILE)
        }
    }

    val railTabs = remember(profile.isStaff) {
        if (profile.isStaff) {
            listOf(
                PortalTab.FEED,
                PortalTab.SCHEDULE,
                PortalTab.TASKS,
                PortalTab.REGULATIONS,
                PortalTab.NOTIFICATIONS,
                PortalTab.ADMIN,
                PortalTab.PROFILE
            )
        } else {
            listOf(
                PortalTab.FEED,
                PortalTab.SCHEDULE,
                PortalTab.TASKS,
                PortalTab.REGULATIONS,
                PortalTab.NOTIFICATIONS,
                PortalTab.PROFILE
            )
        }
    }

    if (isComposingAnnouncement) {
        AnnouncementBoardComposerScreen(
            existingPost = editingTargetPost,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            defaultDepartmentId = selectedDeptId,
            isBusy = announcementsBusy,
            uploadProgress = announcementsUploadProgress,
            estimateAudienceCount = announcementsController::estimateAudienceCount,
            onBack = {
                if (!announcementsUploadProgress.isUploading) {
                    isComposingAnnouncement = false
                    editingTargetPost = null
                }
            },
            onPublishOrSave = { existing, title, content, annType, pinned, status, colId, deptId, majId, grpId, year, atts, notify, scope, courseCode, isSharedCourse ->
                announcementsController.savePost(
                    existingPost = existing,
                    title = title,
                    content = content,
                    category = PostCategory.ANNOUNCEMENT,
                    status = status,
                    collegeId = colId,
                    departmentId = deptId,
                    majorId = majId,
                    groupId = grpId,
                    academicYear = year,
                    dueAtMillis = null,
                    courseName = null,
                    taskInstructions = null,
                    attachments = atts,
                    notifyAudience = notify,
                    pinned = pinned,
                    announcementType = annType,
                    scope = scope,
                    courseCode = courseCode,
                    isSharedCourse = isSharedCourse
                ) {
                    isComposingAnnouncement = false
                    editingTargetPost = null
                }
            },
            onShowMessage = portalController::showFeedback
        )
        return
    }

    if (isEditingPost) {
        PostEditorScreen(
            existingPost = editingTargetPost,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            defaultDepartmentId = selectedDeptId,
            isBusy = announcementsBusy,
            uploadProgress = announcementsUploadProgress,
            estimateAudienceCount = announcementsController::estimateAudienceCount,
            onBack = {
                if (!announcementsUploadProgress.isUploading) {
                    isEditingPost = false
                    editingTargetPost = null
                }
            },
            onSave = { existing, title, content, category, status, colId, deptId, majId, grpId, year, dueAt, course, instructions, atts, notify, pinned, annType, scope, courseCode, isSharedCourse ->
                announcementsController.savePost(
                    existingPost = existing,
                    title = title,
                    content = content,
                    category = category,
                    status = status,
                    collegeId = colId,
                    departmentId = deptId,
                    majorId = majId,
                    groupId = grpId,
                    academicYear = year,
                    dueAtMillis = dueAt,
                    courseName = course,
                    taskInstructions = instructions,
                    attachments = atts,
                    notifyAudience = notify,
                    pinned = pinned,
                    announcementType = annType,
                    scope = scope,
                    courseCode = courseCode,
                    isSharedCourse = isSharedCourse
                ) {
                    isEditingPost = false
                    editingTargetPost = null
                }
            },
            onShowMessage = portalController::showFeedback
        )
        return
    }

    if (showStudentImportOverlay) {
        StudentImportScreen(
            profile = profile,
            departments = departments,
            selectedDeptId = selectedDeptId,
            uiState = studentImportUiState,
            onPickFile = { uri, deptId -> governanceController.loadStudentImportFile(context, uri, deptId) },
            onCommitImport = { deptId -> governanceController.commitStudentImport(deptId) },
            onClearPreview = governanceController::clearStudentImportPreview,
            onShowMessage = portalController::showFeedback,
            onBack = { showStudentImportOverlay = false }
        )
        return
    }

    if (showScheduleImportOverlay) {
        ScheduleImportScreen(
            profile = profile,
            departments = departments,
            selectedDeptId = selectedDeptId,
            uiState = scheduleImportUiState,
            onPickFile = { uri, deptId, term -> scheduleController.loadScheduleImportFile(context, uri, deptId, term) },
            onCommitImport = { deptId, sendNotif, title, body ->
                scheduleController.commitScheduleImport(deptId, sendNotif, title, body)
            },
            onClearPreview = scheduleController::clearScheduleImportPreview,
            onBack = { showScheduleImportOverlay = false }
        )
        return
    }

    if (showDeanDashboardOverlay) {
        DeanDashboardScreen(
            profile = profile,
            departments = departments,
            selectedDeptId = selectedDeptId,
            managedUsersState = managedUsersState,
            departmentRosterState = departmentRosterState,
            schedulesState = schedulesState,
            postsState = postsState,
            importBatchesState = importBatchesState,
            affiliationRequestsState = affiliationRequestsState,
            notificationDispatchesState = notificationDispatchesState,
            onSelectDepartment = portalController::selectManagementDepartment,
            onOpenRoleDialog = { deanRoleDialogTarget = it },
            onExportCsv = exportCsvAction,
            onBack = { showDeanDashboardOverlay = false }
        )
        deanRoleDialogTarget?.let { target ->
            RoleAssignmentDialog(
                actor = profile,
                targetUser = target,
                departments = departments,
                onDismiss = { deanRoleDialogTarget = null },
                onConfirm = { newRole, newStatus, assignedIds, canManageHeads, assignedCourses, canApproveStudents, canManageContent, delegationExpiresAt ->
                    governanceController.assignRole(
                        targetUser = target,
                        role = newRole,
                        status = newStatus,
                        deptIds = assignedIds,
                        canManageDepartmentHeads = canManageHeads,
                        assignedCourseCodes = assignedCourses,
                        canApproveStudents = canApproveStudents,
                        canManageContentAndSchedules = canManageContent,
                        delegationExpiresAtMillis = delegationExpiresAt
                    )
                    deanRoleDialogTarget = null
                }
            )
        }
        return
    }

    val detailPost = activeDetailPost
    if (detailPost != null) {
        PostDetailScreen(
            post = detailPost,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            onBack = { activeDetailPost = null },
            onEdit = { post ->
                editingTargetPost = post
                if (post.category == PostCategory.ANNOUNCEMENT) {
                    isComposingAnnouncement = true
                } else {
                    isEditingPost = true
                }
            },
            onChangeStatus = { post, status, notify ->
                announcementsController.changePostStatus(post, status, notify)
            },
            onTogglePin = { post, newPinned ->
                announcementsController.toggleAnnouncementPinned(post, newPinned)
            },
            onShowMessage = portalController::showFeedback
        )
        return
    }

    if (showNotificationsOverlay) {
        BackHandler { showNotificationsOverlay = false }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("التنبيهات") },
                    navigationIcon = {
                        IconButton(onClick = { showNotificationsOverlay = false }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            NotificationsScreen(
                notificationsState = notificationsState,
                onNotificationClick = handleNotificationClick,
                onMarkAllRead = { list -> notificationsController.markAllNotificationsRead(list) },
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    if (showProfileOverlayForStaff) {
        BackHandler { showProfileOverlayForStaff = false }
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("الملف الأكاديمي") },
                    navigationIcon = {
                        IconButton(onClick = { showProfileOverlayForStaff = false }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            ProfileScreen(
                profile = profile,
                email = session.email,
                colleges = colleges,
                departments = departments,
                majors = majors,
                studyGroups = studyGroups,
                affiliationRequests = myAffiliationRequests,
                isBusy = isBusy,
                themePreference = userPreferences.themePreference,
                onSelectThemePreference = selectThemeAction,
                savedAnnouncementsCount = userPreferences.bookmarkedAnnouncementIds.size,
                savedRegulationsCount = userPreferences.bookmarkedRegulationIds.size,
                onOpenSavedAnnouncements = {
                    showProfileOverlayForStaff = false
                    openSavedAnnouncementsOnly = true
                    currentTab = PortalTab.FEED
                },
                onOpenSavedRegulations = {
                    showProfileOverlayForStaff = false
                    openSavedRegulationsOnly = true
                    currentTab = PortalTab.REGULATIONS
                },
                onToggleNotifications = profileController::toggleNotificationsEnabled,
                onSubmitAffiliationChangeRequest = profileController::submitAffiliationChangeRequest,
                onExportCsv = exportCsvAction,
                onSignOut = profileController::signOut,
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp
        val visibleTabs = if (isWideScreen) railTabs else bottomTabs

        if (currentTab !in visibleTabs) {
            currentTab = PortalTab.FEED
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp
                ) {
                    Column {
                        TopAppBar(
                            title = {
                                Column {
                                    Text(
                                        text = when (currentTab) {
                                            PortalTab.FEED -> stringResource(R.string.title_tab_feed)
                                            PortalTab.SCHEDULE -> stringResource(R.string.title_tab_schedule)
                                            PortalTab.TASKS -> stringResource(R.string.title_tab_tasks)
                                            PortalTab.REGULATIONS -> stringResource(R.string.title_tab_regulations)
                                            PortalTab.NOTIFICATIONS -> stringResource(R.string.title_tab_notifications)
                                            PortalTab.ADMIN -> if (profile.isDean) stringResource(R.string.title_tab_admin_dean) else stringResource(R.string.title_tab_admin)
                                            PortalTab.PROFILE -> stringResource(R.string.title_tab_profile)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (deptName.isNotBlank()) {
                                        Text(
                                            text = "$deptName • ${profile.role.arabicLabel}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    shape = CircleShape,
                                    modifier = Modifier.padding(end = 6.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (isWideScreen) {
                                                currentTab = PortalTab.NOTIFICATIONS
                                            } else {
                                                showNotificationsOverlay = true
                                            }
                                        },
                                        modifier = Modifier.testTag("top_notifications_button")
                                    ) {
                                        BadgedBox(
                                            badge = {
                                                if (unreadCount > 0) {
                                                    Badge { Text(unreadCount.toString()) }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Notifications,
                                                contentDescription = "التنبيهات",
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }
                                if (profile.isStaff && !isWideScreen) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                        shape = CircleShape,
                                        modifier = Modifier.padding(end = 8.dp)
                                    ) {
                                        IconButton(
                                            onClick = { showProfileOverlayForStaff = true },
                                            modifier = Modifier.testTag("top_profile_button")
                                        ) {
                                            Icon(
                                                Icons.Rounded.Person,
                                                contentDescription = "حسابي",
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        AnimatedVisibility(
                            visible = !isOnline,
                            enter = expandVertically(),
                            exit = shrinkVertically()
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("offline_status_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudOff,
                                        contentDescription = stringResource(R.string.offline_banner_icon_cd),
                                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.offline_banner_message),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            bottomBar = {
                if (!isWideScreen) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 8.dp
                    ) {
                        Column {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                bottomTabs.forEach { tab ->
                                    val isSelected = currentTab == tab
                                    val badgeCount = when (tab) {
                                        PortalTab.NOTIFICATIONS -> unreadCount
                                        PortalTab.ADMIN -> pendingStudentsCount
                                        else -> 0
                                    }
                                    NavigationBarItem(
                                        selected = isSelected,
                                        onClick = {
                                            openSavedAnnouncementsOnly = false
                                            openSavedRegulationsOnly = false
                                            currentTab = tab
                                        },
                                        icon = {
                                            val iconVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon
                                            if (badgeCount > 0) {
                                                BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                                    Icon(iconVector, contentDescription = tab.label)
                                                }
                                            } else {
                                                Icon(iconVector, contentDescription = tab.label)
                                            }
                                        },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }
            },
            floatingActionButton = {
                val activeMgmtDept = selectedDeptId.ifBlank { profile.assignedDepartmentIds.firstOrNull().orEmpty() }
                val canShowFab = (currentTab == PortalTab.ADMIN && profile.canManageDepartment(activeMgmtDept)) ||
                    (currentTab == PortalTab.FEED && profile.canCreateAnyCourseContent(activeMgmtDept))
                if (canShowFab) {
                    FloatingActionButton(
                        onClick = {
                            editingTargetPost = null
                            if (currentTab == PortalTab.FEED) {
                                isComposingAnnouncement = true
                            } else {
                                isEditingPost = true
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_create_post")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = if (currentTab == PortalTab.FEED) "نشر خبر أو تحديث" else "إنشاء منشور"
                        )
                    }
                }
            },
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        railTabs.forEach { tab ->
                            val isSelected = currentTab == tab
                            val badgeCount = when (tab) {
                                PortalTab.NOTIFICATIONS -> unreadCount
                                PortalTab.ADMIN -> pendingStudentsCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    openSavedAnnouncementsOnly = false
                                    openSavedRegulationsOnly = false
                                    currentTab = tab
                                },
                                icon = {
                                    val iconVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon
                                    if (badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                            Icon(iconVector, contentDescription = tab.label)
                                        }
                                    } else {
                                        Icon(iconVector, contentDescription = tab.label)
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Crossfade(targetState = currentTab, label = "portal_tab_transition") { tab ->
                        when (tab) {
                            PortalTab.FEED -> AnnouncementFeedScreen(
                                profile = profile,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                announcementsState = announcementsState,
                                todayClassesCount = todayClassesCount,
                                activeTasksCount = activeTasksCount,
                                regulationsCount = regulationsCount,
                                unreadNotificationsCount = unreadCount,
                                pendingStudentsCount = pendingStudentsCount,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                onSelectDepartment = portalController::selectManagementDepartment,
                                onOpenAnnouncement = { activeDetailPost = it },
                                onCreateAnnouncement = {
                                    editingTargetPost = null
                                    isComposingAnnouncement = true
                                },
                                onEditAnnouncement = { post ->
                                    editingTargetPost = post
                                    isComposingAnnouncement = true
                                },
                                onTogglePin = { post, newPinned ->
                                    announcementsController.toggleAnnouncementPinned(post, newPinned)
                                },
                                onQuickPublish = { post ->
                                    announcementsController.changePostStatus(post, PostStatus.PUBLISHED, post.notifyAudience)
                                },
                                onSeedSampleAnnouncements = announcementsController::seedSampleAnnouncements,
                                onNavigateTab = { targetTab ->
                                    if (targetTab == PortalTab.NOTIFICATIONS && !isWideScreen) {
                                        showNotificationsOverlay = true
                                    } else {
                                        currentTab = targetTab
                                    }
                                },
                                bookmarkedIds = userPreferences.bookmarkedAnnouncementIds,
                                initialSavedOnly = openSavedAnnouncementsOnly,
                                onToggleBookmark = toggleAnnouncementBookmarkAction
                            )
                            PortalTab.SCHEDULE -> ScheduleScreen(
                                profile = profile,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                schedulesState = schedulesState,
                                scheduleExceptionsState = scheduleExceptionsState,
                                postsState = postsState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                estimateAudienceCount = announcementsController::estimateAudienceCount,
                                onSelectDepartment = portalController::selectManagementDepartment,
                                onOpenExcelImport = if (profile.canManageDepartment(selectedDeptId.ifBlank { profile.assignedDepartmentIds.firstOrNull().orEmpty() })) {
                                    { showScheduleImportOverlay = true }
                                } else null,
                                onSaveScheduleEntry = scheduleController::saveScheduleEntry,
                                onDeleteScheduleEntry = scheduleController::deleteScheduleEntry,
                                onSaveScheduleException = scheduleController::saveScheduleException,
                                onUpdateScheduleExceptionStatus = scheduleController::updateScheduleExceptionStatus,
                                onToggleDeptReasonPolicy = scheduleController::toggleDepartmentChangeReasonPolicy,
                                onSeedSampleSchedule = scheduleController::seedSampleSchedule,
                                onOpenSchedulePost = { activeDetailPost = it },
                                onShowMessage = portalController::showFeedback
                            )
                            PortalTab.TASKS -> TasksScreen(
                                profile = profile,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                tasksState = tasksState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                uploadProgress = tasksUploadProgress,
                                estimateAudienceCount = { deptId, majId, grpId, year ->
                                    announcementsController.estimateAudienceCount(
                                        AcademicPostScope.DEPARTMENT,
                                        deptId,
                                        majId,
                                        grpId,
                                        year,
                                        false
                                    )
                                },
                                initialTaskIdToOpen = pendingTaskIdForScreen,
                                onConsumedInitialTask = { pendingTaskIdForScreen = null },
                                onSelectDepartment = portalController::selectManagementDepartment,
                                onToggleTaskCompleted = tasksController::toggleTaskCompleted,
                                onSaveTask = tasksController::saveTask,
                                onDeleteTask = tasksController::deleteTask,
                                onSeedSampleTasks = tasksController::seedSampleTasks,
                                onShowMessage = portalController::showFeedback
                            )
                            PortalTab.REGULATIONS -> RegulationsScreen(
                                profile = profile,
                                departments = departments,
                                regulationsState = regulationsState,
                                postsState = postsState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                uploadProgress = regulationsUploadProgress,
                                onSelectDepartment = portalController::selectManagementDepartment,
                                onSaveRegulation = regulationsController::saveRegulation,
                                onDeleteRegulation = regulationsController::deleteRegulation,
                                onSeedSampleRegulations = regulationsController::seedSampleRegulations,
                                onOpenRegulationPost = { activeDetailPost = it },
                                onTrackRegulationOpened = regulationsController::trackRegulationOpened,
                                onShowMessage = portalController::showFeedback,
                                bookmarkedIds = userPreferences.bookmarkedRegulationIds,
                                initialSavedOnly = openSavedRegulationsOnly,
                                onToggleBookmark = toggleRegulationBookmarkAction
                            )
                            PortalTab.NOTIFICATIONS -> NotificationsScreen(
                                notificationsState = notificationsState,
                                onNotificationClick = handleNotificationClick,
                                onMarkAllRead = { list -> notificationsController.markAllNotificationsRead(list) }
                            )
                            PortalTab.ADMIN -> AdminManagementScreen(
                                profile = profile,
                                colleges = colleges,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                selectedDeptId = selectedDeptId,
                                postsState = postsState,
                                managedUsersState = managedUsersState,
                                departmentRosterState = departmentRosterState,
                                affiliationRequestsState = affiliationRequestsState,
                                importBatchesState = importBatchesState,
                                auditLogsState = auditLogsState,
                                onSelectDepartment = portalController::selectManagementDepartment,
                                onCreatePost = {
                                    editingTargetPost = null
                                    isEditingPost = true
                                },
                                onSeedSamplePosts = announcementsController::seedSampleDepartmentPosts,
                                onOpenPost = { activeDetailPost = it },
                                onOpenDeanDashboard = { showDeanDashboardOverlay = true },
                                onOpenStudentImport = { showStudentImportOverlay = true },
                                onOpenScheduleImport = { showScheduleImportOverlay = true },
                                onReviewStudent = governanceController::reviewStudent,
                                onReviewAffiliationRequest = governanceController::reviewAffiliationChangeRequest,
                                onAssignRole = governanceController::assignRole,
                                onAddDepartment = governanceController::saveDepartment,
                                onAddMajor = governanceController::saveMajor,
                                onAddStudyGroup = governanceController::saveStudyGroup,
                                onExportCsv = exportCsvAction,
                                onSeedAllSampleData = if (profile.isSystemAdmin || profile.isDepartmentHead) {
                                    {
                                        coroutineScope.launch {
                                            isSeedingSampleData = true
                                            val res = appContainer.seedOptionalSamplePortalData(
                                                actor = profile,
                                                scopedDepartmentId = selectedDeptId.ifBlank { null }
                                            )
                                            isSeedingSampleData = false
                                            res.onSuccess {
                                                portalController.showFeedback(context.getString(R.string.admin_seed_sample_success))
                                            }.onFailure { err ->
                                                portalController.showFeedback(
                                                    err.localizedMessage ?: context.getString(R.string.admin_seed_sample_error)
                                                )
                                            }
                                        }
                                    }
                                } else null,
                                onNavigateToTab = { targetTab ->
                                    if (targetTab == PortalTab.NOTIFICATIONS && !isWideScreen) {
                                        showNotificationsOverlay = true
                                    } else {
                                        currentTab = targetTab
                                    }
                                }
                            )
                            PortalTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                email = session.email,
                                colleges = colleges,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                affiliationRequests = myAffiliationRequests,
                                isBusy = isBusy,
                                themePreference = userPreferences.themePreference,
                                onSelectThemePreference = selectThemeAction,
                                savedAnnouncementsCount = userPreferences.bookmarkedAnnouncementIds.size,
                                savedRegulationsCount = userPreferences.bookmarkedRegulationIds.size,
                                onOpenSavedAnnouncements = {
                                    openSavedAnnouncementsOnly = true
                                    currentTab = PortalTab.FEED
                                },
                                onOpenSavedRegulations = {
                                    openSavedRegulationsOnly = true
                                    currentTab = PortalTab.REGULATIONS
                                },
                                onToggleNotifications = profileController::toggleNotificationsEnabled,
                                onSubmitAffiliationChangeRequest = profileController::submitAffiliationChangeRequest,
                                onExportCsv = exportCsvAction,
                                onSignOut = profileController::signOut
                            )
                        }
                    }
                }
            }
        }
    }
}
