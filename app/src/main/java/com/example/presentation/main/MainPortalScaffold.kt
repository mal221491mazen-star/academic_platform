package com.example.presentation.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Gavel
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AcademicPost
import com.example.domain.model.PostStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.VerificationStatus
import com.example.domain.repository.AuthUserSession
import com.example.presentation.common.UiState

enum class PortalTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    FEED("الإعلانات", Icons.Rounded.Campaign, Icons.Outlined.Campaign),
    SCHEDULE("الجدول", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    TASKS("المهام", Icons.AutoMirrored.Rounded.Assignment, Icons.AutoMirrored.Outlined.Assignment),
    REGULATIONS("اللوائح", Icons.Rounded.Gavel, Icons.Outlined.Gavel),
    NOTIFICATIONS("التنبيهات", Icons.Rounded.Notifications, Icons.Outlined.Notifications),
    ADMIN("الإدارة", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
    PROFILE("حسابي", Icons.Rounded.Person, Icons.Outlined.Person)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainPortalHost(
    session: AuthUserSession,
    viewModel: MainPortalViewModel,
    initialPostIdToOpen: String? = null,
    onConsumedInitialPost: () -> Unit = {},
    initialTabToOpen: PortalTab? = null,
    onConsumedInitialTab: () -> Unit = {}
) {
    val context = LocalContext.current
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val departments by viewModel.departments.collectAsStateWithLifecycle()
    val majors by viewModel.majors.collectAsStateWithLifecycle()
    val studyGroups by viewModel.studyGroups.collectAsStateWithLifecycle()
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val regulationsState by viewModel.regulationsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val managedUsersState by viewModel.managedUsersState.collectAsStateWithLifecycle()
    val departmentRosterState by viewModel.departmentRosterState.collectAsStateWithLifecycle()
    val affiliationRequestsState by viewModel.affiliationRequestsState.collectAsStateWithLifecycle()
    val importBatchesState by viewModel.importBatchesState.collectAsStateWithLifecycle()
    val notificationDispatchesState by viewModel.notificationDispatchesState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val selectedDeptId by viewModel.selectedManagementDeptId.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val studentImportUiState by viewModel.studentImportUiState.collectAsStateWithLifecycle()
    val scheduleImportUiState by viewModel.scheduleImportUiState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(PortalTab.FEED) }
    var activeDetailPost by remember { mutableStateOf<AcademicPost?>(null) }
    var isEditingPost by remember { mutableStateOf(false) }
    var editingTargetPost by remember { mutableStateOf<AcademicPost?>(null) }
    var showNotificationsOverlay by remember { mutableStateOf(false) }
    var showProfileOverlayForStaff by remember { mutableStateOf(false) }
    var showDeanDashboardOverlay by remember { mutableStateOf(false) }
    var showStudentImportOverlay by remember { mutableStateOf(false) }
    var showScheduleImportOverlay by remember { mutableStateOf(false) }
    var deanRoleDialogTarget by remember { mutableStateOf<UserProfile?>(null) }

    val unreadCount = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.isRead } ?: 0
    }
    val pendingStudentsCount = remember(managedUsersState, profile) {
        if (!profile.isStaff) 0
        else (managedUsersState as? UiState.Success)?.data
            ?.count { it.verificationStatus == VerificationStatus.PENDING } ?: 0
    }
    val deptName = remember(departments, profile, selectedDeptId) {
        val id = if (profile.isStaff) selectedDeptId.ifBlank { profile.assignedDepartmentIds.firstOrNull() ?: profile.departmentId } else profile.departmentId
        departments.firstOrNull { it.id == id }?.nameAr.orEmpty()
    }
    val myAffiliationRequests = remember(affiliationRequestsState) {
        (affiliationRequestsState as? UiState.Success)?.data.orEmpty()
    }

    LaunchedEffect(notificationsState, profile.notificationsEnabled) {
        val list = (notificationsState as? UiState.Success)?.data
        if (list != null) {
            viewModel.dispatchDeviceAlertsIfNeeded(context, list, profile.notificationsEnabled)
        }
    }

    LaunchedEffect(feedbackMessage) {
        feedbackMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    LaunchedEffect(initialPostIdToOpen, postsState) {
        if (!initialPostIdToOpen.isNullOrBlank() && postsState is UiState.Success) {
            val found = (postsState as UiState.Success<List<AcademicPost>>).data
                .firstOrNull { it.id == initialPostIdToOpen }
            if (found != null && (profile.isStaff || found.status == PostStatus.PUBLISHED)) {
                activeDetailPost = found
            } else {
                snackbarHostState.showSnackbar("عذرًا، هذا المنشور لم يعد متاحًا حاليًا.")
            }
            onConsumedInitialPost()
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

    if (isEditingPost) {
        PostEditorScreen(
            existingPost = editingTargetPost,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            defaultDepartmentId = selectedDeptId,
            isBusy = isBusy,
            onBack = {
                isEditingPost = false
                editingTargetPost = null
            },
            onSave = { existing, title, content, category, status, colId, deptId, majId, grpId, year, dueAt, course, instructions, atts, notify ->
                viewModel.savePost(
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
                    notifyAudience = notify
                ) {
                    isEditingPost = false
                    editingTargetPost = null
                }
            },
            onShowMessage = viewModel::showFeedback
        )
        return
    }

    if (showStudentImportOverlay) {
        StudentImportScreen(
            profile = profile,
            departments = departments,
            selectedDeptId = selectedDeptId,
            uiState = studentImportUiState,
            onPickFile = { uri, deptId -> viewModel.loadStudentImportFile(context, uri, deptId) },
            onCommitImport = { deptId -> viewModel.commitStudentImport(deptId) },
            onClearPreview = viewModel::clearStudentImportPreview,
            onShowMessage = viewModel::showFeedback,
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
            onPickFile = { uri, deptId, term -> viewModel.loadScheduleImportFile(context, uri, deptId, term) },
            onCommitImport = { deptId, sendNotif, title, body ->
                viewModel.commitScheduleImport(deptId, sendNotif, title, body)
            },
            onClearPreview = viewModel::clearScheduleImportPreview,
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
            onSelectDepartment = viewModel::selectManagementDepartment,
            onOpenRoleDialog = { deanRoleDialogTarget = it },
            onBack = { showDeanDashboardOverlay = false }
        )
        deanRoleDialogTarget?.let { target ->
            RoleAssignmentDialog(
                actor = profile,
                targetUser = target,
                departments = departments,
                onDismiss = { deanRoleDialogTarget = null },
                onConfirm = { newRole, newStatus, assignedIds, canManageHeads ->
                    viewModel.assignRole(target, newRole, newStatus, assignedIds, canManageHeads)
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
                isEditingPost = true
            },
            onChangeStatus = { post, status, notify ->
                viewModel.changePostStatus(post, status, notify)
            },
            onShowMessage = viewModel::showFeedback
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
                onNotificationClick = { notification ->
                    viewModel.markNotificationRead(notification.id)
                    val target = (postsState as? UiState.Success)?.data?.firstOrNull { it.id == notification.postId }
                    if (target != null && (profile.isStaff || target.status == PostStatus.PUBLISHED)) {
                        showNotificationsOverlay = false
                        activeDetailPost = target
                    } else {
                        viewModel.showFeedback("عذرًا، هذا المنشور لم يعد متاحًا حاليًا.")
                    }
                },
                onMarkAllRead = { list -> viewModel.markAllNotificationsRead(list) },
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
                onToggleNotifications = viewModel::toggleNotificationsEnabled,
                onSubmitAffiliationChangeRequest = viewModel::submitAffiliationChangeRequest,
                onSignOut = viewModel::signOut,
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
                                            PortalTab.FEED -> "إعلانات القسم"
                                            PortalTab.SCHEDULE -> "جدول المحاضرات"
                                            PortalTab.TASKS -> "المهام والواجبات"
                                            PortalTab.REGULATIONS -> "اللوائح الأكاديمية"
                                            PortalTab.NOTIFICATIONS -> "التنبيهات"
                                            PortalTab.ADMIN -> if (profile.isDean) "إشراف الكلية والأقسام" else "إدارة القسم"
                                            PortalTab.PROFILE -> "الملف الأكاديمي"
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
                                        onClick = { currentTab = tab },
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
                if (profile.canManageDepartment(activeMgmtDept) && (currentTab == PortalTab.FEED || currentTab == PortalTab.ADMIN)) {
                    FloatingActionButton(
                        onClick = {
                            editingTargetPost = null
                            isEditingPost = true
                        },
                        shape = RoundedCornerShape(16.dp),
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_create_post")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "إنشاء منشور")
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
                                onClick = { currentTab = tab },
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
                                announcementsState = announcementsState,
                                tasksState = tasksState,
                                schedulesState = schedulesState,
                                regulationsState = regulationsState,
                                unreadNotificationsCount = unreadCount,
                                pendingStudentsCount = pendingStudentsCount,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onOpenAnnouncement = { activeDetailPost = it },
                                onCreateAnnouncement = {
                                    editingTargetPost = null
                                    isEditingPost = true
                                },
                                onSeedSampleAnnouncements = viewModel::seedSampleAnnouncements,
                                onNavigateTab = { targetTab ->
                                    if (targetTab == PortalTab.NOTIFICATIONS && !isWideScreen) {
                                        showNotificationsOverlay = true
                                    } else {
                                        currentTab = targetTab
                                    }
                                }
                            )
                            PortalTab.SCHEDULE -> ScheduleScreen(
                                profile = profile,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                schedulesState = schedulesState,
                                postsState = postsState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onOpenExcelImport = if (profile.canManageDepartment(selectedDeptId.ifBlank { profile.assignedDepartmentIds.firstOrNull().orEmpty() })) {
                                    { showScheduleImportOverlay = true }
                                } else null,
                                onSaveScheduleEntry = viewModel::saveScheduleEntry,
                                onDeleteScheduleEntry = viewModel::deleteScheduleEntry,
                                onSeedSampleSchedule = viewModel::seedSampleSchedule,
                                onOpenSchedulePost = { activeDetailPost = it }
                            )
                            PortalTab.TASKS -> TasksScreen(
                                profile = profile,
                                departments = departments,
                                majors = majors,
                                studyGroups = studyGroups,
                                tasksState = tasksState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onToggleTaskCompleted = viewModel::toggleTaskCompleted,
                                onSaveTask = viewModel::saveTask,
                                onDeleteTask = viewModel::deleteTask,
                                onSeedSampleTasks = viewModel::seedSampleTasks,
                                onShowMessage = viewModel::showFeedback
                            )
                            PortalTab.REGULATIONS -> RegulationsScreen(
                                profile = profile,
                                departments = departments,
                                regulationsState = regulationsState,
                                postsState = postsState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onSaveRegulation = viewModel::saveRegulation,
                                onDeleteRegulation = viewModel::deleteRegulation,
                                onSeedSampleRegulations = viewModel::seedSampleRegulations,
                                onOpenRegulationPost = { activeDetailPost = it },
                                onShowMessage = viewModel::showFeedback
                            )
                            PortalTab.NOTIFICATIONS -> NotificationsScreen(
                                notificationsState = notificationsState,
                                onNotificationClick = { notification ->
                                    viewModel.markNotificationRead(notification.id)
                                    val target = (postsState as? UiState.Success)?.data
                                        ?.firstOrNull { it.id == notification.postId }
                                    if (target != null && (profile.isStaff || target.status == PostStatus.PUBLISHED)) {
                                        activeDetailPost = target
                                    } else {
                                        viewModel.showFeedback("عذرًا، هذا المنشور لم يعد متاحًا حاليًا.")
                                    }
                                },
                                onMarkAllRead = { list -> viewModel.markAllNotificationsRead(list) }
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
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onCreatePost = {
                                    editingTargetPost = null
                                    isEditingPost = true
                                },
                                onSeedSamplePosts = viewModel::seedSampleDepartmentPosts,
                                onOpenPost = { activeDetailPost = it },
                                onOpenDeanDashboard = { showDeanDashboardOverlay = true },
                                onOpenStudentImport = { showStudentImportOverlay = true },
                                onOpenScheduleImport = { showScheduleImportOverlay = true },
                                onReviewStudent = viewModel::reviewStudent,
                                onReviewAffiliationRequest = viewModel::reviewAffiliationChangeRequest,
                                onAssignRole = viewModel::assignRole,
                                onAddDepartment = viewModel::saveDepartment,
                                onAddMajor = viewModel::saveMajor,
                                onAddStudyGroup = viewModel::saveStudyGroup,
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
                                onToggleNotifications = viewModel::toggleNotificationsEnabled,
                                onSubmitAffiliationChangeRequest = viewModel::submitAffiliationChangeRequest,
                                onSignOut = viewModel::signOut
                            )
                        }
                    }
                }
            }
        }
    }
}
