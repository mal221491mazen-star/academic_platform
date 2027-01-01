package com.example.features.tasks.view

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.PostAttachment
import com.example.core.model.StudyGroup
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.mvc.UiState
import com.example.core.notifications.AcademicNotificationHelper
import com.example.core.notifications.TaskReminderItem
import com.example.core.ui.ArabicDateTimeFormatter
import com.example.core.ui.EmptyAcademicState
import com.example.core.ui.FlutterPillSearchBar
import com.example.core.ui.theme.DarkStatusApprovedBg
import com.example.core.ui.theme.DarkStatusApprovedFg
import com.example.core.ui.theme.DarkStatusPendingBg
import com.example.core.ui.theme.DarkStatusPendingFg
import com.example.core.ui.theme.LocalIsDarkTheme
import com.example.core.ui.theme.StatusApprovedBg
import com.example.core.ui.theme.StatusApprovedFg
import com.example.core.ui.theme.StatusPendingBg
import com.example.core.ui.theme.StatusPendingFg
import com.example.features.tasks.model.AcademicTask
import com.example.features.tasks.model.AcademicTaskType
import com.example.features.tasks.model.TaskPriority

private enum class TaskStatusFilter(val arabicLabel: String) {
    ALL("الكل"),
    PENDING("قيد التنفيذ"),
    URGENT("عاجلة"),
    COMPLETED("مكتملة"),
    OVERDUE("متأخرة")
}

private enum class TaskDeadlineSection(val title: String) {
    URGENT_OR_OVERDUE("مواعيد عاجلة ومتأخرة"),
    UPCOMING("المهام والواجبات القادمة"),
    COMPLETED("المهام المكتملة")
}

private fun List<AcademicTask>.toReminderItems(): List<TaskReminderItem> = map {
    TaskReminderItem(
        id = it.id,
        title = it.title,
        courseName = it.courseName,
        dueAtMillis = it.dueAtMillis,
        active = it.active,
        completed = it.completed
    )
}

