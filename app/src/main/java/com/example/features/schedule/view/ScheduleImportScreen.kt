package com.example.features.schedule.view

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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.Department
import com.example.core.model.UserProfile
import com.example.features.schedule.model.ScheduleImportRowStatus
import com.example.features.schedule.model.ScheduleImportUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleImportScreen(
    profile: UserProfile,
    departments: List<Department>,
    selectedDeptId: String,
    uiState: ScheduleImportUiState,
    onPickFile: (Uri, String, String) -> Unit,
    onCommitImport: (String, Boolean, String, String) -> Unit,
    onClearPreview: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val manageableDepts = remember(departments, profile) {
        departments.filter { profile.canManageDepartment(it.id) }
    }
    var activeDeptId by remember(selectedDeptId, manageableDepts) {
        mutableStateOf(
            selectedDeptId.takeIf { id -> manageableDepts.any { it.id == id } }
                ?: manageableDepts.firstOrNull()?.id.orEmpty()
        )
    }
    var academicTermInput by remember { mutableStateOf("الفصل الأول 2025/2026") }
    var sendNotification by remember { mutableStateOf(true) }
    var notifTitle by remember { mutableStateOf("تحديث جدول المحاضرات") }
    var notifBody by remember { mutableStateOf("تم نشر أو تحديث جدول المحاضرات الأسبوعي للقسم. يرجى مراجعة المواعيد والقاعات في تبويب الجدول.") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activeDeptId.isNotBlank()) {
            onPickFile(uri, activeDeptId, academicTermInput)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("استيراد جدول المحاضرات (Excel)") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("schedule_import_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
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
                if (manageableDepts.size > 1) {
                    item {
                        Text("القسم المستهدف للجدول:", style = MaterialTheme.typography.labelLarge)
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(manageableDepts, key = { it.id }) { dept ->
                                FilterChip(
                                    selected = activeDeptId == dept.id,
                                    onClick = { activeDeptId = dept.id },
                                    label = { Text(dept.nameAr) }
                                )
                            }
                        }
                    }
                }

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
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("تنسيق ملف الجدول (.xlsx / .csv)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "الأعمدة: رمز المقرر • اسم المقرر • القسم • التخصص (أو مشترك) • السنة الدراسية • المجموعة (A/B) • اليوم • وقت البداية • وقت النهاية • القاعة أو المختبر • نوع الجلسة (محاضرة/مختبر/تطبيق).\n" +
                                    "اختياري: اسم المدرس • الفصل الدراسي.\n" +
                                    "يكشف النظام تلقائيًا تعارضات القاعات والمدرسين والمجموعات ويحفظ الجدول قبل إرسال الإشعار.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = academicTermInput,
                                onValueChange = { academicTermInput = it },
                                label = { Text("الفصل الدراسي الافتراضي") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    filePickerLauncher.launch(
                                        arrayOf(
                                            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            "application/vnd.ms-excel",
                                            "application/octet-stream",
                                            "application/zip",
                                            "text/csv",
                                            "text/comma-separated-values",
                                            "text/plain",
                                            "*/*"
                                        )
                                    )
                                },
                                enabled = !uiState.isParsing && !uiState.isCommitting && activeDeptId.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("pick_schedule_excel_button")
                            ) {
                                if (uiState.isParsing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("جارٍ تحليل الجدول وكشف التعارضات...")
                                } else {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("اختيار ملف الجدول (XLSX / CSV)")
                                }
                            }
                        }
                    }
                }

                uiState.parseError?.let { err ->
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }

                uiState.commitResult?.let { res ->
                    item {
                        val batch = res.batchOutcome
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("تم حفظ الجدول (${batch.batchId})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "مضاف: ${batch.createdCount} • محدّث: ${batch.updatedCount} • مطابق: ${batch.skippedCount} • متعذر/متعارض: ${batch.failedCount}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (res.dispatchAttempted) {
                                    Text(
                                        text = if (res.dispatchSucceeded) {
                                            "تم إرسال إشعار النشر بنجاح للجمهور المستهدف (العدد المتوقع: ${res.targetedStudentCount} طالب)."
                                        } else {
                                            res.dispatchErrorMessage ?: "فشل إرسال الإشعار مع بقاء الجدول محفوظًا."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (res.dispatchSucceeded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                uiState.analysis?.let { analysis ->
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
                                Text(
                                    text = "معاينة: ${analysis.fileName} (${analysis.formatLabel})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                if (analysis.missingRequiredColumns.isNotEmpty()) {
                                    Text(
                                        text = "أعمدة إلزامية مفقودة: ${analysis.missingRequiredColumns.joinToString("، ")}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Text(
                                        text = "الإجمالي: ${analysis.totalRows} | جديد: ${analysis.newCount} | تحديث: ${analysis.updateCount} | مطابق: ${analysis.unchangedCount} | تعارضات: ${analysis.conflictCount} | مكرر: ${analysis.duplicateCount} | أخطاء: ${analysis.errorCount}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }

                                if (analysis.publishableEntries.isNotEmpty()) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                    Column {
                                                        Text("إشعار الطلاب المستهدفين", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                                        Text(
                                                            text = "الجمهور المتوقع استلامه: ${uiState.estimatedAudienceCount} طالب",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                }
                                                Switch(
                                                    checked = sendNotification,
                                                    onCheckedChange = { sendNotification = it },
                                                    modifier = Modifier.testTag("schedule_import_notify_switch")
                                                )
                                            }
                                            if (sendNotification) {
                                                OutlinedTextField(
                                                    value = notifTitle,
                                                    onValueChange = { notifTitle = it },
                                                    label = { Text("عنوان الإشعار") },
                                                    singleLine = true,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                                OutlinedTextField(
                                                    value = notifBody,
                                                    onValueChange = { notifBody = it },
                                                    label = { Text("نص الإشعار") },
                                                    maxLines = 3,
                                                    modifier = Modifier.fillMaxWidth()
                                                )
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = {
                                            onCommitImport(activeDeptId, sendNotification, notifTitle, notifBody)
                                        },
                                        enabled = !uiState.isCommitting && analysis.publishableEntries.isNotEmpty() && analysis.missingRequiredColumns.isEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("commit_schedule_import_button")
                                    ) {
                                        if (uiState.isCommitting) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Text("اعتماد ونشر (${analysis.publishableEntries.size})")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onClearPreview,
                                        enabled = !uiState.isCommitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("cancel_schedule_import_button")
                                    ) {
                                        Text("إلغاء")
                                    }
                                }
                            }
                        }
                    }

                    items(analysis.rows, key = { "${it.rowNumber}_${it.rawCourseCode}_${it.rawDay}_${it.rawStartTime}" }) { row ->
                        val statusColor = when (row.status) {
                            ScheduleImportRowStatus.NEW -> MaterialTheme.colorScheme.primary
                            ScheduleImportRowStatus.UPDATE_PROPOSED -> MaterialTheme.colorScheme.tertiary
                            ScheduleImportRowStatus.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
                            ScheduleImportRowStatus.CONFLICT,
                            ScheduleImportRowStatus.DUPLICATE_IN_FILE,
                            ScheduleImportRowStatus.ERROR -> MaterialTheme.colorScheme.error
                        }
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "صف ${row.rowNumber} • ${row.rawCourseCode} - ${row.rawCourseName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = row.status.arabicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = statusColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "${row.rawDay} ${row.rawStartTime}-${row.rawEndTime} • القاعة: ${row.rawRoom} • ${row.rawGroup} • ${row.rawAcademicYear}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (row.diffSummary.isNotBlank()) {
                                    Text(row.diffSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                row.conflicts.forEach { conflict ->
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "${conflict.typeLabel}: ${conflict.message}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                                if (row.errors.isNotEmpty()) {
                                    Text(
                                        text = row.errors.joinToString(" | "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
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
