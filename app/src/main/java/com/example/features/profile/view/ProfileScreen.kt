package com.example.features.profile.view

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.core.model.AcademicYear
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.AffiliationRequestStatus
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.notifications.AcademicNotificationHelper
import com.example.core.preferences.ThemePreference
import com.example.core.ui.AcademicDropdownField
import com.example.core.ui.ArabicDateTimeFormatter
import com.example.core.ui.InteractiveQuickStatPill
import com.example.core.ui.VerificationStatusChip

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    email: String,
    colleges: List<College>,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup> = emptyList(),
    affiliationRequests: List<AffiliationChangeRequest> = emptyList(),
    isBusy: Boolean = false,
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    onSelectThemePreference: (ThemePreference) -> Unit = {},
    savedAnnouncementsCount: Int = 0,
    savedRegulationsCount: Int = 0,
    onOpenSavedAnnouncements: () -> Unit = {},
    onOpenSavedRegulations: () -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit,
    onSubmitAffiliationChangeRequest: (
        requestedStudentNumber: String,
        requestedCollegeId: String,
        requestedDepartmentId: String,
        requestedMajorId: String,
        requestedGroupId: String,
        requestedAcademicYear: AcademicYear,
        reason: String,
        onSubmitted: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onExportCsv: (Context, Uri) -> Unit = { _, _ -> },
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) onExportCsv(context, uri)
    }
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

    val collegeName = colleges.firstOrNull { it.id == profile.collegeId }?.nameAr ?: profile.collegeId
    val deptName = departments.firstOrNull { it.id == profile.departmentId }?.nameAr ?: profile.departmentId
    val majorName = majors.firstOrNull { it.id == profile.majorId }?.nameAr ?: profile.majorId
    val groupName = studyGroups.firstOrNull { it.id == profile.groupId }?.nameAr
        ?: profile.groupId.ifBlank { "غير محددة" }
    var showChangeRequestDialog by remember { mutableStateOf(false) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.size(60.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            if (email.isNotBlank()) {
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Text(
                                        text = profile.role.arabicLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                VerificationStatusChip(status = profile.verificationStatus)
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

                    if (profile.studentNumber.isNotBlank()) {
                        ProfileKeyValueRow("الرقم الجامعي", profile.studentNumber)
                    }
                    ProfileKeyValueRow("الكلية", collegeName.ifBlank { "غير محدد" })
                    ProfileKeyValueRow("القسم", deptName.ifBlank { "غير محدد" })
                    ProfileKeyValueRow("التخصص", majorName.ifBlank { "غير محدد" })
                    ProfileKeyValueRow("المجموعة الدراسية", groupName)
                    ProfileKeyValueRow("السنة الدراسية", profile.academicYear.arabicLabel)
                    if (profile.assignedDepartmentIds.isNotEmpty()) {
                        val managedNames = profile.assignedDepartmentIds.mapNotNull { id ->
                            departments.firstOrNull { it.id == id }?.nameAr
                        }.joinToString("، ")
                        ProfileKeyValueRow("الأقسام المسندة", managedNames.ifBlank { "${profile.assignedDepartmentIds.size} أقسام" })
                    }
                    if (profile.isFacultyMember && profile.assignedCourseCodes.isNotEmpty()) {
                        ProfileKeyValueRow("المقررات المسندة", profile.assignedCourseCodes.joinToString("، "))
                    }
                    if (profile.isDean) {
                        val activeFlags = buildList {
                            if (profile.canManageDepartmentHeads) add("إدارة الرؤساء وأعضاء التدريس")
                            if (profile.canApproveStudents) add("اعتماد الطلاب")
                            if (profile.canManageContentAndSchedules) add("المحتوى والجداول")
                        }
                        ProfileKeyValueRow(
                            "تفويضات العميد",
                            if (activeFlags.isEmpty()) "إشراف وقراءة فقط" else activeFlags.joinToString(" • ")
                        )
                        if (profile.delegationExpiresAtMillis > 0L) {
                            ProfileKeyValueRow(
                                "انتهاء التفويض",
                                if (profile.hasExpiredDelegation()) {
                                    "منتهي (${ArabicDateTimeFormatter.formatDateTime(profile.delegationExpiresAtMillis)})"
                                } else {
                                    ArabicDateTimeFormatter.formatDateTime(profile.delegationExpiresAtMillis)
                                }
                            )
                        }
                    }
                    if (profile.statusReason.isNotBlank()) {
                        ProfileKeyValueRow("سبب الحالة الإدارية", profile.statusReason)
                    }
                    if (profile.isIdentityLockedForStudentEdit()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (profile.rosterBound) {
                                        "سجل مربوط ومعتمد (للقراءة فقط) — التعديل يتم عبر طلب إداري معتمد."
                                    } else {
                                        "الانتساب معتمد (للقراءة فقط) — يمكنك رفع طلب تعديل لرئاسة القسم."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (!profile.isStaff && !profile.isFacultyMember) {
                OutlinedButton(
                    onClick = { showChangeRequestDialog = true },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("open_affiliation_request_button")
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("طلب تعديل الانتساب / المجموعة")
                }

                if (affiliationRequests.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "طلبات تعديل الانتساب المقدمة",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            affiliationRequests.forEach { req ->
                                val reqDeptName = departments.firstOrNull { it.id == req.requestedDepartmentId }?.nameAr
                                    ?: req.requestedDepartmentId
                                val reqGroupName = studyGroups.firstOrNull { it.id == req.requestedGroupId }?.nameAr
                                    ?: req.requestedGroupId.ifBlank { "بدون مجموعة" }
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "$reqDeptName • $reqGroupName",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = req.status.arabicLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = when (req.status) {
                                                    AffiliationRequestStatus.APPROVED -> MaterialTheme.colorScheme.primary
                                                    AffiliationRequestStatus.REJECTED -> MaterialTheme.colorScheme.error
                                                    AffiliationRequestStatus.PENDING -> MaterialTheme.colorScheme.secondary
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Text(
                                            text = "السبب: ${req.reason}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (req.reviewNote.isNotBlank()) {
                                            Text(
                                                text = "ملاحظة المراجع: ${req.reviewNote}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_saved_items_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.saved_items_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.saved_items_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InteractiveQuickStatPill(
                            icon = Icons.Rounded.Campaign,
                            label = stringResource(R.string.saved_announcements_count, savedAnnouncementsCount),
                            countText = "$savedAnnouncementsCount",
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            onClick = onOpenSavedAnnouncements,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_open_saved_announcements")
                        )
                        InteractiveQuickStatPill(
                            icon = Icons.Rounded.Gavel,
                            label = stringResource(R.string.saved_regulations_count, savedRegulationsCount),
                            countText = "$savedRegulationsCount",
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            onClick = onOpenSavedRegulations,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_open_saved_regulations")
                        )
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("theme_preference_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.theme_section_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.theme_section_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val themeOptions = listOf(
                        Triple(ThemePreference.SYSTEM, R.string.theme_mode_system, Icons.Rounded.BrightnessAuto),
                        Triple(ThemePreference.LIGHT, R.string.theme_mode_light, Icons.Rounded.LightMode),
                        Triple(ThemePreference.DARK, R.string.theme_mode_dark, Icons.Rounded.DarkMode)
                    )
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("theme_mode_segmented_row")
                    ) {
                        themeOptions.forEachIndexed { index, (option, labelRes, icon) ->
                            val selected = themePreference == option
                            SegmentedButton(
                                selected = selected,
                                onClick = { onSelectThemePreference(option) },
                                shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                                icon = {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("theme_mode_${option.name.lowercase()}")
                            ) {
                                Text(
                                    text = stringResource(labelRes),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("استلام تنبيهات القسم", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "تشغيل أو إيقاف التنبيهات الفورية للمنشورات المستهدفة",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = profile.notificationsEnabled,
                            onCheckedChange = { enabled ->
                                onToggleNotifications(enabled)
                                if (enabled && !hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            modifier = Modifier.testTag("notifications_switch")
                        )
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && profile.notificationsEnabled && !hasNotificationPermission) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "إذن إشعارات الجهاز غير مفعّل حاليًا",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            OutlinedButton(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.testTag("profile_grant_notifications_button")
                            ) {
                                Text("السماح")
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = { csvLauncher.launch("academic_summary_${profile.role.name.lowercase()}.csv") },
                enabled = !isBusy,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("profile_export_csv_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("تصدير ملخص أكاديمي CSV")
            }

            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("profile_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("تسجيل الخروج")
            }
        }
    }

    if (showChangeRequestDialog) {
        AffiliationChangeRequestDialog(
            profile = profile,
            colleges = colleges,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            isBusy = isBusy,
            onDismiss = { showChangeRequestDialog = false },
            onSubmit = { no, col, dept, maj, grp, year, reason ->
                onSubmitAffiliationChangeRequest(no, col, dept, maj, grp, year, reason) {
                    showChangeRequestDialog = false
                }
            }
        )
    }
}

@Composable
private fun AffiliationChangeRequestDialog(
    profile: UserProfile,
    colleges: List<College>,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String, String, String, String, String, AcademicYear, String) -> Unit
) {
    var requestedNo by remember { mutableStateOf(profile.studentNumber) }
    var selectedCollegeId by remember { mutableStateOf(profile.collegeId.ifBlank { colleges.firstOrNull()?.id.orEmpty() }) }
    var selectedDeptId by remember { mutableStateOf(profile.departmentId) }
    val filteredDepts = remember(departments, selectedCollegeId) {
        departments.filter { it.collegeId == selectedCollegeId }
    }
    var selectedMajorId by remember { mutableStateOf(profile.majorId) }
    val filteredMajors = remember(majors, selectedDeptId) {
        majors.filter { it.departmentId == selectedDeptId }
    }
    var selectedGroupId by remember { mutableStateOf(profile.groupId) }
    val filteredGroups = remember(studyGroups, selectedDeptId, selectedMajorId) {
        studyGroups.filter {
            it.departmentId == selectedDeptId && (it.majorId.isBlank() || it.majorId == selectedMajorId)
        }
    }
    var selectedYear by remember {
        mutableStateOf(if (profile.academicYear == AcademicYear.ALL) AcademicYear.YEAR_1 else profile.academicYear)
    }
    var reason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("طلب تعديل الانتساب الأكاديمي") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "ملاحظة: نقل الطالب إلى قسم آخر يتطلب اعتماد مسؤول النظام، أما تعديل التخصص أو المجموعة فيراجعه رئيس القسم.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = requestedNo,
                    onValueChange = { requestedNo = it },
                    label = { Text("الرقم الجامعي") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                AcademicDropdownField(
                    label = "الكلية",
                    selectedLabel = colleges.firstOrNull { it.id == selectedCollegeId }?.nameAr.orEmpty(),
                    options = colleges.map { it.id to it.nameAr },
                    onOptionSelected = { id ->
                        selectedCollegeId = id
                        val nextDept = departments.firstOrNull { it.collegeId == id }?.id.orEmpty()
                        selectedDeptId = nextDept
                        selectedMajorId = majors.firstOrNull { it.departmentId == nextDept }?.id.orEmpty()
                        selectedGroupId = ""
                    },
                    testTag = "change_req_college"
                )
                AcademicDropdownField(
                    label = "القسم",
                    selectedLabel = filteredDepts.firstOrNull { it.id == selectedDeptId }?.nameAr.orEmpty(),
                    options = filteredDepts.map { it.id to it.nameAr },
                    onOptionSelected = { id ->
                        selectedDeptId = id
                        selectedMajorId = majors.firstOrNull { it.departmentId == id }?.id.orEmpty()
                        selectedGroupId = ""
                    },
                    testTag = "change_req_dept"
                )
                AcademicDropdownField(
                    label = "التخصص",
                    selectedLabel = filteredMajors.firstOrNull { it.id == selectedMajorId }?.nameAr.orEmpty(),
                    options = filteredMajors.map { it.id to it.nameAr },
                    onOptionSelected = {
                        selectedMajorId = it
                        selectedGroupId = ""
                    },
                    testTag = "change_req_major"
                )
                if (filteredGroups.isNotEmpty()) {
                    AcademicDropdownField(
                        label = "المجموعة الدراسية",
                        selectedLabel = filteredGroups.firstOrNull { it.id == selectedGroupId }?.nameAr ?: "غير محددة",
                        options = listOf("" to "غير محددة") + filteredGroups.map { it.id to it.nameAr },
                        onOptionSelected = { selectedGroupId = it },
                        testTag = "change_req_group"
                    )
                }
                AcademicDropdownField(
                    label = "السنة الدراسية",
                    selectedLabel = selectedYear.arabicLabel,
                    options = AcademicYear.selectableStudentYears.map { it.name to it.arabicLabel },
                    onOptionSelected = { selectedYear = AcademicYear.fromRaw(it) },
                    testTag = "change_req_year"
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("سبب الطلب") },
                    minLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("change_req_reason_input")
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isBusy,
                onClick = {
                    onSubmit(
                        requestedNo,
                        selectedCollegeId,
                        selectedDeptId,
                        selectedMajorId,
                        selectedGroupId,
                        selectedYear,
                        reason
                    )
                },
                modifier = Modifier.testTag("submit_affiliation_request_button")
            ) { Text("إرسال الطلب") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}

@Composable
private fun ProfileKeyValueRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