@Composable
fun TasksScreen(
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup> = emptyList(),
    tasksState: UiState<List<AcademicTask>>,
    selectedManagementDeptId: String,
    isBusy: Boolean,
    uploadProgress: UploadProgressState = UploadProgressState(),
    estimateAudienceCount: (
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear
    ) -> Int = { _, _, _, _ -> 0 },
    onSelectDepartment: (String) -> Unit,
    onToggleTaskCompleted: (AcademicTask, Boolean) -> Unit,
    onSaveTask: (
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
        groupId: String,
        academicYear: AcademicYear,
        dueAtMillis: Long,
        points: Int,
        instructorName: String,
        submissionMethod: String,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteTask: (AcademicTask) -> Unit,
    onSeedSampleTasks: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    initialTaskIdToOpen: String? = null,
    onConsumedInitialTask: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canViewManagementScope = profile.isStaff || profile.isFacultyMember
    val activeDeptId = remember(profile, selectedManagementDeptId, departments) {
        when {
            profile.isSystemAdmin -> selectedManagementDeptId.ifBlank { profile.departmentId.ifBlank { departments.firstOrNull()?.id.orEmpty() } }
            profile.isDepartmentHead || profile.isDean || profile.isFacultyMember ->
                selectedManagementDeptId.takeIf { it in profile.assignedDepartmentIds }
                    ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
            else -> profile.departmentId
        }
    }
    val activeDeptName = departments.firstOrNull { it.id == activeDeptId }?.nameAr ?: "القسم الأكاديمي"

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(TaskStatusFilter.ALL) }
    var selectedType by remember { mutableStateOf<AcademicTaskType?>(null) }
    var showFiltersPanel by remember { mutableStateOf(false) }

    var detailTask by remember { mutableStateOf<AcademicTask?>(null) }
    var editingTask by remember { mutableStateOf<AcademicTask?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    var remindersEnabled by remember {
        mutableStateOf(AcademicNotificationHelper.isTaskRemindersEnabled(context))
    }
    var hasNotificationPermission by remember {
        mutableStateOf(AcademicNotificationHelper.hasNotificationPermission(context))
    }
    var trackedRemindersCount by remember { mutableIntStateOf(0) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || AcademicNotificationHelper.hasNotificationPermission(context)
        if (granted) {
            onShowMessage("تم تفعيل إذن الإشعارات بنجاح لتذكيرات المهام قبل 24 ساعة.")
        } else {
            onShowMessage("يرجى السماح بالإشعارات من إعدادات التطبيق لاستلام تذكيرات المواعيد.")
        }
    }

    val allScopedTasks = remember(tasksState, canViewManagementScope, activeDeptId) {
        val list = (tasksState as? UiState.Success)?.data.orEmpty()
        list.filter { task ->
            (canViewManagementScope || task.active) &&
                (activeDeptId.isBlank() || task.departmentId == activeDeptId)
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = AcademicNotificationHelper.hasNotificationPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(allScopedTasks, remindersEnabled, hasNotificationPermission, profile.notificationsEnabled) {
        trackedRemindersCount = AcademicNotificationHelper.sync24HourTaskReminders(
            context = context,
            tasks = allScopedTasks.toReminderItems(),
            enabled = remindersEnabled && profile.notificationsEnabled
        )
    }

    LaunchedEffect(initialTaskIdToOpen, allScopedTasks, tasksState) {
        val targetId = initialTaskIdToOpen?.takeIf { it.isNotBlank() } ?: return@LaunchedEffect
        val matched = allScopedTasks.firstOrNull { it.id == targetId }
            ?: (tasksState as? UiState.Success)?.data?.firstOrNull { it.id == targetId }
        if (matched != null) {
            detailTask = matched
            onConsumedInitialTask()
        } else if (tasksState is UiState.Success || tasksState is UiState.Error) {
            onConsumedInitialTask()
        }
    }

    val now = System.currentTimeMillis()
    val totalCount = allScopedTasks.size
    val completedCount = remember(allScopedTasks) { allScopedTasks.count { it.completed } }
    val pendingCount = totalCount - completedCount
    val urgentCount = remember(allScopedTasks, now) { allScopedTasks.count { it.isUrgent(now) } }
    val overdueCount = remember(allScopedTasks, now) { allScopedTasks.count { it.isOverdue(now) } }
    val dueWithin24hCount = remember(allScopedTasks, now) {
        allScopedTasks.count { task ->
            task.active && !task.completed &&
                task.dueAtMillis in (now + 1L)..(now + AcademicNotificationHelper.HOURS_24_MS)
        }
    }

    val filteredTasks = remember(allScopedTasks, searchQuery, statusFilter, selectedType, now) {
        val q = searchQuery.trim()
        allScopedTasks.filter { task ->
            val queryOk = q.isEmpty() ||
                task.title.contains(q, ignoreCase = true) ||
                task.description.contains(q, ignoreCase = true) ||
                task.courseName.contains(q, ignoreCase = true) ||
                task.courseCode.contains(q, ignoreCase = true) ||
                task.instructorName.contains(q, ignoreCase = true)
            val statusOk = when (statusFilter) {
                TaskStatusFilter.ALL -> true
                TaskStatusFilter.PENDING -> !task.completed
                TaskStatusFilter.URGENT -> task.isUrgent(now)
                TaskStatusFilter.COMPLETED -> task.completed
                TaskStatusFilter.OVERDUE -> task.isOverdue(now)
            }
            val typeOk = selectedType == null || task.taskType == selectedType
            queryOk && statusOk && typeOk
        }
    }

    val groupedTasks = remember(filteredTasks, now) {
        filteredTasks.groupBy { task ->
            when {
                task.completed -> TaskDeadlineSection.COMPLETED
                task.isOverdue(now) || task.isUrgent(now) -> TaskDeadlineSection.URGENT_OR_OVERDUE
                else -> TaskDeadlineSection.UPCOMING
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    TasksSummaryHeaderCard(
                        deptName = activeDeptName,
                        totalCount = totalCount,
                        completedCount = completedCount,
                        pendingCount = pendingCount,
                        urgentCount = urgentCount,
                        statusFilter = statusFilter,
                        onSelectStatusFilter = { statusFilter = it }
                    )
                }

                if (canViewManagementScope && departments.size > 1) {
                    val allowedDepts = if (profile.isSystemAdmin) departments
                    else departments.filter { it.id in profile.assignedDepartmentIds }
                    if (allowedDepts.size > 1) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(allowedDepts, key = { it.id }) { dept ->
                                    FilterChip(
                                        selected = activeDeptId == dept.id,
                                        onClick = { onSelectDepartment(dept.id) },
                                        label = { Text(dept.nameAr) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Task24HourReminderCard(
                        remindersEnabled = remindersEnabled,
                        accountNotificationsEnabled = profile.notificationsEnabled,
                        hasPermission = hasNotificationPermission,
                        dueWithin24hCount = dueWithin24hCount,
                        trackedCount = trackedRemindersCount,
                        onToggleReminders = { enabled ->
                            remindersEnabled = enabled
                            AcademicNotificationHelper.setTaskRemindersEnabled(context, enabled)
                            if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                onShowMessage(
                                    if (enabled) "تم تفعيل التذكير التلقائي قبل موعد التسليم بـ 24 ساعة."
                                    else "تم إيقاف تذكيرات مواعيد المهام مؤقتًا."
                                )
                            }
                        },
                        onRequestPermission = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onCheckAndNotifyNow = {
                            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else {
                                val triggered = AcademicNotificationHelper.triggerImmediate24hDeadlineCheck(
                                    context = context,
                                    tasks = allScopedTasks.toReminderItems()
                                )
                                if (triggered > 0) {
                                    onShowMessage("تم إرسال $triggered إشعارات محلية لمهام مستحقة خلال 24 ساعة.")
                                } else if (trackedRemindersCount > 0) {
                                    onShowMessage("لا توجد مهام خلال 24 ساعة حاليًا؛ تم جدولة $trackedRemindersCount تذكيرات مسبقًا.")
                                } else {
                                    onShowMessage("لا توجد مهام نشطة بموعد تسليم قادم للتذكير بها.")
                                }
                            }
                        }
                    )
                }

                item {
                    FlutterPillSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholderText = "ابحث في المهام، المقررات، أو المحاضرين...",
                        resultCountLabel = if (searchQuery.isNotBlank()) "${filteredTasks.size}" else null,
                        testTag = "tasks_search_input"
                    )
                }

                item {
                    TasksFilterCard(
                        expanded = showFiltersPanel,
                        onToggleExpanded = { showFiltersPanel = !showFiltersPanel },
                        statusFilter = statusFilter,
                        onSelectStatus = { statusFilter = it },
                        countsByStatus = mapOf(
                            TaskStatusFilter.ALL to totalCount,
                            TaskStatusFilter.PENDING to pendingCount,
                            TaskStatusFilter.URGENT to urgentCount,
                            TaskStatusFilter.COMPLETED to completedCount,
                            TaskStatusFilter.OVERDUE to overdueCount
                        ),
                        selectedType = selectedType,
                        onSelectType = { selectedType = if (selectedType == it) null else it },
                        hasCustomFilters = searchQuery.isNotBlank() || statusFilter != TaskStatusFilter.ALL || selectedType != null,
                        onResetFilters = {
                            searchQuery = ""
                            statusFilter = TaskStatusFilter.ALL
                            selectedType = null
                        }
                    )
                }

                if (profile.canCreateAnyCourseContent(activeDeptId)) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    editingTask = null
                                    showEditorDialog = true
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("btn_add_task")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إضافة مهمة جديدة")
                            }
                            if (profile.canManageDepartment(activeDeptId) && allScopedTasks.isEmpty()) {
                                OutlinedButton(
                                    onClick = onSeedSampleTasks,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("btn_seed_tasks")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تهيئة مهام تجريبية")
                                }
                            }
                        }
                    }
                }

                when (tasksState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            EmptyAcademicState(
                                icon = Icons.Rounded.TaskAlt,
                                title = "تعذر تحميل المهام",
                                subtitle = tasksState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (groupedTasks.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.Rounded.EventAvailable,
                                    title = "لا توجد مهام مطابقة حاليًا",
                                    subtitle = if (allScopedTasks.isEmpty()) {
                                        "ستظهر هنا الواجبات والمشاريع والمواعيد الأكاديمية الموجهة لمجموعتك."
                                    } else {
                                        "جرّب تغيير التصفية أو مسح البحث لعرض جميع المهام."
                                    },
                                    actionContent = {
                                        if (searchQuery.isNotBlank() || statusFilter != TaskStatusFilter.ALL || selectedType != null) {
                                            OutlinedButton(
                                                onClick = {
                                                    searchQuery = ""
                                                    statusFilter = TaskStatusFilter.ALL
                                                    selectedType = null
                                                }
                                            ) {
                                                Text("عرض كل المهام")
                                            }
                                        }
                                    }
                                )
                            }
                        } else {
                            TaskDeadlineSection.entries.forEach { section ->
                                val itemsInSection = groupedTasks[section].orEmpty()
                                if (itemsInSection.isNotEmpty()) {
                                    item(key = "task_section_${section.name}") {
                                        TaskSectionHeader(
                                            title = section.title,
                                            count = itemsInSection.size
                                        )
                                    }
                                    items(itemsInSection, key = { it.id }) { task ->
                                        AcademicTaskCard(
                                            task = task,
                                            deptName = departments.firstOrNull { it.id == task.departmentId }?.nameAr ?: "القسم",
                                            majorName = majors.firstOrNull { it.id == task.majorId }?.nameAr,
                                            nowMillis = now,
                                            onToggleCompleted = { onToggleTaskCompleted(task, !task.completed) },
                                            onClick = { detailTask = task }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    val currentDetail = detailTask?.let { target ->
        allScopedTasks.firstOrNull { it.id == target.id } ?: target
    }
    if (currentDetail != null) {
        val deptName = departments.firstOrNull { it.id == currentDetail.departmentId }?.nameAr ?: "القسم"
        val majorName = majors.firstOrNull { it.id == currentDetail.majorId }?.nameAr
        val groupName = studyGroups.firstOrNull { it.id == currentDetail.groupId }?.nameAr
        TaskDetailBottomSheet(
            task = currentDetail,
            deptName = deptName,
            majorName = majorName,
            groupName = groupName,
            canManage = profile.canManageCourse(currentDetail.departmentId, currentDetail.courseCode),
            isBusy = isBusy,
            onToggleCompleted = {
                onToggleTaskCompleted(currentDetail, !currentDetail.completed)
            },
            onEdit = {
                detailTask = null
                editingTask = currentDetail
                showEditorDialog = true
            },
            onDelete = {
                onDeleteTask(currentDetail)
                detailTask = null
            },
            onShowMessage = onShowMessage,
            onDismiss = { detailTask = null }
        )
    }

    if (showEditorDialog) {
        TaskEditorDialog(
            existing = editingTask,
            profile = profile,
            activeDeptId = activeDeptId,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            isBusy = isBusy,
            uploadProgress = uploadProgress,
            estimateAudienceCount = estimateAudienceCount,
            onShowMessage = onShowMessage,
            onDismiss = { if (!uploadProgress.isUploading) showEditorDialog = false },
            onSave = { id, title, desc, code, name, type, prio, colId, deptId, majId, grpId, year, due, pts, instr, method, atts, notify ->
                onSaveTask(
                    id, title, desc, code, name, type, prio, colId, deptId, majId, grpId, year, due, pts, instr, method, atts, notify
                ) {
                    showEditorDialog = false
                    editingTask = null
                }
            }
        )
    }
}

@Composable
private fun TasksSummaryHeaderCard(
    deptName: String,
    totalCount: Int,
    completedCount: Int,
    pendingCount: Int,
    urgentCount: Int,
    statusFilter: TaskStatusFilter,
    onSelectStatusFilter: (TaskStatusFilter) -> Unit
) {
    val progress = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    val percent = (progress * 100).toInt()

    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                        )
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "المهام والمواعيد الأكاديمية",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$deptName • مكتملة $completedCount من $totalCount",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Surface(
                        onClick = {
                            onSelectStatusFilter(
                                if (statusFilter == TaskStatusFilter.URGENT) TaskStatusFilter.ALL else TaskStatusFilter.URGENT
                            )
                        },
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("tasks_urgent_badge")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "عاجلة 48س",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Text(
                                text = "$urgentCount مهام",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "نسبة الإنجاز",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    LinearProgressIndicator(
                        progress = { progress },
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HeaderPresetChip(
                        label = "قيد التنفيذ ($pendingCount)",
                        selected = statusFilter == TaskStatusFilter.PENDING,
                        onClick = {
                            onSelectStatusFilter(
                                if (statusFilter == TaskStatusFilter.PENDING) TaskStatusFilter.ALL else TaskStatusFilter.PENDING
                            )
                        },
                        modifier = Modifier.testTag("task_preset_pending")
                    )
                    HeaderPresetChip(
                        label = "المكتملة ($completedCount)",
                        selected = statusFilter == TaskStatusFilter.COMPLETED,
                        onClick = {
                            onSelectStatusFilter(
                                if (statusFilter == TaskStatusFilter.COMPLETED) TaskStatusFilter.ALL else TaskStatusFilter.COMPLETED
                            )
                        },
                        modifier = Modifier.testTag("task_preset_completed")
                    )
                }
            }
        }
    }
}

@Composable
private fun HeaderPresetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun Task24HourReminderCard(
    remindersEnabled: Boolean,
    accountNotificationsEnabled: Boolean = true,
    hasPermission: Boolean,
    dueWithin24hCount: Int,
    trackedCount: Int,
    onToggleReminders: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onCheckAndNotifyNow: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val pendingBg = if (isDark) DarkStatusPendingBg else StatusPendingBg
    val pendingFg = if (isDark) DarkStatusPendingFg else StatusPendingFg
    val effectiveEnabled = remindersEnabled && accountNotificationsEnabled
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (dueWithin24hCount > 0 && effectiveEnabled) {
                pendingFg.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("task_24h_reminder_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (effectiveEnabled) {
                        if (dueWithin24hCount > 0) pendingBg else MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = CircleShape,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (effectiveEnabled) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = if (effectiveEnabled) {
                                if (dueWithin24hCount > 0) pendingFg else MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "تذكير محلي قبل الموعد بـ 24 ساعة",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            !hasPermission -> "يلزم السماح بالإشعارات لتفعيل تنبيهات المواعيد النهائية."
                            !accountNotificationsEnabled -> "تنبيهات القسم متوقفة من إعدادات الحساب؛ فعّلها من الملف الأكاديمي."
                            !remindersEnabled -> "التنبيهات المحلية للمهام متوقفة حاليًا."
                            dueWithin24hCount > 0 -> "لديك $dueWithin24hCount مهام مستحقة خلال 24 ساعة قادمة."
                            trackedCount > 0 -> "تمت جدولة التذكير تلقائيًا لـ $trackedCount مهام قبل 24 ساعة من موعدها."
                            else -> "سيتم تنبيهك تلقائيًا قبل 24 ساعة من أي موعد تسليم جديد."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = remindersEnabled,
                    onCheckedChange = onToggleReminders,
                    modifier = Modifier.testTag("task_24h_reminder_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!hasPermission) {
                    Button(
                        onClick = onRequestPermission,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("task_enable_notif_permission_btn")
                    ) {
                        Text("السماح بالإشعارات")
                    }
                } else {
                    OutlinedButton(
                        onClick = onCheckAndNotifyNow,
                        enabled = effectiveEnabled,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("task_trigger_24h_check_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (dueWithin24hCount > 0) "إرسال تنبيه الآن ($dueWithin24hCount)" else "فحص المواعيد القريبة"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TasksFilterCard(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    statusFilter: TaskStatusFilter,
    onSelectStatus: (TaskStatusFilter) -> Unit,
    countsByStatus: Map<TaskStatusFilter, Int>,
    selectedType: AcademicTaskType?,
    onSelectType: (AcademicTaskType) -> Unit,
    hasCustomFilters: Boolean,
    onResetFilters: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring())
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "تصفية حسب الحالة ونوع المهمة",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasCustomFilters) {
                        TextButton(onClick = onResetFilters) {
                            Icon(Icons.Rounded.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مسح", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "طي الفلاتر" else "توسيع الفلاتر",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(TaskStatusFilter.entries) { mode ->
                            val count = countsByStatus[mode] ?: 0
                            FilterChip(
                                selected = statusFilter == mode,
                                onClick = { onSelectStatus(mode) },
                                label = { Text("${mode.arabicLabel} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("task_filter_${mode.name.lowercase()}")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AcademicTaskType.entries) { type ->
                            FilterChip(
                                selected = selectedType == type,
                                onClick = { onSelectType(type) },
                                label = { Text(type.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("task_type_${type.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskSectionHeader(title: String, count: Int) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "$count مهام",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AcademicTaskCard(
    task: AcademicTask,
    deptName: String,
    majorName: String?,
    nowMillis: Long,
    onToggleCompleted: () -> Unit,
    onClick: () -> Unit
) {
    val isDark = LocalIsDarkTheme.current
    val approvedBg = if (isDark) DarkStatusApprovedBg else StatusApprovedBg
    val approvedFg = if (isDark) DarkStatusApprovedFg else StatusApprovedFg
    val pendingBg = if (isDark) DarkStatusPendingBg else StatusPendingBg
    val pendingFg = if (isDark) DarkStatusPendingFg else StatusPendingFg
    val isOverdue = task.isOverdue(nowMillis)
    val isUrgent = task.isUrgent(nowMillis)
    val accentColor by animateColorAsState(
        targetValue = when {
            task.completed -> approvedFg
            isOverdue -> MaterialTheme.colorScheme.error
            isUrgent || task.priority == TaskPriority.HIGH -> MaterialTheme.colorScheme.tertiary
            else -> MaterialTheme.colorScheme.primary
        },
        label = "task_accent_color"
    )

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (task.completed) {
                MaterialTheme.colorScheme.surface.copy(alpha = 0.86f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (task.completed) 0.5.dp else 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            1.dp,
            if (task.completed) approvedFg.copy(alpha = 0.4f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("task_card_${task.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (task.courseCode.isNotBlank()) "${task.courseCode} • ${task.courseName}" else task.courseName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = task.taskType.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    val (badgeBg, badgeFg, badgeText) = when {
                        task.completed -> Triple(approvedBg, approvedFg, "مكتملة")
                        isOverdue -> Triple(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.onErrorContainer, "متأخرة")
                        isUrgent -> Triple(pendingBg, pendingFg, ArabicDateTimeFormatter.formatRelativeDue(task.dueAtMillis))
                        else -> Triple(MaterialTheme.colorScheme.tertiaryContainer, MaterialTheme.colorScheme.onTertiaryContainer, ArabicDateTimeFormatter.formatRelativeDue(task.dueAtMillis))
                    }
                    Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = badgeFg,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        onClick = onToggleCompleted,
                        shape = CircleShape,
                        color = if (task.completed) approvedBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        border = BorderStroke(
                            1.5.dp,
                            if (task.completed) approvedFg else MaterialTheme.colorScheme.outline
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("task_toggle_${task.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = if (task.completed) "إلغاء تحديد المهمة كمكتملة" else "تحديد المهمة كمكتملة",
                                tint = if (task.completed) approvedFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = task.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold,
                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = task.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (task.dueAtMillis > 0L) {
                                (if (isOverdue) "انتهى: " else "التسليم: ") + ArabicDateTimeFormatter.formatDate(task.dueAtMillis)
                            } else "بدون موعد محدد",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isOverdue) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (task.attachments.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${task.attachments.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        if (task.points > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Grade,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${task.points} درجة",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Text(
                            text = if (!majorName.isNullOrBlank()) "$deptName • $majorName" else deptName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
