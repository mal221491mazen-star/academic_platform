package com.example.presentation.main

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicPostScope
import com.example.domain.model.AcademicYear
import com.example.domain.model.AnnouncementType
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostStatus
import com.example.domain.model.StudyGroup
import com.example.domain.model.UserProfile
import com.example.presentation.common.AnnouncementTypeBadge
import com.example.presentation.common.PinnedAnnouncementBadge
import com.example.presentation.common.UploadProgressCard
import com.example.presentation.common.icon
import com.example.presentation.onboarding.AcademicDropdownField

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AnnouncementBoardComposerScreen(
    existingPost: AcademicPost?,
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup> = emptyList(),
    defaultDepartmentId: String = "",
    isBusy: Boolean,
    uploadProgress: UploadProgressState = UploadProgressState(),
    estimateAudienceCount: (
        scope: AcademicPostScope,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        isSharedCourse: Boolean
    ) -> Int = { _, _, _, _, _, _ -> 0 },
    onBack: () -> Unit,
    onPublishOrSave: (
        existingPost: AcademicPost?,
        title: String,
        content: String,
        announcementType: AnnouncementType,
        pinned: Boolean,
        status: PostStatus,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        scope: AcademicPostScope,
        courseCode: String,
        isSharedCourse: Boolean
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current

    val allowedDepartments = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }

    var title by remember { mutableStateOf(existingPost?.title.orEmpty()) }
    var content by remember { mutableStateOf(existingPost?.content.orEmpty()) }
    var announcementType by remember {
        mutableStateOf(existingPost?.announcementType ?: AnnouncementType.GENERAL_NEWS)
    }
    var pinned by remember { mutableStateOf(existingPost?.pinned ?: false) }
    var postScope by remember {
        mutableStateOf(existingPost?.scope ?: AcademicPostScope.DEPARTMENT)
    }
    var selectedDeptId by remember {
        mutableStateOf(
            existingPost?.departmentId?.takeIf { it.isNotBlank() }
                ?: defaultDepartmentId.takeIf { id -> allowedDepartments.any { it.id == id } }
                ?: allowedDepartments.firstOrNull()?.id
                ?: profile.departmentId
        )
    }
    var selectedMajorId by remember { mutableStateOf(existingPost?.majorId.orEmpty()) }
    var selectedGroupId by remember { mutableStateOf(existingPost?.groupId.orEmpty()) }
    var selectedYear by remember { mutableStateOf(existingPost?.academicYear ?: AcademicYear.ALL) }
    var courseCode by remember {
        mutableStateOf(
            existingPost?.courseCode?.takeIf { it.isNotBlank() }
                ?: if (profile.isFacultyMember) profile.assignedCourseCodes.firstOrNull().orEmpty() else ""
        )
    }
    var isSharedCourse by remember { mutableStateOf(existingPost?.isSharedCourse ?: false) }
    var notifyAudience by remember { mutableStateOf(existingPost?.notifyAudience ?: true) }
    val attachments = remember {
        mutableStateListOf<PostAttachment>().apply {
            if (existingPost != null) addAll(existingPost.attachments)
        }
    }
    var showPreview by remember { mutableStateOf(false) }
    var showLinkDialog by remember { mutableStateOf(false) }
    var linkTitle by remember { mutableStateOf("") }
    var linkUrl by remember { mutableStateOf("https://") }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        if (attachments.size >= AcademicPost.MAX_ATTACHMENTS) {
            onShowMessage("تم الوصول إلى الحد الأقصى للمرفقات (${AcademicPost.MAX_ATTACHMENTS}).")
            return@rememberLauncherForActivityResult
        }
        val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
        if (mime !in AcademicPost.ALLOWED_MIME_TYPES && !mime.startsWith("image/")) {
            onShowMessage("نوع الملف غير مسموح به. الأنواع المعتمدة: PDF، صور، Word، Excel.")
            return@rememberLauncherForActivityResult
        }
        var fileName = "ملف_إعلان"
        var sizeBytes = 0L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIndex >= 0) fileName = cursor.getString(nameIndex) ?: fileName
                if (sizeIndex >= 0) sizeBytes = cursor.getLong(sizeIndex)
            }
        }
        if (sizeBytes > AcademicPost.MAX_ATTACHMENT_SIZE_BYTES) {
            onShowMessage("حجم الملف يتجاوز 10 ميجابايت المسموح بها.")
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

    val selectedDept = allowedDepartments.firstOrNull { it.id == selectedDeptId }
    val effectiveDeptId = if (postScope == AcademicPostScope.UNIVERSITY) "" else selectedDeptId
    val effectiveCollegeId = if (postScope == AcademicPostScope.UNIVERSITY) "" else (selectedDept?.collegeId ?: profile.collegeId.ifBlank { "col_eng" })
    val effectiveMajorId = if (postScope == AcademicPostScope.UNIVERSITY || isSharedCourse) "" else selectedMajorId
    val effectiveGroupId = if (postScope == AcademicPostScope.UNIVERSITY || isSharedCourse) "" else selectedGroupId
    val effectiveYear = if (postScope == AcademicPostScope.UNIVERSITY) AcademicYear.ALL else selectedYear
    val effectiveCourseCode = if (postScope == AcademicPostScope.UNIVERSITY) "" else courseCode.trim().uppercase()
    val effectiveSharedCourse = postScope != AcademicPostScope.UNIVERSITY && isSharedCourse

    val deptMajors = remember(majors, selectedDeptId) {
        majors.filter { it.departmentId == selectedDeptId }
    }
    val deptGroups = remember(studyGroups, selectedDeptId, selectedMajorId) {
        studyGroups.filter {
            it.departmentId == selectedDeptId &&
                (it.majorId.isBlank() || selectedMajorId.isBlank() || it.majorId == selectedMajorId)
        }
    }
    val audiencePreviewText = if (postScope == AcademicPostScope.UNIVERSITY) {
        "إعلان عام على مستوى الجامعة لجميع الطلبة والكادر"
    } else {
        buildString {
            append(selectedDept?.nameAr ?: "القسم")
            if (effectiveSharedCourse) {
                append(" • مقرر مشترك بالقسم")
            } else {
                append(" • ")
                append(deptMajors.firstOrNull { it.id == effectiveMajorId }?.nameAr ?: "جميع التخصصات")
                if (deptGroups.isNotEmpty()) {
                    append(" • ")
                    append(deptGroups.firstOrNull { it.id == effectiveGroupId }?.nameAr ?: "جميع المجموعات")
                }
            }
            if (effectiveCourseCode.isNotBlank()) {
                append(" • مقرر $effectiveCourseCode")
            }
            append(" • ")
            append(effectiveYear.arabicLabel)
        }
    }
    val estimatedRecipients = remember(
        postScope,
        effectiveDeptId,
        effectiveMajorId,
        effectiveGroupId,
        effectiveYear,
        effectiveSharedCourse
    ) {
        estimateAudienceCount(
            postScope,
            effectiveDeptId,
            effectiveMajorId,
            effectiveGroupId,
            effectiveYear,
            effectiveSharedCourse
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (existingPost == null) "نشر خبر أو تحديث على اللوحة" else "تعديل إعلان القسم",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("board_composer_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { showPreview = true }, modifier = Modifier.testTag("board_composer_preview")) {
                        Icon(Icons.Rounded.Preview, contentDescription = "معاينة الخبر")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("board_audience_preview_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (postScope == AcademicPostScope.UNIVERSITY) "إعلان عام على مستوى الجامعة" else "لوحة إعلانات وأخبار القسم",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "الجمهور المستهدف: $audiencePreviewText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "العدد التقديري للمستفيدين قبل النشر: $estimatedRecipients مستخدم",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                Text("تصنيف الخبر أو التحديث", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnnouncementType.entries.forEach { typeOption ->
                        FilterChip(
                            selected = announcementType == typeOption,
                            onClick = { announcementType = typeOption },
                            leadingIcon = {
                                Icon(
                                    imageVector = typeOption.icon(),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(typeOption.arabicLabel) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("board_type_${typeOption.name.lowercase()}")
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان الخبر أو التحديث") },
                    placeholder = { Text("مثال: تحديث مواعيد مناقشة مشاريع التخرج") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("board_title_input")
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("نص الخبر والتفاصيل للطلبة") },
                    placeholder = { Text("اكتب التفاصيل الواضحة والمواعيد والتعليمات اللازمة للطلبة...") },
                    minLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("board_content_input")
                )

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("نطاق الاستهداف الأكاديمي", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (profile.isSystemAdmin && existingPost == null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = postScope == AcademicPostScope.DEPARTMENT,
                                    onClick = { postScope = AcademicPostScope.DEPARTMENT },
                                    label = { Text("على مستوى القسم") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("scope_department")
                                )
                                FilterChip(
                                    selected = postScope == AcademicPostScope.UNIVERSITY,
                                    onClick = { postScope = AcademicPostScope.UNIVERSITY },
                                    label = { Text("على مستوى الجامعة") },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("scope_university")
                                )
                            }
                        }

                        if (postScope == AcademicPostScope.DEPARTMENT) {
                            if (existingPost == null && allowedDepartments.isNotEmpty()) {
                                AcademicDropdownField(
                                    label = "القسم",
                                    selectedLabel = selectedDept?.nameAr.orEmpty(),
                                    options = allowedDepartments.map { it.id to it.nameAr },
                                    onOptionSelected = { id ->
                                        selectedDeptId = id
                                        selectedMajorId = ""
                                        selectedGroupId = ""
                                    },
                                    testTag = "board_dept_dropdown"
                                )
                            }

                            if (profile.assignedCourseCodes.isNotEmpty()) {
                                Text("رمز المقرر", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    profile.assignedCourseCodes.forEach { assignedCode ->
                                        FilterChip(
                                            selected = courseCode.equals(assignedCode, ignoreCase = true),
                                            onClick = { courseCode = assignedCode },
                                            label = { Text(assignedCode) }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = courseCode,
                                onValueChange = { if (!profile.isFacultyMember || profile.assignedCourseCodes.isEmpty()) courseCode = it },
                                readOnly = profile.isFacultyMember && profile.assignedCourseCodes.isNotEmpty(),
                                label = { Text(if (profile.isFacultyMember) "رمز المقرر المعين لك *" else "رمز المقرر (اختياري، مثل IT201)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("board_course_code_input")
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("مقرر مشترك لجميع تخصصات القسم", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "يظهر لجميع طلبة القسم دون تقييد بتخصص أو مجموعة",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = isSharedCourse,
                                    onCheckedChange = {
                                        isSharedCourse = it
                                        if (it) {
                                            selectedMajorId = ""
                                            selectedGroupId = ""
                                        }
                                    },
                                    modifier = Modifier.testTag("board_shared_course_switch")
                                )
                            }

                            if (!isSharedCourse) {
                                AcademicDropdownField(
                                    label = "التخصص المستهدف",
                                    selectedLabel = deptMajors.firstOrNull { it.id == selectedMajorId }?.nameAr ?: "جميع التخصصات",
                                    options = listOf("" to "جميع التخصصات") + deptMajors.map { it.id to it.nameAr },
                                    onOptionSelected = {
                                        selectedMajorId = it
                                        selectedGroupId = ""
                                    },
                                    testTag = "board_major_dropdown"
                                )

                                if (deptGroups.isNotEmpty()) {
                                    AcademicDropdownField(
                                        label = "المجموعة الدراسية",
                                        selectedLabel = deptGroups.firstOrNull { it.id == selectedGroupId }?.nameAr ?: "جميع المجموعات",
                                        options = listOf("" to "جميع المجموعات") + deptGroups.map { it.id to it.nameAr },
                                        onOptionSelected = { selectedGroupId = it },
                                        testTag = "board_group_dropdown"
                                    )
                                }
                            }

                            AcademicDropdownField(
                                label = "السنة الدراسية",
                                selectedLabel = selectedYear.arabicLabel,
                                options = AcademicYear.entries.map { it.name to it.arabicLabel },
                                onOptionSelected = { selectedYear = AcademicYear.fromRaw(it) },
                                testTag = "board_year_dropdown"
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column {
                                    Text("تثبيت أعلى لوحة الإعلانات", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "يُبرز الخبر في قسم الإعلانات المثبتة بأعلى اللوحة للطلاب",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = pinned,
                                onCheckedChange = { pinned = it },
                                modifier = Modifier.testTag("board_pinned_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text("إرسال تنبيه فوري للطلاب", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "يصل التنبيه فقط لطلبة النطاق المحدد عند النشر",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = notifyAudience,
                                onCheckedChange = { notifyAudience = it },
                                modifier = Modifier.testTag("board_notify_switch")
                            )
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("المرفقات والروابط الرسمية (حتى 10 م.ب)", style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                enabled = !isBusy,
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
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إرفاق ملف")
                            }
                            OutlinedButton(
                                enabled = !isBusy,
                                onClick = { showLinkDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("إضافة رابط")
                            }
                        }
                        attachments.forEachIndexed { index, att ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(att.fileName, style = MaterialTheme.typography.labelLarge)
                                        Text(att.formattedSize, style = MaterialTheme.typography.labelSmall)
                                    }
                                    IconButton(
                                        enabled = !isBusy,
                                        onClick = { attachments.removeAt(index) }
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "إزالة المرفق")
                                    }
                                }
                            }
                        }
                    }
                }

                if (uploadProgress.isUploading) {
                    UploadProgressCard(
                        progress = uploadProgress.progress,
                        statusLabel = uploadProgress.statusLabel,
                        completedFiles = uploadProgress.completedFiles,
                        totalFiles = uploadProgress.totalFiles
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        enabled = !isBusy,
                        onClick = {
                            onPublishOrSave(
                                existingPost,
                                title,
                                content,
                                announcementType,
                                pinned,
                                PostStatus.DRAFT,
                                effectiveCollegeId,
                                effectiveDeptId,
                                effectiveMajorId,
                                effectiveGroupId,
                                effectiveYear,
                                attachments.toList(),
                                notifyAudience,
                                postScope,
                                effectiveCourseCode,
                                effectiveSharedCourse
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("board_save_draft_button")
                    ) {
                        Text("حفظ كمسودة")
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            onPublishOrSave(
                                existingPost,
                                title,
                                content,
                                announcementType,
                                pinned,
                                PostStatus.PUBLISHED,
                                effectiveCollegeId,
                                effectiveDeptId,
                                effectiveMajorId,
                                effectiveGroupId,
                                effectiveYear,
                                attachments.toList(),
                                notifyAudience,
                                postScope,
                                effectiveCourseCode,
                                effectiveSharedCourse
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("board_publish_button")
                    ) {
                        Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("نشر على اللوحة")
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text("معاينة الإعلان على اللوحة") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AnnouncementTypeBadge(type = announcementType)
                        if (pinned) {
                            PinnedAnnouncementBadge()
                        }
                    }
                    Text(
                        text = title.ifBlank { "(بدون عنوان)" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = content.ifBlank { "(بدون نص)" },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "الجمهور: $audiencePreviewText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showPreview = false }) { Text("إغلاق") }
            }
        )
    }

    if (showLinkDialog) {
        AlertDialog(
            onDismissRequest = { showLinkDialog = false },
            title = { Text("إضافة رابط مستند رسمي (HTTPS)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = linkTitle,
                        onValueChange = { linkTitle = it },
                        label = { Text("اسم المستند") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("الرابط (https://...)") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmedUrl = linkUrl.trim()
                        if (!trimmedUrl.startsWith("https://", ignoreCase = true)) {
                            onShowMessage("يرجى إدخال رابط آمن يبدأ بـ https://")
                        } else {
                            attachments.add(
                                PostAttachment(
                                    fileName = linkTitle.trim().ifBlank { "مرفق_رسمي.pdf" },
                                    mimeType = "application/pdf",
                                    sizeBytes = 0L,
                                    urlOrReference = trimmedUrl
                                )
                            )
                            linkTitle = ""
                            linkUrl = "https://"
                            showLinkDialog = false
                        }
                    }
                ) { Text("إضافة") }
            },
            dismissButton = {
                TextButton(onClick = { showLinkDialog = false }) { Text("إلغاء") }
            }
        )
    }
}
