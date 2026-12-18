package com.example.features.governance.view

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Article
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AcademicPost
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.AffiliationRequestStatus
import com.example.core.model.AuditLogEntry
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.ImportBatchRecord
import com.example.core.model.Major
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.ui.AcademicPostCard
import com.example.core.ui.ArabicDateTimeFormatter
import com.example.core.ui.EmptyAcademicState
import com.example.core.mvc.UiState
import com.example.core.ui.PortalTab
import com.example.core.ui.VerificationStatusChip

private enum class AdminUserFilter(val arabicLabel: String) {
    ALL("الكل"),
    PENDING("قيد المراجعة"),
    STAFF("الكادر الأكاديمي"),
    STUDENTS("الطلاب")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminManagementScreen(
    profile: UserProfile,
    colleges: List<College>,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    selectedDeptId: String,
    postsState: UiState<List<AcademicPost>>,
    managedUsersState: UiState<List<UserProfile>>,
    departmentRosterState: UiState<List<StudentRosterEntry>>,
    affiliationRequestsState: UiState<List<AffiliationChangeRequest>>,
    importBatchesState: UiState<List<ImportBatchRecord>>,
    auditLogsState: UiState<List<AuditLogEntry>>,
    onSelectDepartment: (String) -> Unit,
    onCreatePost: () -> Unit,
    onSeedSamplePosts: () -> Unit,
    onOpenPost: (AcademicPost) -> Unit,
    onOpenDeanDashboard: () -> Unit,
    onOpenStudentImport: () -> Unit,
    onOpenScheduleImport: () -> Unit,
    onReviewStudent: (UserProfile, VerificationStatus, String) -> Unit,
    onReviewAffiliationRequest: (AffiliationChangeRequest, AffiliationRequestStatus, String) -> Unit,
    onAssignRole: (
        UserProfile,
        UserRole,
        VerificationStatus,
        List<String>,
        Boolean,
        List<String>,
        Boolean,
        Boolean,
        Long
    ) -> Unit,
    onAddDepartment: (String, String, String) -> Unit,
    onAddMajor: (String, String, String) -> Unit,
    onAddStudyGroup: (String, String, String, String, String) -> Unit,
    onExportCsv: (Context, Uri) -> Unit = { _, _ -> },
    onSeedAllSampleData: (() -> Unit)? = null,
    onNavigateToTab: (PortalTab) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val managedDepartments = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }
    val activeDeptId = remember(selectedDeptId, managedDepartments, profile) {
        selectedDeptId.takeIf { id -> managedDepartments.any { it.id == id } }
            ?: managedDepartments.firstOrNull()?.id
            ?: profile.departmentId
    }

