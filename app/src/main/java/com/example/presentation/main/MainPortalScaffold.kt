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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.AcademicPost
import com.example.domain.model.PostStatus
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
    val postsState by viewModel.postsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val schedulesState by viewModel.schedulesState.collectAsStateWithLifecycle()
    val regulationsState by viewModel.regulationsState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val managedUsersState by viewModel.managedUsersState.collectAsStateWithLifecycle()
    val auditLogsState by viewModel.auditLogsState.collectAsStateWithLifecycle()
    val selectedDeptId by viewModel.selectedManagementDeptId.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(PortalTab.FEED) }
    var activeDetailPost by remember { mutableStateOf<AcademicPost?>(null) }
    var isEditingPost by remember { mutableStateOf(false) }
    var editingTargetPost by remember { mutableStateOf<AcademicPost?>(null) }
    var showNotificationsOverlay by remember { mutableStateOf(false) }
    var showProfileOverlayForStaff by remember { mutableStateOf(false) }

    val unreadCount = remember(notificationsState) {
        (notificationsState as? UiState.Success)?.data?.count { !it.isRead } ?: 0
    }
    val pendingStudentsCount = remember(managedUsersState, profile) {
        if (!profile.isStaff) 0
        else (managedUsersState as? UiState.Success)?.data
            ?.count { it.verificationStatus == VerificationStatus.PENDING } ?: 0
    }
    val deptName = remember(departments, profile.departmentId) {
        departments.firstOrNull { it.id == profile.departmentId }?.nameAr.orEmpty()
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
            isBusy = isBusy,
            onBack = {
                isEditingPost = false
                editingTargetPost = null
            },
            onSave = { existing, title, content, category, status, colId, deptId, majId, year, dueAt, course, instructions, atts, notify ->
                viewModel.savePost(
                    existingPost = existing,
                    title = title,
                    content = content,
                    category = category,
                    status = status,
                    collegeId = colId,
                    departmentId = deptId,
                    majorId = majId,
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

    val detailPost = activeDetailPost
    if (detailPost != null) {
        PostDetailScreen(
            post = detailPost,
            profile = profile,
            departments = departments,
            majors = majors,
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
                onToggleNotifications = viewModel::toggleNotificationsEnabled,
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
                                            PortalTab.ADMIN -> "إدارة القسم"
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
                if (profile.isStaff && (currentTab == PortalTab.FEED || currentTab == PortalTab.ADMIN)) {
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
                                schedulesState = schedulesState,
                                postsState = postsState,
                                selectedManagementDeptId = selectedDeptId,
                                isBusy = isBusy,
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onSaveScheduleEntry = viewModel::saveScheduleEntry,
                                onDeleteScheduleEntry = viewModel::deleteScheduleEntry,
                                onSeedSampleSchedule = viewModel::seedSampleSchedule,
                                onOpenSchedulePost = { activeDetailPost = it }
                            )
                            PortalTab.TASKS -> TasksScreen(
                                profile = profile,
                                departments = departments,
                                majors = majors,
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
                                isBusy = isBusy,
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
                                selectedDeptId = selectedDeptId,
                                postsState = postsState,
                                managedUsersState = managedUsersState,
                                auditLogsState = auditLogsState,
                                onSelectDepartment = viewModel::selectManagementDepartment,
                                onCreatePost = {
                                    editingTargetPost = null
                                    isEditingPost = true
                                },
                                onSeedSamplePosts = viewModel::seedSampleDepartmentPosts,
                                onOpenPost = { activeDetailPost = it },
                                onReviewStudent = viewModel::reviewStudent,
                                onAssignRole = viewModel::assignRole,
                                onAddDepartment = viewModel::saveDepartment,
                                onAddMajor = viewModel::saveMajor
                            )
                            PortalTab.PROFILE -> ProfileScreen(
                                profile = profile,
                                email = session.email,
                                colleges = colleges,
                                departments = departments,
                                majors = majors,
                                onToggleNotifications = viewModel::toggleNotificationsEnabled,
                                onSignOut = viewModel::signOut
                            )
                        }
                    }
                }
            }
        }
    }
}
