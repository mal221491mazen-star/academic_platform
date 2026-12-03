package com.example.presentation.main

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademicTask
import com.example.domain.model.AcademicTaskType
import com.example.domain.model.AcademicYear
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.TaskPriority
import com.example.domain.model.UserProfile
import com.example.presentation.common.ArabicDateTimeFormatter
import com.example.presentation.onboarding.AcademicDropdownField
import com.example.ui.theme.StatusApprovedBg
import com.example.ui.theme.StatusApprovedFg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailBottomSheet(
    task: AcademicTask,
    deptName: String,
    majorName: String?,
    canManage: Boolean,
    isBusy: Boolean,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val isOverdue = task.isOverdue()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = buildString {
                            if (task.courseCode.isNotBlank()) append("${task.courseCode} • ")
                            append(task.courseName)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Surface(
                    color = if (task.completed) StatusApprovedBg else MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = if (task.completed) "مكتملة" else task.taskType.arabicLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (task.completed) StatusApprovedFg else MaterialTheme.colorScheme.onSecondaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            Text(
                text = task.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = task.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            TaskMetaDetailRow(
                icon = Icons.Rounded.CalendarToday,
                label = "موعد الاستحقاق",
                value = if (task.dueAtMillis > 0L) {
                    "${ArabicDateTimeFormatter.formatDate(task.dueAtMillis)} (${ArabicDateTimeFormatter.formatRelativeDue(task.dueAtMillis)})"
                } else "غير محدد",
                highlightError = isOverdue
            )

            if (task.instructorName.isNotBlank()) {
                TaskMetaDetailRow(
                    icon = Icons.Rounded.Person,
                    label = "محاضر المقرر",
                    value = task.instructorName
                )
            }

            if (task.submissionMethod.isNotBlank()) {
                TaskMetaDetailRow(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    label = "طريقة التسليم",
                    value = task.submissionMethod
                )
            }

            if (task.points > 0) {
                TaskMetaDetailRow(
                    icon = Icons.Rounded.Grade,
                    label = "الدرجة المخصصة",
                    value = "${task.points} درجة"
                )
            }

            Text(
                text = buildString {
                    append(deptName)
                    if (!majorName.isNullOrBlank()) append(" • $majorName")
                    append(" • ${task.academicYear.arabicLabel}")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            Button(
                onClick = onToggleCompleted,
                enabled = !isBusy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (task.completed) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.primary,
                    contentColor = if (task.completed) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("sheet_toggle_task_completed")
            ) {
                Icon(
                    imageVector = if (task.completed) Icons.Rounded.RadioButtonUnchecked else Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (task.completed) "إعادة فتح المهمة (غير مكتملة)" else "تحديد المهمة كمكتملة",
                    fontWeight = FontWeight.Bold
                )
            }

            if (canManage) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("تعديل")
                    }
                    OutlinedButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("حذف")
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskMetaDetailRow(
    icon: ImageVector,
    label: String,
    value: String,
    highlightError: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = if (highlightError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun TaskEditorDialog(
    existing: AcademicTask?,
    profile: UserProfile,
    activeDeptId: String,
    departments: List<Department>,
    majors: List<Major>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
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
        academicYear: AcademicYear,
        dueAtMillis: Long,
        points: Int,
        instructorName: String,
        submissionMethod: String
    ) -> Unit
) {
    val dept = departments.firstOrNull { it.id == activeDeptId }
    val collegeId = dept?.collegeId ?: profile.collegeId.ifBlank { "col_eng" }
    val deptMajors = majors.filter { it.departmentId == activeDeptId }

    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var courseCode by remember(existing) { mutableStateOf(existing?.courseCode.orEmpty()) }
    var courseName by remember(existing) { mutableStateOf(existing?.courseName.orEmpty()) }
    var taskType by remember(existing) { mutableStateOf(existing?.taskType ?: AcademicTaskType.ASSIGNMENT) }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM) }
    var selectedMajorId by remember(existing) { mutableStateOf(existing?.majorId.orEmpty()) }
    var academicYear by remember(existing) { mutableStateOf(existing?.academicYear ?: AcademicYear.ALL) }
    var daysUntilDue by remember(existing) {
        val initialDays = if (existing != null && existing.dueAtMillis > System.currentTimeMillis()) {
            ((existing.dueAtMillis - System.currentTimeMillis()) / 86_400_000L).toInt().coerceIn(1, 60)
        } else 3
        mutableIntStateOf(initialDays)
    }
    var pointsText by remember(existing) { mutableStateOf((existing?.points ?: 15).toString()) }
    var instructorName by remember(existing) { mutableStateOf(existing?.instructorName.orEmpty()) }
    var submissionMethod by remember(existing) { mutableStateOf(existing?.submissionMethod ?: "رفع ملف PDF عبر بوابة القسم") }
    var description by remember(existing) { mutableStateOf(existing?.description.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existing == null) "إضافة مهمة وموعد تسليم" else "تعديل المهمة الأكاديمية",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان المهمة *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courseCode,
                        onValueChange = { courseCode = it },
                        label = { Text("الرمز") },
                        placeholder = { Text("CS201") },
                        singleLine = true,
                        modifier = Modifier.weight(0.38f)
                    )
                    OutlinedTextField(
                        value = courseName,
                        onValueChange = { courseName = it },
                        label = { Text("اسم المقرر *") },
                        singleLine = true,
                        modifier = Modifier.weight(0.62f)
                    )
                }

                AcademicDropdownField(
                    label = "نوع المهمة",
                    selectedLabel = taskType.arabicLabel,
                    options = AcademicTaskType.entries.map { it.name to it.arabicLabel },
                    onOptionSelected = { taskType = AcademicTaskType.fromRaw(it) },
                    testTag = "task_editor_type"
                )

                AcademicDropdownField(
                    label = "الأولوية",
                    selectedLabel = priority.arabicLabel,
                    options = TaskPriority.entries.map { it.name to it.arabicLabel },
                    onOptionSelected = { priority = TaskPriority.fromRaw(it) },
                    testTag = "task_editor_priority"
                )

                AcademicDropdownField(
                    label = "السنة المستهدفة",
                    selectedLabel = academicYear.arabicLabel,
                    options = AcademicYear.entries.map { it.name to it.arabicLabel },
                    onOptionSelected = { academicYear = AcademicYear.fromRaw(it) },
                    testTag = "task_editor_year"
                )

                if (deptMajors.isNotEmpty()) {
                    val majorOptions = listOf("" to "جميع التخصصات") + deptMajors.map { it.id to it.nameAr }
                    val selectedMajorLabel = majorOptions.firstOrNull { it.first == selectedMajorId }?.second ?: "جميع التخصصات"
                    AcademicDropdownField(
                        label = "التخصص",
                        selectedLabel = selectedMajorLabel,
                        options = majorOptions,
                        onOptionSelected = { selectedMajorId = it },
                        testTag = "task_editor_major"
                    )
                }

                Text(
                    text = "موعد الاستحقاق (خلال $daysUntilDue ${if (daysUntilDue == 1) "يوم" else "أيام"})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1 to "غدًا", 3 to "3 أيام", 7 to "أسبوع", 14 to "أسبوعين").forEach { (days, label) ->
                        FilterChip(
                            selected = daysUntilDue == days,
                            onClick = { daysUntilDue = days },
                            label = { Text(label) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pointsText,
                        onValueChange = { input -> pointsText = input.filter { it.isDigit() }.take(3) },
                        label = { Text("الدرجات") },
                        singleLine = true,
                        modifier = Modifier.weight(0.35f)
                    )
                    OutlinedTextField(
                        value = instructorName,
                        onValueChange = { instructorName = it },
                        label = { Text("المحاضر") },
                        singleLine = true,
                        modifier = Modifier.weight(0.65f)
                    )
                }

                OutlinedTextField(
                    value = submissionMethod,
                    onValueChange = { submissionMethod = it },
                    label = { Text("طريقة التسليم") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("التعليمات والتفاصيل *") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val computedDue = System.currentTimeMillis() + daysUntilDue.toLong() * 86_400_000L
                    val pts = pointsText.toIntOrNull() ?: 0
                    onSave(
                        existing?.id,
                        title,
                        description,
                        courseCode,
                        courseName,
                        taskType,
                        priority,
                        collegeId,
                        activeDeptId,
                        selectedMajorId,
                        academicYear,
                        computedDue,
                        pts,
                        instructorName,
                        submissionMethod
                    )
                },
                enabled = !isBusy
            ) {
                Text(if (existing == null) "نشر المهمة" else "حفظ التعديلات")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("إلغاء")
            }
        }
    )
}
