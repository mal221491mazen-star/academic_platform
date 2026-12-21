package com.example.features.announcements.view

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Unpublished
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.AnnouncementType
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.PostAttachment
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.StudyGroup
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.storage.AttachmentFileManager
import com.example.core.storage.OfflineCacheRegistry
import com.example.core.storage.StoragePathResolver
import com.example.core.ui.AcademicDropdownField
import com.example.core.ui.AnnouncementTypeBadge
import com.example.core.ui.ArabicDateTimeFormatter
import com.example.core.ui.CategoryBadge
import com.example.core.ui.OfflineAvailableBadge
import com.example.core.ui.PinnedAnnouncementBadge
import com.example.core.ui.PostStatusChip
import com.example.core.ui.UploadProgressCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailScreen(
    post: AcademicPost,
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup> = emptyList(),
    onBack: () -> Unit,
    onEdit: (AcademicPost) -> Unit,
    onChangeStatus: (AcademicPost, PostStatus, Boolean) -> Unit,
    onTogglePin: (AcademicPost, Boolean) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var downloadingAttachmentRef by remember { mutableStateOf<String?>(null) }
    val cachedAttachmentRefs = remember { mutableStateMapOf<String, Boolean>() }
    LaunchedEffect(post.attachments) {
        val status = withContext(Dispatchers.IO) {
            post.attachments.associate { att ->
                att.urlOrReference to OfflineCacheRegistry.isAttachmentCached(
                    cacheRootDir = context.cacheDir,
                    fileName = att.fileName,
                    mimeType = att.mimeType,
                    urlOrReference = att.urlOrReference
                )
            }
        }
        status.forEach { (key, cached) -> cachedAttachmentRefs[key] = cached }
    }
    val deptName = departments.firstOrNull { it.id == post.departmentId }?.nameAr ?: "القسم"
    val majorName = majors.firstOrNull { it.id == post.majorId }?.nameAr ?: "جميع التخصصات"
    val groupName = studyGroups.firstOrNull { it.id == post.groupId }?.nameAr
        ?: if (post.groupId.isBlank()) "جميع المجموعات" else post.groupId
    val canManage = if (post.scope == AcademicPostScope.UNIVERSITY) {
        profile.isSystemAdmin
    } else {
        profile.canManageCourse(post.departmentId, post.courseCode)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("تفاصيل المنشور") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    if (canManage) {
                        IconButton(onClick = { onEdit(post) }, modifier = Modifier.testTag("detail_edit_button")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل")
                        }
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CategoryBadge(category = post.category)
                        if (post.category == PostCategory.ANNOUNCEMENT) {
                            AnnouncementTypeBadge(type = post.announcementType)
                            if (post.pinned) {
                                PinnedAnnouncementBadge()
                            }
                        }
                    }
                    PostStatusChip(status = post.status)
                }

                Text(
                    text = post.title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (post.scope == AcademicPostScope.UNIVERSITY) {
                                "الجمهور المستهدف: على مستوى الجامعة"
                            } else {
                                buildString {
                                    append("الجمهور المستهدف: $deptName")
                                    if (post.isSharedCourse) {
                                        append(" • مقرر مشترك")
                                    } else {
                                        append(" • $majorName • $groupName")
                                    }
                                    if (post.courseCode.isNotBlank()) {
                                        append(" • مقرر ${post.courseCode}")
                                    }
                                    append(" • ${post.academicYear.arabicLabel}")
                                }
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "نُشر بواسطة: ${post.createdByName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "تاريخ النشر: ${ArabicDateTimeFormatter.formatDateTime(post.publishedAtMillis ?: post.createdAtMillis)} • آخر تعديل: ${ArabicDateTimeFormatter.formatDateTime(post.updatedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }

                if (post.category == PostCategory.TASK) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "تفاصيل المهمة",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            if (!post.courseName.isNullOrBlank()) {
                                Text(
                                    text = "المقرر: ${post.courseName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            if (post.dueAtMillis != null) {
                                Text(
                                    text = "موعد الاستحقاق: ${ArabicDateTimeFormatter.formatDate(post.dueAtMillis)}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            if (!post.taskInstructions.isNullOrBlank()) {
                                Text(
                                    text = post.taskInstructions,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = post.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(18.dp)
                    )
                }

                if (post.attachments.isNotEmpty()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "المرفقات (${post.attachments.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                            post.attachments.forEach { attachment ->
                                val isDownloadingThis = downloadingAttachmentRef == attachment.urlOrReference
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(enabled = downloadingAttachmentRef == null) {
                                            val ref = attachment.urlOrReference.trim()
                                            if (StoragePathResolver.isFirebaseStorageUrl(ref) ||
                                                ref.startsWith("https://", ignoreCase = true)
                                            ) {
                                                downloadingAttachmentRef = attachment.urlOrReference
                                                coroutineScope.launch {
                                                    val res = AttachmentFileManager.ensureLocalAttachmentFile(context, attachment)
                                                    downloadingAttachmentRef = null
                                                    res.onSuccess { localFile ->
                                                        cachedAttachmentRefs[attachment.urlOrReference] = true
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
                                                            openAttachmentSafely(context, attachment, onShowMessage)
                                                        } else {
                                                            onShowMessage(err.localizedMessage ?: "تعذر تنزيل المرفق من التخزين السحابي.")
                                                        }
                                                    }
                                                }
                                            } else {
                                                openAttachmentSafely(context, attachment, onShowMessage)
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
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
                                                    style = MaterialTheme.typography.titleSmall
                                                )
                                                Text(
                                                    text = "${attachment.formattedSize} • ${attachment.mimeType}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (cachedAttachmentRefs[attachment.urlOrReference] == true) {
                                                    Spacer(modifier = Modifier.height(4.dp))
                                                    OfflineAvailableBadge(tagSuffix = "post_att")
                                                }
                                            }
                                        }
                                        if (isDownloadingThis) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp
                                            )
                                        } else {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = "فتح المرفق",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (canManage) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("إجراءات إدارة المنشور", style = MaterialTheme.typography.titleMedium)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (post.status != PostStatus.PUBLISHED) {
                                    Button(
                                        onClick = { onChangeStatus(post, PostStatus.PUBLISHED, post.notifyAudience) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("نشر")
                                    }
                                }
                                if (post.status == PostStatus.PUBLISHED) {
                                    OutlinedButton(
                                        onClick = { onChangeStatus(post, PostStatus.ARCHIVED, false) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("أرشفة")
                                    }
                                    OutlinedButton(
                                        onClick = { onChangeStatus(post, PostStatus.WITHDRAWN, false) },
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Rounded.Unpublished, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("سحب")
                                    }
                                }
                            }
                            if (post.category == PostCategory.ANNOUNCEMENT) {
                                OutlinedButton(
                                    onClick = { onTogglePin(post, !post.pinned) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("detail_toggle_pin_button")
                                ) {
                                    Icon(
                                        imageVector = if (post.pinned) Icons.Outlined.PushPin else Icons.Rounded.PushPin,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (post.pinned) "إلغاء تثبيت الإعلان من أعلى اللوحة" else "تثبيت الإعلان أعلى اللوحة")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun openAttachmentSafely(
    context: Context,
    attachment: PostAttachment,
    onShowMessage: (String) -> Unit
) {
    val ref = attachment.urlOrReference.trim()
    val parsed = runCatching { Uri.parse(ref) }.getOrNull()
    val scheme = parsed?.scheme?.lowercase()
    if (parsed != null && (scheme == "https" || scheme == "content")) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                if (scheme == "content") {
                    setDataAndType(parsed, attachment.mimeType)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                } else {
                    data = parsed
                }
            }
            context.startActivity(intent)
        }.onFailure {
            onShowMessage("تعذر فتح المرفق على هذا الجهاز: ${attachment.fileName}")
        }
    } else {
        onShowMessage("مرفق محلي مرتبط باسم: ${attachment.fileName} (${attachment.formattedSize})")
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PostEditorScreen(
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
    onSave: (
        existingPost: AcademicPost?,
        title: String,
        content: String,
        category: PostCategory,
        status: PostStatus,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        dueAtMillis: Long?,
        courseName: String?,
        taskInstructions: String?,
        attachments: List<PostAttachment>,
        notifyAudience: Boolean,
        pinned: Boolean,
        announcementType: AnnouncementType,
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
    val allowedCategories = remember(profile) {
        if (profile.isFacultyMember) {
            listOf(PostCategory.ANNOUNCEMENT, PostCategory.DOCUMENT, PostCategory.TASK)
        } else {
            PostCategory.entries
        }
    }

    var title by remember { mutableStateOf(existingPost?.title.orEmpty()) }
    var content by remember { mutableStateOf(existingPost?.content.orEmpty()) }
    var category by remember {
        val initial = existingPost?.category ?: PostCategory.ANNOUNCEMENT
        mutableStateOf(if (initial in allowedCategories) initial else PostCategory.ANNOUNCEMENT)
    }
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
    var courseName by remember { mutableStateOf(existingPost?.courseName.orEmpty()) }
    var taskInstructions by remember { mutableStateOf(existingPost?.taskInstructions.orEmpty()) }
    var dueAtMillis by remember {
        mutableLongStateOf(
            existingPost?.dueAtMillis ?: (System.currentTimeMillis() + 3L * 24L * 3600L * 1000L)
        )
    }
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
    ) { uri ->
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
        var fileName = "ملف_أكاديمي"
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
    val audiencePreviewLabel = if (postScope == AcademicPostScope.UNIVERSITY) {
        "على مستوى الجامعة"
    } else {
        buildString {
            append(selectedDept?.nameAr ?: "القسم")
            if (effectiveSharedCourse) {
                append(" • مقرر مشترك")
            } else {
                append(" • ")
                append(deptMajors.firstOrNull { it.id == effectiveMajorId }?.nameAr ?: "جميع التخصصات")
                if (deptGroups.isNotEmpty()) {
                    append(" • ")
                    append(deptGroups.firstOrNull { it.id == effectiveGroupId }?.nameAr ?: "جميع المجموعات")
                }
            }
            if (effectiveCourseCode.isNotBlank()) append(" • $effectiveCourseCode")
            append(" • ${effectiveYear.arabicLabel}")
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
                title = { Text(if (existingPost == null) "إنشاء منشور أكاديمي" else "تعديل المنشور") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("editor_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "رجوع")
                    }
                },
                actions = {
                    IconButton(onClick = { showPreview = true }, modifier = Modifier.testTag("preview_post_button")) {
                        Icon(Icons.Rounded.Preview, contentDescription = "معاينة")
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
                Text("نوع المنشور", style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    allowedCategories.forEach { item ->
                        FilterChip(
                            selected = category == item,
                            onClick = { category = item },
                            label = { Text(item.arabicLabel) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان المنشور") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_title_input")
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("نص الإعلان أو التفاصيل") },
                    minLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("post_content_input")
                )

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
                                .testTag("editor_scope_department")
                        )
                        FilterChip(
                            selected = postScope == AcademicPostScope.UNIVERSITY,
                            onClick = { postScope = AcademicPostScope.UNIVERSITY },
                            label = { Text("على مستوى الجامعة") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_scope_university")
                        )
                    }
                }

                if (postScope == AcademicPostScope.DEPARTMENT) {
                    if (existingPost == null && allowedDepartments.isNotEmpty()) {
                        AcademicDropdownField(
                            label = "القسم المستهدف",
                            selectedLabel = selectedDept?.nameAr.orEmpty(),
                            options = allowedDepartments.map { it.id to it.nameAr },
                            onOptionSelected = { id ->
                                selectedDeptId = id
                                selectedMajorId = ""
                                selectedGroupId = ""
                            },
                            testTag = "editor_dept_dropdown"
                        )
                    }

                    if (profile.assignedCourseCodes.isNotEmpty()) {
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
                            .testTag("editor_course_code_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("مقرر مشترك لجميع تخصصات القسم", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "يتجاوز تحديد التخصص والمجموعة ليظهر لجميع طلبة القسم",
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
                            modifier = Modifier.testTag("editor_shared_course_switch")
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
                            testTag = "editor_major_dropdown"
                        )

                        if (deptGroups.isNotEmpty()) {
                            AcademicDropdownField(
                                label = "المجموعة الدراسية المستهدفة",
                                selectedLabel = deptGroups.firstOrNull { it.id == selectedGroupId }?.nameAr ?: "جميع المجموعات",
                                options = listOf("" to "جميع المجموعات") + deptGroups.map { it.id to it.nameAr },
                                onOptionSelected = { selectedGroupId = it },
                                testTag = "editor_group_dropdown"
                            )
                        }
                    }

                    AcademicDropdownField(
                        label = "السنة الدراسية المستهدفة",
                        selectedLabel = selectedYear.arabicLabel,
                        options = AcademicYear.entries.map { it.name to it.arabicLabel },
                        onOptionSelected = { selectedYear = AcademicYear.fromRaw(it) },
                        testTag = "editor_year_dropdown"
                    )
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_audience_preview_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "معاينة الجمهور المستهدف: $audiencePreviewLabel",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "العدد التقديري للمستفيدين قبل الإرسال: $estimatedRecipients مستخدم",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                if (category == PostCategory.TASK) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("إعدادات المهمة", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = courseName,
                                onValueChange = { courseName = it },
                                label = { Text("اسم المقرر / المادة") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = taskInstructions,
                                onValueChange = { taskInstructions = it },
                                label = { Text("تعليمات التنفيذ") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "موعد الاستحقاق: ${ArabicDateTimeFormatter.formatDate(dueAtMillis)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(2 to "بعد يومين", 5 to "بعد 5 أيام", 7 to "بعد أسبوع", 14 to "بعد أسبوعين").forEach { (days, label) ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            dueAtMillis = System.currentTimeMillis() + days * 24L * 3600L * 1000L
                                        },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("المرفقات والمستندات (بحد أقصى 10 م.ب للملف)", style = MaterialTheme.typography.titleSmall)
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
                                Text("اختيار ملف")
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

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("إرسال تنبيه للجمهور المستهدف", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "سيُرسل التنبيه فقط لطلاب القسم والتخصص والسنة المحددين عند النشر",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = notifyAudience, onCheckedChange = { notifyAudience = it })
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
                            onSave(
                                existingPost,
                                title,
                                content,
                                category,
                                PostStatus.DRAFT,
                                effectiveCollegeId,
                                effectiveDeptId,
                                effectiveMajorId,
                                effectiveGroupId,
                                effectiveYear,
                                if (category == PostCategory.TASK) dueAtMillis else null,
                                courseName,
                                taskInstructions,
                                attachments.toList(),
                                notifyAudience,
                                pinned,
                                announcementType,
                                postScope,
                                effectiveCourseCode,
                                effectiveSharedCourse
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("save_draft_button")
                    ) {
                        Text("حفظ كمسودة")
                    }
                    Button(
                        enabled = !isBusy,
                        onClick = {
                            onSave(
                                existingPost,
                                title,
                                content,
                                category,
                                PostStatus.PUBLISHED,
                                effectiveCollegeId,
                                effectiveDeptId,
                                effectiveMajorId,
                                effectiveGroupId,
                                effectiveYear,
                                if (category == PostCategory.TASK) dueAtMillis else null,
                                courseName,
                                taskInstructions,
                                attachments.toList(),
                                notifyAudience,
                                pinned,
                                announcementType,
                                postScope,
                                effectiveCourseCode,
                                effectiveSharedCourse
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("publish_post_button")
                    ) {
                        Text("نشر الآن")
                    }
                }
            }
        }
    }

    if (showPreview) {
        AlertDialog(
            onDismissRequest = { showPreview = false },
            title = { Text("معاينة المنشور") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryBadge(category = category)
                    Text(
                        text = title.ifBlank { "(بدون عنوان)" },
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = content.ifBlank { "(بدون محتوى)" },
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "الجمهور: $audiencePreviewLabel ($estimatedRecipients مستخدم)",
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
                        label = { Text("اسم المستند (مثال: الجدول الدراسي.pdf)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = linkUrl,
                        onValueChange = { linkUrl = it },
                        label = { Text("رابط المستند (https://...)") },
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
                                    fileName = linkTitle.trim().ifBlank { "مستند_أكاديمي.pdf" },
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
