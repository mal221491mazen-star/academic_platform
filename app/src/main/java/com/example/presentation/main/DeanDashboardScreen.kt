package com.example.presentation.main

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademicPost
import com.example.domain.model.AffiliationChangeRequest
import com.example.domain.model.AffiliationRequestStatus
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.ImportBatchRecord
import com.example.domain.model.NotificationDispatchLog
import com.example.domain.model.PostStatus
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.presentation.common.ArabicDateTimeFormatter
import com.example.presentation.common.EmptyAcademicState
import com.example.presentation.common.UiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeanDashboardScreen(
    profile: UserProfile,
    departments: List<Department>,
    selectedDeptId: String,
    managedUsersState: UiState<List<UserProfile>>,
    departmentRosterState: UiState<List<StudentRosterEntry>>,
    schedulesState: UiState<List<CourseScheduleEntry>>,
    postsState: UiState<List<AcademicPost>>,
    importBatchesState: UiState<List<ImportBatchRecord>>,
    affiliationRequestsState: UiState<List<AffiliationChangeRequest>>,
    notificationDispatchesState: UiState<List<NotificationDispatchLog>>,
    onSelectDepartment: (String) -> Unit,
    onOpenRoleDialog: (UserProfile) -> Unit,
    onExportCsv: (Context, Uri) -> Unit = { _, _ -> },
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsv(context, uri)
    }

    val visibleDepartments = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }
    val activeDept = visibleDepartments.firstOrNull { it.id == selectedDeptId }
        ?: visibleDepartments.firstOrNull()
    val activeDeptId = activeDept?.id.orEmpty()

    val users = (managedUsersState as? UiState.Success)?.data.orEmpty()
    val roster = (departmentRosterState as? UiState.Success)?.data.orEmpty()
    val schedules = (schedulesState as? UiState.Success)?.data.orEmpty()
        .filter { activeDeptId.isBlank() || it.departmentId == activeDeptId }
    val posts = (postsState as? UiState.Success)?.data.orEmpty()
        .filter { activeDeptId.isBlank() || it.departmentId == activeDeptId }
    val batches = (importBatchesState as? UiState.Success)?.data.orEmpty()
        .filter { activeDeptId.isBlank() || it.departmentId == activeDeptId }
    val requests = (affiliationRequestsState as? UiState.Success)?.data.orEmpty()
    val dispatches = (notificationDispatchesState as? UiState.Success)?.data.orEmpty()
        .filter { activeDeptId.isBlank() || it.departmentId == activeDeptId }

    val deptStaff = remember(users, activeDeptId) {
        users.filter {
            (it.role == UserRole.DEPARTMENT_HEAD || it.role == UserRole.FACULTY_MEMBER) &&
                (activeDeptId.isBlank() || activeDeptId in it.assignedDepartmentIds || it.departmentId == activeDeptId)
        }
    }
    val approvedStudents = users.count { it.role == UserRole.STUDENT && it.verificationStatus == VerificationStatus.APPROVED }
    val pendingStudents = users.count { it.role == UserRole.STUDENT && it.verificationStatus == VerificationStatus.PENDING }
    val pendingChangeRequests = requests.count { it.status == AffiliationRequestStatus.PENDING }
    val canManageHeads = activeDeptId.isNotBlank() && profile.canManageDepartmentHeadsIn(activeDeptId)
    val canApproveStudents = activeDeptId.isNotBlank() && profile.canApproveStudentsIn(activeDeptId)
    val canManageContent = activeDeptId.isNotBlank() && profile.canManageDepartmentContentIn(activeDeptId)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("لوحة إشراف العميد والتقارير") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("dean_dashboard_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { csvLauncher.launch("dean_report_${activeDeptId.ifBlank { "all" }}.csv") },
                        modifier = Modifier.testTag("dean_export_csv_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = "تصدير CSV")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .widthIn(max = 840.dp)
                    .fillMaxSize()
            ) {
                if (visibleDepartments.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "الأقسام المشمولة بإشرافك (${visibleDepartments.size}):",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(visibleDepartments, key = { it.id }) { dept ->
                                    FilterChip(
                                        selected = activeDeptId == dept.id,
                                        onClick = { onSelectDepartment(dept.id) },
                                        label = { Text(dept.nameAr) },
                                        modifier = Modifier.testTag("dean_dept_chip_${dept.id}")
                                    )
                                }
                            }
                        }
                    }
                } else {
                    item {
                        EmptyAcademicState(
                            icon = Icons.Rounded.School,
                            title = "لا توجد أقسام مسندة بعد",
                            subtitle = "تواصل مع مسؤول النظام لإسناد الأقسام التي تشرف عليها."
                        )
                    }
                }

                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                val activeDelegations = buildList {
                                    if (canManageHeads) add("إدارة الرؤساء وأعضاء التدريس")
                                    if (canApproveStudents) add("اعتماد الطلاب")
                                    if (canManageContent) add("المحتوى والجداول")
                                }
                                Text(
                                    text = if (profile.isSystemAdmin) {
                                        "نطاق الصلاحية: إشراف كامل لمسؤول النظام على ${activeDept?.nameAr ?: "جميع الأقسام"}"
                                    } else if (activeDelegations.isNotEmpty()) {
                                        "التفويضات الفعّالة: ${activeDelegations.joinToString(" • ")}"
                                    } else {
                                        "نطاق الصلاحية: إشراف واطّلاع فقط على تقارير وجداول ومنشورات ${activeDept?.nameAr ?: "الأقسام المسندة"}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                if (profile.isDean && profile.delegationExpiresAtMillis > 0L) {
                                    Text(
                                        text = if (profile.hasExpiredDelegation()) {
                                            "انتهت صلاحية التفويضات بتاريخ: ${ArabicDateTimeFormatter.formatDateTime(profile.delegationExpiresAtMillis)}"
                                        } else {
                                            "صلاحية التفويض سارية حتى: ${ArabicDateTimeFormatter.formatDateTime(profile.delegationExpiresAtMillis)}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (profile.hasExpiredDelegation()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeanMetricTile("في الكشف المستورد", roster.size.toString(), Icons.Rounded.Badge, Modifier.weight(1f))
                        DeanMetricTile("حسابات معتمدة", approvedStudents.toString(), Icons.Rounded.School, Modifier.weight(1f))
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeanMetricTile("حصص الجدول", schedules.count { it.active }.toString(), Icons.Rounded.CalendarMonth, Modifier.weight(1f))
                        DeanMetricTile("إعلانات منشورة", posts.count { it.status == PostStatus.PUBLISHED }.toString(), Icons.Rounded.Campaign, Modifier.weight(1f))
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DeanMetricTile("طلبات قيد المراجعة", (pendingStudents + pendingChangeRequests).toString(), Icons.Rounded.AdminPanelSettings, Modifier.weight(1f))
                        DeanMetricTile("عمليات استيراد", batches.size.toString(), Icons.Rounded.UploadFile, Modifier.weight(1f))
                    }
                }

                item {
                    Text(
                        text = "الكادر الأكاديمي بالقسم (${deptStaff.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (deptStaff.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "لا يوجد رئيس قسم أو عضو هيئة تدريس معيّن حاليًا لهذا القسم.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(deptStaff, key = { it.uid }) { head ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${head.displayName} (${head.role.arabicLabel})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = if (head.role == UserRole.FACULTY_MEMBER && head.assignedCourseCodes.isNotEmpty()) {
                                            "المقررات: ${head.assignedCourseCodes.joinToString("، ")}"
                                        } else {
                                            "الأقسام: ${head.assignedDepartmentIds.joinToString("، ")}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (canManageHeads && head.uid != profile.uid) {
                                    OutlinedButton(
                                        onClick = { onOpenRoleDialog(head) },
                                        modifier = Modifier.testTag("dean_manage_head_${head.uid}")
                                    ) {
                                        Text("تعديل")
                                    }
                                }
                            }
                        }
                    }
                }

                if (canManageHeads) {
                    val promotableCandidates = users.filter {
                        it.role == UserRole.STUDENT &&
                            it.uid != profile.uid &&
                            it.departmentId == activeDeptId
                    }
                    if (promotableCandidates.isNotEmpty()) {
                        item {
                            Text(
                                text = "اعتماد رئيس قسم من منسوبي القسم",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(promotableCandidates.take(5), key = { "cand_${it.uid}" }) { candidate ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(candidate.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            text = "الرقم: ${candidate.studentNumber.ifBlank { "-" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenRoleDialog(candidate) },
                                        modifier = Modifier.testTag("dean_promote_${candidate.uid}")
                                    ) {
                                        Text("تعيين كرئيس قسم")
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = "تقارير الإشعارات وسجلات الاستيراد (${dispatches.size} إشعار • ${batches.size} دفعة)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(batches.take(5), key = { "batch_${it.id}" }) { batch ->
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
                                text = "${if (batch.importType == "STUDENT_ROSTER") "استيراد طلاب" else "استيراد جدول"}: ${batch.fileName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "الرافع: ${batch.uploadedByName} • تم: ${batch.createdCount + batch.updatedCount} • أخطاء: ${batch.failedCount}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (batch.createdAtMillis > 0L) {
                                Text(
                                    text = ArabicDateTimeFormatter.formatDateTime(batch.createdAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }

                items(dispatches.take(5), key = { "disp_${it.id}" }) { log ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(log.summary, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                                Text(
                                    text = "المستهدفون: ${log.targetedCount} • الجمهور: ${log.audienceKey}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                item { Spacer(modifier = Modifier.height(24.dp)) }
            }
        }
    }
}

@Composable
private fun DeanMetricTile(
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
