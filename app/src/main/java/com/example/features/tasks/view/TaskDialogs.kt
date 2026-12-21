package com.example.features.tasks.view

import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Grade
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PresentToAll
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.PostAttachment
import com.example.core.model.StudyGroup
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.storage.AttachmentFileManager
import com.example.core.storage.OfflineCacheRegistry
import com.example.core.storage.StoragePathResolver
import com.example.core.ui.AcademicDropdownField
import com.example.core.ui.ArabicDateTimeFormatter
import com.example.core.ui.OfflineAvailableBadge
import com.example.core.ui.theme.StatusApprovedBg
import com.example.core.ui.theme.StatusApprovedFg
import com.example.features.tasks.model.AcademicTask
import com.example.features.tasks.model.AcademicTaskType
import com.example.features.tasks.model.TaskAttachmentPolicy
import com.example.features.tasks.model.TaskPriority
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDetailBottomSheet(
    task: AcademicTask,
    deptName: String,
    majorName: String?,
    groupName: String? = null,
    canManage: Boolean,
    isBusy: Boolean,
    onToggleCompleted: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var downloadingRef by remember { mutableStateOf<String?>(null) }
    val cachedRefs = remember { mutableStateMapOf<String, Boolean>() }
    val isOverdue = task.isOverdue()

    LaunchedEffect(task.attachments) {
        val status = withContext(Dispatchers.IO) {
            task.attachments.associate { att ->
                att.urlOrReference to OfflineCacheRegistry.isAttachmentCached(
                    cacheRootDir = context.cacheDir,
                    fileName = att.fileName,
                    mimeType = att.mimeType,
                    urlOrReference = att.urlOrReference
                )
            }
        }
        status.forEach { (key, cached) -> cachedRefs[key] = cached }
    }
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
                    if (!groupName.isNullOrBlank()) append(" • $groupName")
                    append(" • ${task.academicYear.arabicLabel}")
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )

            if (task.attachments.isNotEmpty()) {
                TaskEditorSectionCard(
                    title = stringResource(R.string.task_attachments_title, task.attachments.size)
                ) {
                    task.attachments.forEachIndexed { index, attachment ->
                        val isDownloadingThis = downloadingRef == attachment.urlOrReference
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = downloadingRef == null) {
                                    val ref = attachment.urlOrReference.trim()
                                    if (StoragePathResolver.isFirebaseStorageUrl(ref) ||
                                        ref.startsWith("https://", ignoreCase = true) ||
                                        ref.startsWith("content://", ignoreCase = true)
                                    ) {
                                        downloadingRef = attachment.urlOrReference
                                        coroutineScope.launch {
                                            val res = AttachmentFileManager.ensureLocalAttachmentFile(context, attachment)
                                            downloadingRef = null
                                            res.onSuccess { localFile ->
                                                cachedRefs[attachment.urlOrReference] = true
                                                AttachmentFileManager.openFileWithProvider(
                                                    context = context,
                                                    file = localFile,
                                                    mimeType = attachment.mimeType,
                                                    onError = onShowMessage
                                                )
                                            }.onFailure { err ->
                                                if (!StoragePathResolver.isFirebaseStorageUrl(ref) &&
                                                    ref.startsWith("https://", ignoreCase = true)
                                                ) {
                                                    runCatching {
                                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(ref)))
                                                    }.onFailure {
                                                        onShowMessage(err.localizedMessage ?: context.getString(R.string.task_attachment_download_error))
                                                    }
                                                } else {
                                                    onShowMessage(err.localizedMessage ?: context.getString(R.string.task_attachment_download_error))
                                                }
                                            }
                                        }
                                    } else {
                                        onShowMessage(context.getString(R.string.task_attachment_invalid_link))
                                    }
                                }
                                .testTag("task_attachment_item_$index")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Column {
                                        Text(
                                            text = attachment.fileName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${attachment.formattedSize} • ${attachment.mimeType}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (cachedRefs[attachment.urlOrReference] == true) {
                                            Spacer(modifier = Modifier.height(4.dp))
                                            OfflineAvailableBadge(tagSuffix = "task_att_$index")
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (isDownloadingThis) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = stringResource(R.string.task_attachment_open_cd),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }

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
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sheet_archive_task_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("أرشفة")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskEditorDialog(
    existing: AcademicTask?,
    profile: UserProfile,
    activeDeptId: String,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup> = emptyList(),
    isBusy: Boolean,
    uploadProgress: UploadProgressState = UploadProgressState(),
    estimateAudienceCount: (
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear
    ) -> Int = { _, _, _, _ -> 0 },
    onShowMessage: (String) -> Unit = {},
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
        groupId: String,
        academicYear: AcademicYear,
        dueAtMillis: Long,
        points: Int,
        instructorName: String,
        submissionMethod: String,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val dept = departments.firstOrNull { it.id == activeDeptId }
    val collegeId = dept?.collegeId ?: profile.collegeId.ifBlank { "col_eng" }
    val deptMajors = majors.filter { it.departmentId == activeDeptId }

    var title by remember(existing) { mutableStateOf(existing?.title.orEmpty()) }
    var courseCode by remember(existing) {
        mutableStateOf(
            existing?.courseCode?.takeIf { it.isNotBlank() }
                ?: if (profile.isFacultyMember) profile.assignedCourseCodes.firstOrNull().orEmpty() else ""
        )
    }
    var courseName by remember(existing) { mutableStateOf(existing?.courseName.orEmpty()) }
    var taskType by remember(existing) { mutableStateOf(existing?.taskType ?: AcademicTaskType.ASSIGNMENT) }
    var priority by remember(existing) { mutableStateOf(existing?.priority ?: TaskPriority.MEDIUM) }
    var selectedMajorId by remember(existing) { mutableStateOf(existing?.majorId.orEmpty()) }
    var selectedGroupId by remember(existing) { mutableStateOf(existing?.groupId.orEmpty()) }
    val deptGroups = remember(studyGroups, activeDeptId, selectedMajorId) {
        studyGroups.filter {
            it.departmentId == activeDeptId && (it.majorId.isBlank() || selectedMajorId.isBlank() || it.majorId == selectedMajorId)
        }
    }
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
    var notifyAudience by remember(existing) { mutableStateOf(existing == null) }
    val attachments = remember(existing) {
        mutableStateListOf<PostAttachment>().apply {
            if (existing != null) addAll(existing.attachments)
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (attachments.size >= TaskAttachmentPolicy.MAX_ATTACHMENTS) {
            onShowMessage(context.getString(R.string.task_attachment_limit_error, TaskAttachmentPolicy.MAX_ATTACHMENTS))
            return@rememberLauncherForActivityResult
        }
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        if (!TaskAttachmentPolicy.isAllowedMimeType(mime)) {
            onShowMessage(context.getString(R.string.task_attachment_type_error))
            return@rememberLauncherForActivityResult
        }
        var fileName = "task_file"
        var sizeBytes = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
            }
        }
        if (sizeBytes > TaskAttachmentPolicy.MAX_ATTACHMENT_SIZE_BYTES) {
            onShowMessage(context.getString(R.string.task_attachment_size_error))
            return@rememberLauncherForActivityResult
        }
        attachments.add(
            PostAttachment(
                fileName = fileName.take(180),
                mimeType = mime,
                sizeBytes = sizeBytes.coerceAtLeast(1L),
                urlOrReference = uri.toString().take(900)
            )
        )
    }

    val previewDueMillis = remember(daysUntilDue) {
        System.currentTimeMillis() + daysUntilDue.toLong() * 86_400_000L
    }
    val submissionPresets = remember {
        listOf("رفع PDF عبر بوابة القسم", "تسليم ورقي بالمعمل", "مناقشة عملية")
    }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = null,
        containerColor = MaterialTheme.colorScheme.background,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                            )
                        )
                    )
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            color = Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Assignment,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (existing == null) "إضافة مهمة وموعد تسليم" else "تعديل المهمة الأكاديمية",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${dept?.nameAr ?: "القسم الأكاديمي"} • ${taskType.arabicLabel} • ${academicYear.arabicLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.14f),
                        shape = CircleShape
                    ) {
                        IconButton(onClick = onDismiss, enabled = !isBusy) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "إغلاق",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TaskEditorSectionCard(title = "تصنيف المهمة ومستوى الأولوية") {
                    Text(
                        text = "نوع المهمة",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("task_editor_type")
                    ) {
                        items(AcademicTaskType.entries) { type ->
                            val selected = taskType == type
                            val typeIcon = when (type) {
                                AcademicTaskType.ASSIGNMENT -> Icons.AutoMirrored.Rounded.Assignment
                                AcademicTaskType.PROJECT -> Icons.Rounded.FolderSpecial
                                AcademicTaskType.QUIZ -> Icons.Rounded.Quiz
                                AcademicTaskType.EXAM -> Icons.Rounded.School
                                AcademicTaskType.LAB -> Icons.Rounded.Science
                                AcademicTaskType.PRESENTATION -> Icons.Rounded.PresentToAll
                            }
                            FilterChip(
                                selected = selected,
                                onClick = { taskType = type },
                                leadingIcon = {
                                    Icon(
                                        imageVector = typeIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = type.arabicLabel,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    Text(
                        text = "الأولوية",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_editor_priority"),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TaskPriority.entries.forEach { p ->
                            val selected = priority == p
                            val (bg, fg) = when (p) {
                                TaskPriority.HIGH -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                                TaskPriority.LOW -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            }
                            val accent = when (p) {
                                TaskPriority.HIGH -> MaterialTheme.colorScheme.tertiary
                                TaskPriority.MEDIUM -> MaterialTheme.colorScheme.secondary
                                TaskPriority.LOW -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                onClick = { priority = p },
                                color = if (selected) bg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flag,
                                        contentDescription = null,
                                        tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = p.arabicLabel.removePrefix("أولوية "),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) fg else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }

                TaskEditorSectionCard(title = "تفاصيل المهمة والمقرر") {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("عنوان المهمة *") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Assignment, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (profile.assignedCourseCodes.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(profile.assignedCourseCodes) { assignedCode ->
                                FilterChip(
                                    selected = courseCode.equals(assignedCode, ignoreCase = true),
                                    onClick = { courseCode = assignedCode },
                                    label = { Text(assignedCode) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courseCode,
                            onValueChange = {
                                if (!profile.isFacultyMember || profile.assignedCourseCodes.isEmpty()) {
                                    courseCode = it
                                }
                            },
                            readOnly = profile.isFacultyMember && profile.assignedCourseCodes.isNotEmpty(),
                            label = { Text("الرمز") },
                            placeholder = { Text("CS201") },
                            leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.42f)
                                .testTag("task_course_code_input")
                        )
                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it },
                            label = { Text("اسم المقرر *") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.58f)
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("التعليمات والتفاصيل *") },
                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TaskEditorSectionCard(
                    title = "موعد التسليم والتقييم",
                    badgeText = "خلال $daysUntilDue ${if (daysUntilDue == 1) "يوم" else "أيام"}"
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarToday,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "تاريخ التسليم المحدد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = ArabicDateTimeFormatter.formatDate(previewDueMillis),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = { if (daysUntilDue > 1) daysUntilDue -= 1 },
                                    enabled = daysUntilDue > 1
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "إنقاص يوم", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                IconButton(
                                    onClick = { if (daysUntilDue < 60) daysUntilDue += 1 },
                                    enabled = daysUntilDue < 60
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surface,
                                        shape = CircleShape,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Add, contentDescription = "زيادة يوم", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(
                            listOf(
                                1 to "غدًا",
                                3 to "3 أيام",
                                5 to "5 أيام",
                                7 to "أسبوع",
                                14 to "أسبوعين",
                                30 to "شهر"
                            )
                        ) { (days, label) ->
                            FilterChip(
                                selected = daysUntilDue == days,
                                onClick = { daysUntilDue = days },
                                label = { Text(label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = pointsText,
                            onValueChange = { input -> pointsText = input.filter { it.isDigit() }.take(3) },
                            label = { Text("الدرجات") },
                            leadingIcon = { Icon(Icons.Rounded.Grade, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.42f)
                        )
                        OutlinedTextField(
                            value = instructorName,
                            onValueChange = { instructorName = it },
                            label = { Text("المحاضر") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.58f)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(submissionPresets) { method ->
                            FilterChip(
                                selected = submissionMethod == method,
                                onClick = { submissionMethod = method },
                                label = { Text(method) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = submissionMethod,
                        onValueChange = { submissionMethod = it },
                        label = { Text("طريقة التسليم") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                TaskEditorSectionCard(title = "الفئة المستهدفة") {
                    Text(
                        text = "السنة الدراسية",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("task_editor_year")
                    ) {
                        items(AcademicYear.entries) { year ->
                            FilterChip(
                                selected = academicYear == year,
                                onClick = { academicYear = year },
                                label = { Text(year.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    if (deptMajors.isNotEmpty()) {
                        val majorOptions = listOf("" to "جميع التخصصات") + deptMajors.map { it.id to it.nameAr }
                        val selectedMajorLabel = majorOptions.firstOrNull { it.first == selectedMajorId }?.second ?: "جميع التخصصات"
                        AcademicDropdownField(
                            label = "التخصص",
                            selectedLabel = selectedMajorLabel,
                            options = majorOptions,
                            onOptionSelected = {
                                selectedMajorId = it
                                selectedGroupId = ""
                            },
                            testTag = "task_editor_major"
                        )
                    }
                    if (deptGroups.isNotEmpty()) {
                        val groupOptions = listOf("" to "جميع المجموعات") + deptGroups.map { it.id to it.nameAr }
                        val selectedGroupLabel = groupOptions.firstOrNull { it.first == selectedGroupId }?.second ?: "جميع المجموعات"
                        AcademicDropdownField(
                            label = "المجموعة الدراسية",
                            selectedLabel = selectedGroupLabel,
                            options = groupOptions,
                            onOptionSelected = { selectedGroupId = it },
                            testTag = "task_editor_group"
                        )
                    }
                    val majorLabel = deptMajors.firstOrNull { it.id == selectedMajorId }?.nameAr ?: "جميع التخصصات"
                    val groupLabel = deptGroups.firstOrNull { it.id == selectedGroupId }?.nameAr ?: "جميع المجموعات"
                    val estimatedStudents = remember(activeDeptId, selectedMajorId, selectedGroupId, academicYear) {
                        estimateAudienceCount(activeDeptId, selectedMajorId, selectedGroupId, academicYear)
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("task_audience_preview_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "الجمهور المستهدف: ${dept?.nameAr ?: "القسم"} • $majorLabel • $groupLabel • ${academicYear.arabicLabel}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "العدد التقديري للطلاب: $estimatedStudents طالب",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column {
                                    Text(
                                        text = "إرسال تنبيه للطلاب المستهدفين",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "يُظهر التنبيه فورًا في لوحة إشعارات الطلاب",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = notifyAudience,
                                onCheckedChange = { notifyAudience = it },
                                modifier = Modifier.testTag("task_editor_notify_switch")
                            )
                        }
                    }
                }

                TaskEditorSectionCard(
                    title = stringResource(R.string.task_attachments_title, attachments.size),
                    badgeText = "${attachments.size}/${TaskAttachmentPolicy.MAX_ATTACHMENTS}"
                ) {
                    Text(
                        text = stringResource(R.string.task_attachments_helper),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = {
                            filePickerLauncher.launch(
                                arrayOf(
                                    "application/pdf",
                                    "image/*",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "application/vnd.ms-excel",
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "text/plain"
                                )
                            )
                        },
                        enabled = !isBusy && attachments.size < TaskAttachmentPolicy.MAX_ATTACHMENTS,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("task_pick_attachment_button")
                    ) {
                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.task_attach_file_button))
                    }

                    attachments.forEachIndexed { index, attachment ->
                        val isLocal = attachment.urlOrReference.trim().startsWith("content://", ignoreCase = true)
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = attachment.fileName,
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (isLocal) {
                                                "${attachment.formattedSize} • ${stringResource(R.string.task_attachment_pending_upload)}"
                                            } else {
                                                "${attachment.formattedSize} • ${stringResource(R.string.task_attachment_cloud_ready)}"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isLocal) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { attachments.removeAt(index) },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("task_remove_attachment_$index")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.task_attachment_remove_cd),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    if (uploadProgress.isUploading) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("task_upload_progress")
                        ) {
                            Text(
                                text = uploadProgress.statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LinearProgressIndicator(
                                progress = { uploadProgress.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.36f)
                            .height(48.dp)
                    ) {
                        Text("إلغاء")
                    }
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
                                selectedGroupId,
                                academicYear,
                                computedDue,
                                pts,
                                instructorName,
                                submissionMethod,
                                attachments.toList(),
                                notifyAudience
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.64f)
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (existing == null) "نشر المهمة" else "حفظ التعديلات",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TaskEditorSectionCard(
    title: String,
    badgeText: String? = null,
    content: @Composable () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.5.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                if (!badgeText.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = badgeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            content()
        }
    }
}
