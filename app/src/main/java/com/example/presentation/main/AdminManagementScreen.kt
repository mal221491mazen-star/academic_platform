package com.example.presentation.main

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademicPost
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.College
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.presentation.common.ArabicDateTimeFormatter
import com.example.presentation.common.EmptyAcademicState
import com.example.presentation.common.UiState
import com.example.presentation.common.VerificationStatusChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminManagementScreen(
    profile: UserProfile,
    colleges: List<College>,
    departments: List<Department>,
    majors: List<Major>,
    selectedDeptId: String,
    postsState: UiState<List<AcademicPost>>,
    managedUsersState: UiState<List<UserProfile>>,
    auditLogsState: UiState<List<AuditLogEntry>>,
    onSelectDepartment: (String) -> Unit,
    onCreatePost: () -> Unit,
    onSeedSamplePosts: () -> Unit,
    onOpenPost: (AcademicPost) -> Unit,
    onReviewStudent: (UserProfile, VerificationStatus) -> Unit,
    onAssignRole: (UserProfile, UserRole, VerificationStatus, List<String>) -> Unit,
    onAddDepartment: (String, String, String) -> Unit,
    onAddMajor: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val managedDepartments = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }

    var roleDialogTarget by remember { mutableStateOf<UserProfile?>(null) }
    var showAddDeptDialog by remember { mutableStateOf(false) }
    var showAddMajorDialog by remember { mutableStateOf(false) }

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
                            selected = selectedDeptId == dept.id,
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
                    text = { Text("المنشورات") },
                    modifier = Modifier.testTag("admin_tab_posts")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("الطلاب") },
                    modifier = Modifier.testTag("admin_tab_students")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("الحوكمة والتدقيق") },
                    modifier = Modifier.testTag("admin_tab_governance")
                )
            }

            when (selectedTab) {
                0 -> AdminPostsTab(
                    postsState = postsState,
                    usersState = managedUsersState,
                    departments = departments,
                    majors = majors,
                    onCreatePost = onCreatePost,
                    onSeedSamplePosts = onSeedSamplePosts,
                    onOpenPost = onOpenPost
                )
                1 -> AdminStudentsTab(
                    actor = profile,
                    usersState = managedUsersState,
                    departments = departments,
                    majors = majors,
                    onReviewStudent = onReviewStudent,
                    onOpenRoleDialog = { roleDialogTarget = it }
                )
                2 -> AdminGovernanceTab(
                    profile = profile,
                    auditLogsState = auditLogsState,
                    departments = departments,
                    majors = majors,
                    onShowAddDept = { showAddDeptDialog = true },
                    onShowAddMajor = { showAddMajorDialog = true }
                )
            }
        }
    }

    roleDialogTarget?.let { targetUser ->
        RoleAssignmentDialog(
            targetUser = targetUser,
            departments = departments,
            onDismiss = { roleDialogTarget = null },
            onConfirm = { newRole, newStatus, assignedIds ->
                onAssignRole(targetUser, newRole, newStatus, assignedIds)
                roleDialogTarget = null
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
        AddMajorDialog(
            departments = departments,
            onDismiss = { showAddMajorDialog = false },
            onConfirm = { dept, name ->
                onAddMajor(dept.collegeId, dept.id, name)
                showAddMajorDialog = false
            }
        )
    }
}

@Composable
private fun AdminPostsTab(
    postsState: UiState<List<AcademicPost>>,
    usersState: UiState<List<UserProfile>>,
    departments: List<Department>,
    majors: List<Major>,
    onCreatePost: () -> Unit,
    onSeedSamplePosts: () -> Unit,
    onOpenPost: (AcademicPost) -> Unit
) {
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
    val users = (usersState as? UiState.Success)?.data.orEmpty()
    val approvedStudents = users.count { it.role == UserRole.STUDENT && it.verificationStatus == VerificationStatus.APPROVED }
    val pendingStudents = users.count { it.role == UserRole.STUDENT && it.verificationStatus == VerificationStatus.PENDING }
    val publishedPosts = posts.count { it.status == PostStatus.PUBLISHED }
    val activeTasks = posts.count { it.category == PostCategory.TASK && it.status == PostStatus.PUBLISHED }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // FR-025: Administrative Statistics Overview
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile("طلاب معتمدون", approvedStudents.toString(), Icons.Rounded.HowToReg, Modifier.weight(1f))
                StatTile("قيد المراجعة", pendingStudents.toString(), Icons.Rounded.Group, Modifier.weight(1f))
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatTile("منشورات منشورة", publishedPosts.toString(), Icons.AutoMirrored.Rounded.Article, Modifier.weight(1f))
                StatTile("مهام نشطة", activeTasks.toString(), Icons.Rounded.AutoAwesome, Modifier.weight(1f))
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onCreatePost,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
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
                            .height(50.dp)
                            .testTag("seed_demo_posts_button")
                    ) {
                        Text("نشر أمثلة تجريبية")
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
                            "ابدأ بإنشاء إعلان أو جدول أو لائحة أو مهمة موجهة لطلاب القسم."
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
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
    usersState: UiState<List<UserProfile>>,
    departments: List<Department>,
    majors: List<Major>,
    onReviewStudent: (UserProfile, VerificationStatus) -> Unit,
    onOpenRoleDialog: (UserProfile) -> Unit
) {
    when (usersState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> EmptyAcademicState(Icons.Rounded.Group, "تعذر تحميل قائمة الطلاب", usersState.message)
        is UiState.Success -> {
            val users = usersState.data.sortedBy { it.verificationStatus != VerificationStatus.PENDING }
            if (users.isEmpty()) {
                EmptyAcademicState(
                    Icons.Rounded.Group,
                    "لا توجد طلبات انتساب حاليًا",
                    "عندما يسجل الطلاب بياناتهم الأكاديمية ستظهر طلباتهم هنا للمراجعة والاعتماد."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(users, key = { it.uid }) { user ->
                        val deptName = departments.firstOrNull { it.id == user.departmentId }?.nameAr ?: user.departmentId
                        val majorName = majors.firstOrNull { it.id == user.majorId }?.nameAr ?: user.majorId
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
                                    text = "$deptName • $majorName • ${user.academicYear.arabicLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (user.role == UserRole.STUDENT && actor.canManageDepartment(user.departmentId)) {
                                        if (user.verificationStatus != VerificationStatus.APPROVED) {
                                            Button(
                                                onClick = { onReviewStudent(user, VerificationStatus.APPROVED) },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("approve_student_${user.uid}")
                                            ) {
                                                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("اعتماد")
                                            }
                                        }
                                        if (user.verificationStatus != VerificationStatus.REJECTED) {
                                            OutlinedButton(
                                                onClick = { onReviewStudent(user, VerificationStatus.REJECTED) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("رفض")
                                            }
                                        }
                                        if (user.verificationStatus == VerificationStatus.APPROVED) {
                                            OutlinedButton(
                                                onClick = { onReviewStudent(user, VerificationStatus.SUSPENDED) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("إيقاف")
                                            }
                                        }
                                    }
                                    if (actor.isSystemAdmin && user.uid != actor.uid) {
                                        OutlinedButton(
                                            onClick = { onOpenRoleDialog(user) },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("الدور")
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
    auditLogsState: UiState<List<AuditLogEntry>>,
    departments: List<Department>,
    majors: List<Major>,
    onShowAddDept: () -> Unit,
    onShowAddMajor: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (profile.isSystemAdmin) {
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
                            text = "الأقسام الحالية: ${departments.size} • التخصصات الحالية: ${majors.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(onClick = onShowAddDept, modifier = Modifier.weight(1f)) {
                                Text("إضافة قسم")
                            }
                            OutlinedButton(onClick = onShowAddMajor, modifier = Modifier.weight(1f)) {
                                Text("إضافة تخصص")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("سجل التدقيق الإداري", style = MaterialTheme.typography.titleMedium)
        }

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
                            "يتم توثيق عمليات النشر والتعديل واعتماد الطلاب تلقائيًا."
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
private fun RoleAssignmentDialog(
    targetUser: UserProfile,
    departments: List<Department>,
    onDismiss: () -> Unit,
    onConfirm: (UserRole, VerificationStatus, List<String>) -> Unit
) {
    var selectedRole by remember {
        mutableStateOf(
            if (targetUser.role == UserRole.SYSTEM_ADMIN) UserRole.DEPARTMENT_HEAD else targetUser.role
        )
    }
    val selectedDepts = remember {
        mutableStateListOf<String>().apply { addAll(targetUser.assignedDepartmentIds) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("تحديد صلاحية ${targetUser.displayName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(UserRole.STUDENT, UserRole.DEPARTMENT_HEAD).forEach { role ->
                    FilterChip(
                        selected = selectedRole == role,
                        onClick = { selectedRole = role },
                        label = { Text(role.arabicLabel) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Text(
                    text = "ملاحظة: ترقية مشرف النظام تتم عبر الخادم الموثوق فقط (Admin SDK).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (selectedRole == UserRole.DEPARTMENT_HEAD) {
                    Text("الأقسام المسندة:", style = MaterialTheme.typography.labelLarge)
                    departments.forEach { dept ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = dept.id in selectedDepts,
                                onCheckedChange = { checked ->
                                    if (checked) selectedDepts.add(dept.id)
                                    else selectedDepts.remove(dept.id)
                                }
                            )
                            Text(dept.nameAr, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(selectedRole, VerificationStatus.APPROVED, selectedDepts.toList())
                }
            ) { Text("حفظ") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun AddDepartmentDialog(
    colleges: List<College>,
    onDismiss: () -> Unit,
    onConfirm: (String, String, String) -> Unit
) {
    var selectedCollegeId by remember { mutableStateOf(colleges.firstOrNull()?.id.orEmpty()) }
    var nameAr by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة قسم أكاديمي جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                colleges.forEach { col ->
                    FilterChip(
                        selected = selectedCollegeId == col.id,
                        onClick = { selectedCollegeId = col.id },
                        label = { Text(col.nameAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم القسم بالعربية") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("رمز القسم (مثال: CS)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selectedCollegeId, nameAr, code) }) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun AddMajorDialog(
    departments: List<Department>,
    onDismiss: () -> Unit,
    onConfirm: (Department, String) -> Unit
) {
    var selectedDept by remember { mutableStateOf(departments.firstOrNull()) }
    var nameAr by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("إضافة تخصص جديد") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                departments.forEach { dept ->
                    FilterChip(
                        selected = selectedDept?.id == dept.id,
                        onClick = { selectedDept = dept },
                        label = { Text(dept.nameAr) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = nameAr,
                    onValueChange = { nameAr = it },
                    label = { Text("اسم التخصص بالعربية") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { selectedDept?.let { onConfirm(it, nameAr) } }
            ) { Text("إضافة") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
