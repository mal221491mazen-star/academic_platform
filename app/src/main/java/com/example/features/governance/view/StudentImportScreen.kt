package com.example.features.governance.view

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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.Department
import com.example.core.model.UserProfile
import com.example.features.governance.model.StudentImportRowStatus
import com.example.features.governance.model.StudentImportUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentImportScreen(
    profile: UserProfile,
    departments: List<Department>,
    selectedDeptId: String,
    uiState: StudentImportUiState,
    onPickFile: (Uri, String) -> Unit,
    onCommitImport: (String) -> Unit,
    onClearPreview: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val clipboardManager = LocalClipboardManager.current
    val manageableDepts = remember(departments, profile) {
        departments.filter { profile.canManageDepartment(it.id) }
    }
    var activeDeptId by remember(selectedDeptId, manageableDepts) {
        mutableStateOf(
            selectedDeptId.takeIf { id -> manageableDepts.any { it.id == id } }
                ?: manageableDepts.firstOrNull()?.id.orEmpty()
        )
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && activeDeptId.isNotBlank()) {
            onPickFile(uri, activeDeptId)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("استيراد كشف الطلاب (Excel)") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("student_import_back")) {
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
                        Text("اختر القسم المستهدف للاستيراد:", style = MaterialTheme.typography.labelLarge)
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
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("أعمدة ملف Excel المطلوبة (.xlsx / .csv)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = "الإلزامية: الرقم الجامعي • اسم الطالب • القسم • التخصص • المجموعة • السنة الدراسية.\n" +
                                    "الاختيارية: البريد الجامعي • رمز التفعيل.\n" +
                                    "الحد الأقصى للملف 5 م.ب، ولا يتم تخزين الملف الأصلي بعد الاستيراد.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                                    .testTag("pick_student_excel_button")
                            ) {
                                if (uiState.isParsing) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("جارٍ تحليل ومعاينة الملف...")
                                } else {
                                    Icon(Icons.Rounded.UploadFile, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("اختيار ملف Excel / CSV للمعاينة")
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

                uiState.commitResult?.let { result ->
                    item {
                        val outcome = result.batchOutcome
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text("ملخص اعتماد الدفعة (${outcome.batchId})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                                Text(
                                    text = "تم حفظ/تحديث: ${outcome.createdCount} • مطابق بدون تغيير: ${outcome.skippedCount} • متعذر: ${outcome.failedCount}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (outcome.failedDetails.isNotEmpty()) {
                                    Text(
                                        text = "تفاصيل التعذر الجزئي: ${outcome.failedDetails.joinToString(" | ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                                if (result.issuedActivationCodes.isNotEmpty()) {
                                    Text(
                                        text = "رموز التفعيل الصادرة لمرة واحدة (${result.issuedActivationCodes.size}):",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    val allText = result.issuedActivationCodes.entries.joinToString("\n") { (num, code) ->
                                        "$num : $code"
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            clipboardManager.setText(AnnotatedString(allText))
                                            onShowMessage("تم نسخ رموز التفعيل (${result.issuedActivationCodes.size})")
                                        },
                                        modifier = Modifier.testTag("copy_activation_codes_button")
                                    ) {
                                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("نسخ جميع رموز التفعيل")
                                    }
                                    result.issuedActivationCodes.entries.take(8).forEach { (num, code) ->
                                        Text(
                                            text = "الرقم الجامعي $num ← رمز التفعيل: $code",
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    }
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
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "معاينة: ${analysis.fileName} (${analysis.formatLabel} • ورقة ${analysis.sheetName})",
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
                                        text = "إجمالي الصفوف: ${analysis.totalRows} | جديد: ${analysis.newCount} | تحديث مقترح: ${analysis.updateProposedCount} | مطابق: ${analysis.unchangedCount} | تعارض ربط: ${analysis.conflictBoundCount} | مكرر: ${analysis.duplicateInFileCount} | أخطاء: ${analysis.errorCount}",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { onCommitImport(activeDeptId) },
                                        enabled = !uiState.isCommitting && analysis.validApplicableCount > 0 && analysis.missingRequiredColumns.isEmpty(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("commit_student_import_button")
                                    ) {
                                        if (uiState.isCommitting) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary)
                                        } else {
                                            Text("اعتماد الاستيراد (${analysis.validApplicableCount})")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = onClearPreview,
                                        enabled = !uiState.isCommitting,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("cancel_student_import_button")
                                    ) {
                                        Text("إلغاء")
                                    }
                                }
                            }
                        }
                    }

                    items(analysis.rows, key = { "${it.rowNumber}_${it.rawStudentNumber}" }) { row ->
                        val statusColor = when (row.status) {
                            StudentImportRowStatus.NEW -> MaterialTheme.colorScheme.primary
                            StudentImportRowStatus.UPDATE_PROPOSED -> MaterialTheme.colorScheme.tertiary
                            StudentImportRowStatus.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
                            StudentImportRowStatus.CONFLICT_BOUND,
                            StudentImportRowStatus.DUPLICATE_IN_FILE,
                            StudentImportRowStatus.ERROR -> MaterialTheme.colorScheme.error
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
                                        text = "صف ${row.rowNumber} • ${row.rawStudentNumber.ifBlank { "-" }} • ${row.rawFullName.ifBlank { "-" }}",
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
                                    text = "${row.rawDepartment} • ${row.rawMajor} • ${row.rawGroup} • ${row.rawAcademicYear}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (row.diffSummary.isNotBlank()) {
                                    Text(row.diffSummary, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                if (row.errors.isNotEmpty()) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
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
}