    var roleDialogTarget by remember { mutableStateOf<UserProfile?>(null) }
    var reasonDialogTarget by remember { mutableStateOf<Pair<UserProfile, VerificationStatus>?>(null) }
    var showAddDeptDialog by remember { mutableStateOf(false) }
    var showAddMajorDialog by remember { mutableStateOf(false) }
    var showAddGroupDialog by remember { mutableStateOf(false) }
    var showSeedSampleDialog by remember { mutableStateOf(false) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportCsv(context, uri)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
        ) {
            if (managedDepartments.size > 1) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(managedDepartments, key = { it.id }) { dept ->
                        FilterChip(
                            selected = activeDeptId == dept.id,
                            onClick = { onSelectDepartment(dept.id) },
                            label = { Text(dept.nameAr) }
                        )
                    }
                }
            }

            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("الإدارة والمحتوى") },
                    modifier = Modifier.testTag("admin_tab_posts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(if (profile.isSystemAdmin || profile.isDean) "المستخدمون والطلبات" else "الطلاب والطلبات") },
                    modifier = Modifier.testTag("admin_tab_students")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("الهيكل والتدقيق") },
                    modifier = Modifier.testTag("admin_tab_governance")
                )
            }

            when (selectedTab) {
                0 -> AdminPostsTab(
                    profile = profile,
                    postsState = postsState,
                    usersState = managedUsersState,
                    rosterState = departmentRosterState,
                    departments = departments,
                    majors = majors,
                    activeDeptId = activeDeptId,
                    onCreatePost = onCreatePost,
                    onSeedSamplePosts = onSeedSamplePosts,
                    onOpenPost = onOpenPost,
                    onOpenDeanDashboard = onOpenDeanDashboard,
                    onOpenStudentImport = onOpenStudentImport,
                    onOpenScheduleImport = onOpenScheduleImport,
                    onNavigateToTab = onNavigateToTab
                )
                1 -> AdminStudentsTab(
                    actor = profile,
                    activeDeptId = activeDeptId,
                    usersState = managedUsersState,
                    rosterState = departmentRosterState,
                    requestsState = affiliationRequestsState,
                    departments = departments,
                    majors = majors,
                    studyGroups = studyGroups,
                    onOpenStudentImport = onOpenStudentImport,
                    onApproveStudent = { user -> onReviewStudent(user, VerificationStatus.APPROVED, "") },
                    onOpenStatusReasonDialog = { user, status -> reasonDialogTarget = user to status },
                    onReviewAffiliationRequest = onReviewAffiliationRequest,
                    onOpenRoleDialog = { roleDialogTarget = it }
                )
                2 -> AdminGovernanceTab(
                    profile = profile,
                    activeDeptId = activeDeptId,
                    auditLogsState = auditLogsState,
                    importBatchesState = importBatchesState,
                    departments = departments,
                    majors = majors,
                    studyGroups = studyGroups,
                    onShowAddDept = { showAddDeptDialog = true },
                    onShowAddMajor = { showAddMajorDialog = true },
                    onShowAddGroup = { showAddGroupDialog = true },
                    onExportCsvClick = {
                        csvExportLauncher.launch("academic_governance_${profile.role.name.lowercase()}.csv")
                    },
                    onRequestSeedSampleData = if (onSeedAllSampleData != null && (profile.isSystemAdmin || profile.isDepartmentHead)) {
                        { showSeedSampleDialog = true }
                    } else null
                )
            }
        }
    }

    if (showSeedSampleDialog && onSeedAllSampleData != null) {
        AlertDialog(
            onDismissRequest = { showSeedSampleDialog = false },
            icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
            title = { Text(stringResource(R.string.admin_seed_sample_dialog_title)) },
            text = { Text(stringResource(R.string.admin_seed_sample_dialog_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSeedSampleDialog = false
                        onSeedAllSampleData()
                    },
                    modifier = Modifier.testTag("confirm_seed_sample_data_button")
                ) {
                    Text(stringResource(R.string.admin_seed_sample_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSeedSampleDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    roleDialogTarget?.let { targetUser ->
        RoleAssignmentDialog(
            actor = profile,
            targetUser = targetUser,
            departments = departments,
            onDismiss = { roleDialogTarget = null },
            onConfirm = { newRole, newStatus, assignedIds, canManageHeads, courseCodes, canApproveStudents, canManageContent, expiresAt ->
                onAssignRole(
                    targetUser,
                    newRole,
                    newStatus,
                    assignedIds,
                    canManageHeads,
                    courseCodes,
                    canApproveStudents,
                    canManageContent,
                    expiresAt
                )
                roleDialogTarget = null
            }
        )
    }

    reasonDialogTarget?.let { (student, targetStatus) ->
        StudentStatusReasonDialog(
            student = student,
            targetStatus = targetStatus,
            onDismiss = { reasonDialogTarget = null },
            onConfirm = { reason ->
                onReviewStudent(student, targetStatus, reason)
                reasonDialogTarget = null
            }
        )
    }

    if (showAddDeptDialog) {
        AddDepartmentDialog(
            colleges = colleges,
            onDismiss = { showAddDeptDialog = false },
            onConfirm = { colId, name, code ->
                onAddDepartment(colId, name, code)
                showAddDeptDialog = false
            }
        )
    }

    if (showAddMajorDialog) {
        val scopedDepts = if (profile.isSystemAdmin) departments else managedDepartments
        AddMajorDialog(
            departments = scopedDepts,
            onDismiss = { showAddMajorDialog = false },
            onConfirm = { dept, name ->
                onAddMajor(dept.collegeId, dept.id, name)
                showAddMajorDialog = false
            }
        )
    }

    if (showAddGroupDialog) {
        val scopedDepts = if (profile.isSystemAdmin) departments else managedDepartments
        AddStudyGroupDialog(
            departments = scopedDepts,
            majors = majors,
            defaultDepartmentId = activeDeptId,
            onDismiss = { showAddGroupDialog = false },
            onConfirm = { colId, deptId, majId, name, code ->
                onAddStudyGroup(colId, deptId, majId, name, code)
                showAddGroupDialog = false
            }
        )
    }
}

@Composable
private fun AdminPostsTab(
    profile: UserProfile,
    postsState: UiState<List<AcademicPost>>,
    usersState: UiState<List<UserProfile>>,
    rosterState: UiState<List<StudentRosterEntry>>,
    departments: List<Department>,
    majors: List<Major>,
    activeDeptId: String,
    onCreatePost: () -> Unit,
    onSeedSamplePosts: () -> Unit,
    onOpenPost: (AcademicPost) -> Unit,
    onOpenDeanDashboard: () -> Unit,
    onOpenStudentImport: () -> Unit,
    onOpenScheduleImport: () -> Unit,
    onNavigateToTab: (PortalTab) -> Unit
) {
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val roster = (rosterState as? UiState.Success)?.data.orEmpty()
    val approvedStudents = users.count { it.role == UserRole.STUDENT && it.verificationStatus == VerificationStatus.APPROVED }
    val pendingStudents = users.count { it.role == UserRole.STUDENT && it.verificationStatus == VerificationStatus.PENDING }
    val publishedPosts = posts.count { it.status == PostStatus.PUBLISHED }
    val activeDeptName = departments.firstOrNull { it.id == activeDeptId }?.nameAr ?: "القسم"
    val canManageDept = profile.canManageDepartment(activeDeptId)

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("في الكشف المستورد", roster.size.toString(), Icons.Rounded.UploadFile, Modifier.weight(1f))
                StatTile("طلاب معتمدون", approvedStudents.toString(), Icons.Rounded.HowToReg, Modifier.weight(1f))
            }
        }
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("قيد المراجعة", pendingStudents.toString(), Icons.Rounded.Group, Modifier.weight(1f))
                StatTile("منشورات منشورة", publishedPosts.toString(), Icons.AutoMirrored.Rounded.Article, Modifier.weight(1f))
            }
        }

        if (profile.isDean || profile.isSystemAdmin) {
            item {
                Button(
                    onClick = onOpenDeanDashboard,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_dean_dashboard_button")
                ) {
                    Icon(Icons.Rounded.School, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("فتح لوحة إشراف العميد والتقارير")
                }
            }
        }

        if (canManageDept) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("إدارة محتوى $activeDeptName", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                OutlinedButton(
                                    onClick = onOpenStudentImport,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("admin_import_students_excel")
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("استيراد طلاب Excel")
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = onOpenScheduleImport,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("admin_import_schedule_excel")
                                ) {
                                    Icon(Icons.Rounded.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("استيراد جدول Excel")
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = onCreatePost,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("admin_quick_announcement")
                                ) {
                                    Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("نشر إعلان")
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { onNavigateToTab(PortalTab.REGULATIONS) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("admin_quick_regulation")
                                ) {
                                    Icon(Icons.Rounded.Gavel, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("لائحة PDF")
                                }
                            }
                            item {
                                OutlinedButton(
                                    onClick = { onNavigateToTab(PortalTab.TASKS) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("admin_quick_tasks")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إضافة مهمة")
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCreatePost,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("create_post_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إنشاء منشور جديد")
                    }
                    if (posts.isEmpty()) {
                        OutlinedButton(
                            onClick = onSeedSamplePosts,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("seed_demo_posts_button")
                        ) {
                            Text("نشر أمثلة تجريبية")
                        }
                    }
                }
            }
        }

        when (postsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                EmptyAcademicState(Icons.AutoMirrored.Rounded.Article, "تعذر تحميل المنشورات", postsState.message)
            }
            is UiState.Success -> {
                if (posts.isEmpty()) {
                    item {
                        EmptyAcademicState(
                            Icons.AutoMirrored.Rounded.Article,
                            "لا توجد منشورات بعد",
                            "ستظهر هنا جميع منشورات وإعلانات $activeDeptName."
                        )
                    }
                } else {
                    items(posts, key = { it.id }) { post ->
                        AcademicPostCard(
                            post = post,
                            departments = departments,
                            majors = majors,
                            showStatusChip = true,
                            onClick = { onOpenPost(post) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AdminStudentsTab(
    actor: UserProfile,
    activeDeptId: String,
    usersState: UiState<List<UserProfile>>,
    rosterState: UiState<List<StudentRosterEntry>>,
    requestsState: UiState<List<AffiliationChangeRequest>>,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    onOpenStudentImport: () -> Unit,
    onApproveStudent: (UserProfile) -> Unit,
    onOpenStatusReasonDialog: (UserProfile, VerificationStatus) -> Unit,
    onReviewAffiliationRequest: (AffiliationChangeRequest, AffiliationRequestStatus, String) -> Unit,
    onOpenRoleDialog: (UserProfile) -> Unit
) {
    var userFilter by remember { mutableStateOf(AdminUserFilter.ALL) }
    val availableFilters = remember(actor) {
        listOf(AdminUserFilter.ALL, AdminUserFilter.PENDING, AdminUserFilter.STAFF, AdminUserFilter.STUDENTS)
    }
    val roster = (rosterState as? UiState.Success)?.data.orEmpty()
    val changeRequests = (requestsState as? UiState.Success)?.data.orEmpty()
        .filter { it.status == AffiliationRequestStatus.PENDING }

    when (usersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> EmptyAcademicState(Icons.Rounded.Group, "تعذر تحميل قائمة المستخدمين", usersState.message)
        is UiState.Success -> {
            val filteredUsers = remember(usersState.data, userFilter) {
                usersState.data
                    .filter { user ->
                        when (userFilter) {
                            AdminUserFilter.ALL -> true
                            AdminUserFilter.PENDING -> user.verificationStatus == VerificationStatus.PENDING
                            AdminUserFilter.STAFF -> user.role in listOf(
                                UserRole.FACULTY_MEMBER,
                                UserRole.DEPARTMENT_HEAD,
                                UserRole.DEAN
                            )
                            AdminUserFilter.STUDENTS -> user.role == UserRole.STUDENT
                        }
                    }
                    .sortedWith(
                        compareBy<UserProfile>(
                            { it.verificationStatus != VerificationStatus.PENDING },
                            { it.role == UserRole.STUDENT },
                            { it.displayName }
                        )
                    )
            }

            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (actor.canManageDepartmentContentIn(activeDeptId)) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("كشف الطلاب المستورد: ${roster.size} سجل", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "مرتبطون بحسابات: ${roster.count { it.boundUid.isNotBlank() }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Button(
                                    onClick = onOpenStudentImport,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("students_tab_import_excel")
                                ) {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("استيراد Excel")
                                }
                            }
                        }
                    }
                }

                if (changeRequests.isNotEmpty()) {
                    item {
                        Text(
                            text = "طلبات تعديل الانتساب / المجموعة (${changeRequests.size})",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(changeRequests, key = { "req_${it.id}" }) { req ->
                        val reqDeptName = departments.firstOrNull { it.id == req.requestedDepartmentId }?.nameAr ?: req.requestedDepartmentId
                        val reqMajorName = majors.firstOrNull { it.id == req.requestedMajorId }?.nameAr ?: req.requestedMajorId
                        val reqGroupName = studyGroups.firstOrNull { it.id == req.requestedGroupId }?.nameAr ?: req.requestedGroupId.ifBlank { "بدون مجموعة" }
                        val canApproveReq = (actor.canApproveStudentsIn(req.currentDepartmentId) || actor.canApproveStudentsIn(req.requestedDepartmentId)) &&
                            (req.requestedDepartmentId == req.currentDepartmentId || actor.isSystemAdmin)
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("${req.studentName} (${req.currentStudentNumber} ← ${req.requestedStudentNumber})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "المطلوب: $reqDeptName • $reqMajorName • $reqGroupName • ${req.requestedAcademicYear.arabicLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text("السبب: ${req.reason}", style = MaterialTheme.typography.bodySmall)
                                if (canApproveReq) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = { onReviewAffiliationRequest(req, AffiliationRequestStatus.APPROVED, "معتمد إداريًا") },
                                            modifier = Modifier.weight(1f).testTag("approve_aff_req_${req.id}")
                                        ) { Text("اعتماد الطلب") }
                                        OutlinedButton(
                                            onClick = { onReviewAffiliationRequest(req, AffiliationRequestStatus.REJECTED, "مرفوض من الإدارة") },
                                            modifier = Modifier.weight(1f).testTag("reject_aff_req_${req.id}")
                                        ) { Text("رفض") }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableFilters, key = { it.name }) { filter ->
                            FilterChip(
                                selected = userFilter == filter,
                                onClick = { userFilter = filter },
                                label = { Text(filter.arabicLabel) },
                                modifier = Modifier.testTag("admin_user_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                if (filteredUsers.isEmpty()) {
                    item {
                        EmptyAcademicState(
                            Icons.Rounded.Group,
                            "لا توجد حسابات مطابقة",
                            "عند تسجيل الطلاب أو استيرادهم ستظهر بياناتهم هنا."
                        )
                    }
                } else {
                    items(filteredUsers, key = { it.uid }) { user ->
                        val deptName = departments.firstOrNull { it.id == user.departmentId }?.nameAr ?: user.departmentId
                        val majorName = majors.firstOrNull { it.id == user.majorId }?.nameAr ?: user.majorId
                        val groupName = studyGroups.firstOrNull { it.id == user.groupId }?.nameAr
                            ?: user.groupId.ifBlank { "—" }
                        val canAssignRole = (actor.isSystemAdmin && user.uid != actor.uid && user.role != UserRole.SYSTEM_ADMIN) ||
                            (actor.isDean && user.uid != actor.uid &&
                                user.role in listOf(UserRole.STUDENT, UserRole.FACULTY_MEMBER, UserRole.DEPARTMENT_HEAD) &&
                                actor.canManageDepartmentHeadsIn(user.departmentId.ifBlank { activeDeptId })) ||
                            (actor.isDepartmentHead && user.uid != actor.uid &&
                                user.role in listOf(UserRole.STUDENT, UserRole.FACULTY_MEMBER) &&
                                user.departmentId in actor.assignedDepartmentIds)
                        val canApproveStudent = user.role == UserRole.STUDENT &&
                            actor.canApproveStudentsIn(user.departmentId.ifBlank { activeDeptId })

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(user.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${user.role.arabicLabel} • الرقم: ${user.studentNumber.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    VerificationStatusChip(status = user.verificationStatus)
                                }

                                Text(
                                    text = "$deptName • $majorName • $groupName • ${user.academicYear.arabicLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                if (user.role == UserRole.FACULTY_MEMBER && user.assignedCourseCodes.isNotEmpty()) {
                                    Text(
                                        text = "المقررات المسندة: ${user.assignedCourseCodes.joinToString("، ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                }

                                if (user.role == UserRole.DEAN) {
                                    val flags = buildList {
                                        if (user.canManageDepartmentHeads) add("إدارة الرؤساء")
                                        if (user.canApproveStudents) add("اعتماد الطلاب")
                                        if (user.canManageContentAndSchedules) add("المحتوى والجداول")
                                    }
                                    val statusLabel = when {
                                        flags.isEmpty() -> "عميد للمتابعة والقراءة فقط"
                                        user.hasExpiredDelegation() -> "تفويض منتهي: ${flags.joinToString(" • ")}"
                                        user.delegationExpiresAtMillis > 0L -> "تفويض ساري حتى ${ArabicDateTimeFormatter.formatDateTime(user.delegationExpiresAtMillis)}: ${flags.joinToString(" • ")}"
                                        else -> "تفويض دائم: ${flags.joinToString(" • ")}"
                                    }
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (user.hasExpiredDelegation()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                                    )
                                }

                                if ((user.verificationStatus == VerificationStatus.REJECTED ||
                                        user.verificationStatus == VerificationStatus.SUSPENDED) &&
                                    user.statusReason.isNotBlank()
                                ) {
                                    Text(
                                        text = "السبب: ${user.statusReason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (canApproveStudent) {
                                        if (user.verificationStatus != VerificationStatus.APPROVED) {
                                            Button(
                                                onClick = { onApproveStudent(user) },
                                                modifier = Modifier.weight(1f).testTag("approve_student_${user.uid}")
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("اعتماد")
                                            }
                                        }
                                        if (user.verificationStatus != VerificationStatus.REJECTED) {
                                            OutlinedButton(
                                                onClick = { onOpenStatusReasonDialog(user, VerificationStatus.REJECTED) },
                                                modifier = Modifier.weight(1f).testTag("reject_student_${user.uid}")
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("رفض")
                                            }
                                        }
                                        if (user.verificationStatus == VerificationStatus.APPROVED) {
                                            OutlinedButton(
                                                onClick = { onOpenStatusReasonDialog(user, VerificationStatus.SUSPENDED) },
                                                modifier = Modifier.weight(1f).testTag("suspend_student_${user.uid}")
                                            ) {
                                                Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("إيقاف")
                                            }
                                        }
                                    }
                                    if (canAssignRole) {
                                        OutlinedButton(
                                            onClick = { onOpenRoleDialog(user) },
                                            modifier = Modifier.weight(1f).testTag("assign_role_${user.uid}")
                                        ) {
                                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("تعديل الصلاحية")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminGovernanceTab(
    profile: UserProfile,
    activeDeptId: String,
    auditLogsState: UiState<List<AuditLogEntry>>,
    importBatchesState: UiState<List<ImportBatchRecord>>,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    onShowAddDept: () -> Unit,
    onShowAddMajor: () -> Unit,
    onShowAddGroup: () -> Unit,
    onExportCsvClick: () -> Unit,
    onRequestSeedSampleData: (() -> Unit)? = null
) {
    val canManageDeptStructure = profile.isSystemAdmin || profile.canManageDepartmentContentIn(activeDeptId)
    val batches = (importBatchesState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            OutlinedButton(
                onClick = onExportCsvClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_export_csv_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("تصدير تقرير إحصائي خالٍ من البيانات الشخصية (CSV)")
            }
        }

        if (onRequestSeedSampleData != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.admin_seed_sample_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = stringResource(R.string.admin_seed_sample_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = onRequestSeedSampleData,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("admin_seed_sample_data_button")
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.admin_seed_sample_button))
                        }
                    }
                }
            }
        }

        if (canManageDeptStructure) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("إدارة الهيكل الأكاديمي المرجعي", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "الأقسام: ${departments.size} • التخصصات: ${majors.size} • المجموعات: ${studyGroups.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (profile.isSystemAdmin) {
                                Button(onClick = onShowAddDept, modifier = Modifier.weight(1f)) {
                                    Text("إضافة قسم")
                                }
                            }
                            OutlinedButton(onClick = onShowAddMajor, modifier = Modifier.weight(1f)) {
                                Text("إضافة تخصص")
                            }
                            OutlinedButton(
                                onClick = onShowAddGroup,
                                modifier = Modifier.weight(1f).testTag("add_study_group_button")
                            ) {
                                Text("مجموعة A/B")
                            }
                        }
                    }
                }
            }
        }

        if (batches.isNotEmpty()) {
            item { Text("سجل عمليات الاستيراد (${batches.size})", style = MaterialTheme.typography.titleMedium) }
            items(batches.take(5), key = { "imp_${it.id}" }) { batch ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "${if (batch.importType == "STUDENT_ROSTER") "كشف طلاب" else "جدول محاضرات"}: ${batch.fileName}",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = "بواسطة ${batch.uploadedByName} • تم: ${batch.createdCount + batch.updatedCount} • تخطي: ${batch.skippedCount} • أخطاء: ${batch.failedCount}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Text("سجل التدقيق الإداري", style = MaterialTheme.typography.titleMedium) }

        when (auditLogsState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            is UiState.Error -> item {
                EmptyAcademicState(Icons.Rounded.History, "تعذر تحميل سجل التدقيق", auditLogsState.message)
            }
            is UiState.Success -> {
                if (auditLogsState.data.isEmpty()) {
                    item {
                        EmptyAcademicState(
                            Icons.Rounded.History,
                            "لا توجد عمليات مسجلة بعد",
                            "يتم توثيق عمليات النشر والاستيراد واعتماد الطلاب تلقائيًا."
                        )
                    }
                } else {
                    items(auditLogsState.data, key = { it.id }) { log ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(log.summary, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "المنفذ: ${log.actorName} • ${ArabicDateTimeFormatter.formatDateTime(log.createdAtMillis)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudentStatusReasonDialog(
    student: UserProfile,
    targetStatus: VerificationStatus,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember { mutableStateOf("") }
    val trimmed = reason.trim()
    val isValid = trimmed.length in 5..400
    val actionTitle = if (targetStatus == VerificationStatus.REJECTED) {
        "سبب رفض الانتساب: ${student.displayName}"
    } else {
        "سبب إيقاف الحساب: ${student.displayName}"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(actionTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "يرجى إدخال سبب واضح وموجز ليظهر للطالب في شاشة حالة الانتساب (من 5 إلى 400 حرف).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { if (it.length <= 400) reason = it },
                    label = { Text("سبب القرار *") },
                    minLines = 3,
                    supportingText = { Text("${trimmed.length} / 400 حرف") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("status_reason_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = { onConfirm(trimmed) },
                modifier = Modifier.testTag("confirm_status_reason_button")
            ) {
                Text(if (targetStatus == VerificationStatus.REJECTED) "تأكيد الرفض" else "تأكيد الإيقاف")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
