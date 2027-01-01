package com.example.features.regulations.view

import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.RegulationScope
import com.example.core.model.UploadProgressState
import com.example.core.model.UserProfile
import com.example.core.mvc.UiState
import com.example.core.storage.OfflineCacheRegistry
import com.example.core.ui.AcademicDropdownField
import com.example.core.ui.AcademicPostCard
import com.example.core.ui.EmptyAcademicState
import com.example.core.ui.FlutterPillSearchBar
import com.example.core.ui.OfflineAvailableBadge
import com.example.core.ui.UploadProgressCard
import com.example.core.ui.theme.DeepAcademicTeal
import com.example.core.ui.theme.academicHeroGradientColors
import com.example.features.regulations.model.RegulationDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun RegulationsScreen(
    profile: UserProfile,
    departments: List<Department>,
    regulationsState: UiState<List<RegulationDocument>>,
    postsState: UiState<List<AcademicPost>>,
    selectedManagementDeptId: String = "",
    isBusy: Boolean,
    uploadProgress: UploadProgressState = UploadProgressState(),
    onSelectDepartment: (String) -> Unit = {},
    onSaveRegulation: (
        existingId: String?,
        title: String,
        description: String,
        documentCode: String,
        scope: RegulationScope,
        collegeId: String,
        departmentId: String,
        academicLevel: AcademicYear,
        versionLabel: String,
        fileName: String,
        fileSizeBytes: Long,
        pdfUrl: String,
        articleHighlights: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteRegulation: (RegulationDocument) -> Unit,
    onSeedSampleRegulations: () -> Unit,
    onOpenRegulationPost: (AcademicPost) -> Unit,
    onTrackRegulationOpened: (RegulationDocument, String) -> Unit = { _, _ -> },
    onShowMessage: (String) -> Unit,
    bookmarkedIds: Set<String> = emptySet(),
    initialSavedOnly: Boolean = false,
    onToggleBookmark: (RegulationDocument) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val canViewManagementScope = profile.isStaff || profile.isFacultyMember
    val activeDeptId = remember(profile, selectedManagementDeptId, departments) {
        when {
            profile.isSystemAdmin -> selectedManagementDeptId.ifBlank { profile.departmentId.ifBlank { departments.firstOrNull()?.id.orEmpty() } }
            profile.isDepartmentHead || profile.isDean || profile.isFacultyMember ->
                selectedManagementDeptId.takeIf { it in profile.assignedDepartmentIds }
                    ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
            else -> profile.departmentId
        }
    }

    var selectedScope by remember { mutableStateOf<RegulationScope?>(null) }
    var selectedLevel by remember { mutableStateOf<AcademicYear?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var showSavedOnly by remember(initialSavedOnly) { mutableStateOf(initialSavedOnly) }
    var showFiltersPanel by remember { mutableStateOf(true) }

    var viewerTarget by remember { mutableStateOf<RegulationDocument?>(null) }
    var editingTarget by remember { mutableStateOf<RegulationDocument?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    val downloadingIds = remember { mutableStateMapOf<String, Boolean>() }
    val downloadedIds = remember { mutableStateMapOf<String, Boolean>() }

    val allRegulations = remember(regulationsState) {
        (regulationsState as? UiState.Success)?.data.orEmpty()
    }

    LaunchedEffect(allRegulations, viewerTarget) {
        val cachedMap = withContext(Dispatchers.IO) {
            allRegulations.associate { doc ->
                doc.id to OfflineCacheRegistry.isRegulationCached(
                    cacheRootDir = context.cacheDir,
                    regulationId = doc.id,
                    fileName = doc.fileName,
                    documentCode = doc.documentCode
                )
            }
        }
        cachedMap.forEach { (id, cached) ->
            if (cached) downloadedIds[id] = true
        }
    }

    val savedRegulationsCount = remember(allRegulations, bookmarkedIds) {
        allRegulations.count { it.id in bookmarkedIds }
    }

    val filteredRegulations = remember(allRegulations, selectedScope, selectedLevel, searchQuery, showSavedOnly, bookmarkedIds) {
        val q = searchQuery.trim()
        allRegulations.filter { doc ->
            val scopeOk = selectedScope == null || doc.scope == selectedScope
            val levelOk = selectedLevel == null || doc.academicLevel == selectedLevel
            val savedOk = !showSavedOnly || doc.id in bookmarkedIds
            val queryOk = q.isEmpty() ||
                doc.title.contains(q, ignoreCase = true) ||
                doc.description.contains(q, ignoreCase = true) ||
                doc.documentCode.contains(q, ignoreCase = true) ||
                doc.fileName.contains(q, ignoreCase = true)
            scopeOk && levelOk && savedOk && queryOk
        }
    }

    val groupedByLevel = remember(filteredRegulations) {
        filteredRegulations.groupBy { it.academicLevel }
    }

    val regulationPosts = remember(postsState, canViewManagementScope) {
        (postsState as? UiState.Success)?.data
            ?.filter { post ->
                post.category == PostCategory.REGULATION &&
                    (canViewManagementScope || post.status == PostStatus.PUBLISHED)
            }
            .orEmpty()
    }

    val levelCounts = remember(allRegulations, selectedScope) {
        val scoped = if (selectedScope == null) allRegulations else allRegulations.filter { it.scope == selectedScope }
        AcademicYear.entries.associateWith { level -> scoped.count { it.academicLevel == level } }
    }

    fun triggerDownload(doc: RegulationDocument) {
        if (downloadingIds[doc.id] == true) return
        val deptName = departments.firstOrNull { it.id == doc.departmentId }?.nameAr ?: "الجامعة"
        downloadingIds[doc.id] = true
        scope.launch {
            val res = RegulationPdfManager.downloadToDevice(context, doc, deptName)
            downloadingIds[doc.id] = false
            res.onSuccess { result ->
                downloadedIds[doc.id] = true
                onTrackRegulationOpened(doc, "DOWNLOAD_PDF")
                onShowMessage("تم حفظ ${result.fileName} في ${result.locationLabel}")
            }.onFailure { err ->
                onShowMessage(err.localizedMessage ?: "تعذر تنزيل ملف PDF.")
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.testTag("regulations_lazy_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    RegulationsSummaryHeaderCard(
                        totalCount = allRegulations.size,
                        universityCount = allRegulations.count { it.scope == RegulationScope.UNIVERSITY },
                        departmentCount = allRegulations.count { it.scope == RegulationScope.DEPARTMENT },
                        studentLevel = if (!canViewManagementScope) profile.academicYear else null,
                        selectedScope = selectedScope,
                        onSelectScope = { selectedScope = it },
                        onJumpToMyLevel = {
                            if (profile.academicYear != AcademicYear.ALL) {
                                selectedLevel = if (selectedLevel == profile.academicYear) null else profile.academicYear
                            }
                        }
                    )
                }

                if (canViewManagementScope && departments.size > 1) {
                    val allowedDepts = if (profile.isSystemAdmin) departments
                    else departments.filter { it.id in profile.assignedDepartmentIds }
                    if (allowedDepts.size > 1) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(allowedDepts, key = { it.id }) { dept ->
                                    FilterChip(
                                        selected = activeDeptId == dept.id,
                                        onClick = { onSelectDepartment(dept.id) },
                                        label = { Text(dept.nameAr) }
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    RegulationsFilterCard(
                        searchQuery = searchQuery,
                        onSearchQueryChange = { searchQuery = it },
                        expanded = showFiltersPanel,
                        onToggleExpanded = { showFiltersPanel = !showFiltersPanel },
                        selectedLevel = selectedLevel,
                        levelCounts = levelCounts,
                        showSavedOnly = showSavedOnly,
                        savedCount = savedRegulationsCount,
                        onToggleSavedOnly = { showSavedOnly = !showSavedOnly },
                        hasCustomFilters = searchQuery.isNotBlank() || selectedLevel != null || selectedScope != null || showSavedOnly,
                        onSelectLevel = { level ->
                            selectedLevel = if (selectedLevel == level) null else level
                        },
                        onResetFilters = {
                            searchQuery = ""
                            selectedLevel = null
                            selectedScope = null
                            showSavedOnly = false
                        }
                    )
                }

                if (profile.isSystemAdmin || profile.canManageDepartment(activeDeptId)) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    editingTarget = null
                                    showEditorDialog = true
                                },
                                enabled = !isBusy,
                                modifier = Modifier.testTag("btn_add_regulation_top")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (profile.isSystemAdmin) "إضافة لائحة PDF جديدة" else "إضافة لائحة قسم PDF")
                            }
                            if (allRegulations.none { it.departmentId == activeDeptId }) {
                                OutlinedButton(
                                    onClick = onSeedSampleRegulations,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("btn_seed_regulations_top")
                                ) {
                                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("تهيئة لوائح القسم")
                                }
                            }
                        }
                    }
                }

                when (regulationsState) {
                    is UiState.Loading -> {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(40.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                    is UiState.Error -> {
                        item {
                            EmptyAcademicState(
                                icon = Icons.Rounded.Gavel,
                                title = "تعذر تحميل اللوائح الأكاديمية",
                                subtitle = regulationsState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (groupedByLevel.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = if (showSavedOnly) Icons.Rounded.BookmarkBorder else Icons.Rounded.PictureAsPdf,
                                    title = if (showSavedOnly) {
                                        stringResource(R.string.empty_saved_regulations_title)
                                    } else {
                                        "لا توجد لوائح PDF مطابقة للتصفية"
                                    },
                                    subtitle = when {
                                        showSavedOnly -> stringResource(R.string.empty_saved_regulations_subtitle)
                                        allRegulations.isEmpty() -> "لم تُضف لوائح الجامعة أو القسم بعد."
                                        else -> "جرّب اختيار مستوى أكاديمي آخر أو مسح التصفية لعرض جميع اللوائح."
                                    },
                                    actionContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (selectedScope != null || selectedLevel != null || searchQuery.isNotBlank() || showSavedOnly) {
                                                OutlinedButton(
                                                    onClick = {
                                                        selectedScope = null
                                                        selectedLevel = null
                                                        searchQuery = ""
                                                        showSavedOnly = false
                                                    }
                                                ) {
                                                    Text("عرض كل اللوائح")
                                                }
                                            }
                                            if (profile.isSystemAdmin || profile.canManageDepartment(activeDeptId)) {
                                                Button(
                                                    onClick = {
                                                        editingTarget = null
                                                        showEditorDialog = true
                                                    },
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("إضافة لائحة PDF")
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        } else {
                            AcademicYear.entries.forEach { level ->
                                val docs = groupedByLevel[level].orEmpty()
                                if (docs.isNotEmpty()) {
                                    item(key = "reg_level_header_${level.name}") {
                                        RegulationLevelHeader(
                                            level = level,
                                            count = docs.size,
                                            isCurrentUserLevel = !canViewManagementScope && profile.academicYear == level
                                        )
                                    }
                                    items(docs, key = { it.id }) { doc ->
                                        val deptName = departments.firstOrNull { it.id == doc.departmentId }?.nameAr
                                            ?: "لوائح الجامعة العامة"
                                        val canManage = if (doc.scope == RegulationScope.UNIVERSITY) {
                                            profile.isSystemAdmin
                                        } else {
                                            profile.canManageDepartment(doc.departmentId)
                                        }
                                        RegulationPdfCard(
                                            regulation = doc,
                                            scopeSubtitle = deptName,
                                            isDownloading = downloadingIds[doc.id] == true,
                                            isDownloaded = downloadedIds[doc.id] == true,
                                            isBookmarked = doc.id in bookmarkedIds,
                                            canManage = canManage,
                                            onViewPdf = {
                                                onTrackRegulationOpened(doc, "VIEW_PDF")
                                                viewerTarget = doc
                                            },
                                            onDownloadPdf = { triggerDownload(doc) },
                                            onToggleBookmark = { onToggleBookmark(doc) },
                                            onEdit = {
                                                editingTarget = doc
                                                showEditorDialog = true
                                            },
                                            onDelete = { onDeleteRegulation(doc) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (profile.isSystemAdmin || profile.canManageDepartment(activeDeptId)) {
                    item {
                        OutlinedButton(
                            onClick = {
                                editingTarget = null
                                showEditorDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_regulation_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إضافة لائحة أو نظام PDF جديد")
                        }
                    }
                }

                if (regulationPosts.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "تعميمات ومرفقات اللوائح في القسم",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            regulationPosts.forEach { post ->
                                AcademicPostCard(
                                    post = post,
                                    departments = departments,
                                    majors = emptyList(),
                                    showStatusChip = canViewManagementScope,
                                    onClick = { onOpenRegulationPost(post) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeViewerDoc = viewerTarget
    if (activeViewerDoc != null) {
        val deptName = departments.firstOrNull { it.id == activeViewerDoc.departmentId }?.nameAr ?: "الجامعة"
        RegulationPdfViewerDialog(
            regulation = activeViewerDoc,
            departmentName = deptName,
            onDownload = { triggerDownload(activeViewerDoc) },
            onShowMessage = onShowMessage,
            onDismiss = { viewerTarget = null }
        )
    }

    if (showEditorDialog) {
        RegulationEditorDialog(
            existing = editingTarget,
            profile = profile,
            departments = departments,
            defaultDepartmentId = activeDeptId,
            isBusy = isBusy,
            uploadProgress = uploadProgress,
            onDismiss = {
                if (!uploadProgress.isUploading) {
                    showEditorDialog = false
                    editingTarget = null
                }
            },
            onSave = { existingId, title, desc, code, regScope, collegeId, deptId, level, version, fileName, sizeBytes, pdfUrl, highlights ->
                onSaveRegulation(
                    existingId,
                    title,
                    desc,
                    code,
                    regScope,
                    collegeId,
                    deptId,
                    level,
                    version,
                    fileName,
                    sizeBytes,
                    pdfUrl,
                    highlights
                ) {
                    showEditorDialog = false
                    editingTarget = null
                }
            },
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun RegulationsSummaryHeaderCard(
    totalCount: Int,
    universityCount: Int,
    departmentCount: Int,
    studentLevel: AcademicYear?,
    selectedScope: RegulationScope?,
    onSelectScope: (RegulationScope?) -> Unit,
    onJumpToMyLevel: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(Brush.horizontalGradient(colors = academicHeroGradientColors()))
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "اللوائح والأنظمة الأكاديمية",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$universityCount لائحة جامعة • $departmentCount لائحة قسم",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Surface(
                        onClick = onJumpToMyLevel,
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = studentLevel?.arabicLabel ?: "ملفات PDF",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Text(
                                text = "$totalCount وثيقة",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        ScopeHeaderPill(
                            label = "الكل ($totalCount)",
                            selected = selectedScope == null,
                            onClick = { onSelectScope(null) },
                            testTag = "reg_scope_all"
                        )
                    }
                    item {
                        ScopeHeaderPill(
                            label = "لوائح الجامعة ($universityCount)",
                            selected = selectedScope == RegulationScope.UNIVERSITY,
                            onClick = { onSelectScope(RegulationScope.UNIVERSITY) },
                            testTag = "reg_scope_university"
                        )
                    }
                    item {
                        ScopeHeaderPill(
                            label = "لوائح القسم ($departmentCount)",
                            selected = selectedScope == RegulationScope.DEPARTMENT,
                            onClick = { onSelectScope(RegulationScope.DEPARTMENT) },
                            testTag = "reg_scope_department"
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScopeHeaderPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = if (selected) Color.White else Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(50),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = DeepAcademicTeal,
                    modifier = Modifier.size(15.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) DeepAcademicTeal else Color.White,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun RegulationsFilterCard(
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    selectedLevel: AcademicYear?,
    levelCounts: Map<AcademicYear, Int>,
    showSavedOnly: Boolean,
    savedCount: Int,
    onToggleSavedOnly: () -> Unit,
    hasCustomFilters: Boolean,
    onSelectLevel: (AcademicYear) -> Unit,
    onResetFilters: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(spring())
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlutterPillSearchBar(
                query = searchQuery,
                onQueryChange = onSearchQueryChange,
                placeholderText = "ابحث بالعنوان أو رمز اللائحة...",
                testTag = "reg_search_input"
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = showSavedOnly,
                    onClick = onToggleSavedOnly,
                    leadingIcon = {
                        Icon(
                            imageVector = if (showSavedOnly) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("${stringResource(R.string.filter_saved_chip)} ($savedCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.testTag("reg_filter_saved")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleExpanded)
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "تصنيف حسب المستوى الأكاديمي",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (hasCustomFilters) {
                        TextButton(onClick = onResetFilters) {
                            Icon(Icons.Rounded.Clear, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("مسح", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "طي الفلاتر" else "توسيع الفلاتر",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(AcademicYear.entries) { level ->
                        val count = levelCounts[level] ?: 0
                        val levelTitle = if (level == AcademicYear.ALL) "لوائح عامة" else level.arabicLabel
                        FilterChip(
                            selected = selectedLevel == level,
                            onClick = { onSelectLevel(level) },
                            label = { Text("$levelTitle ($count)") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("reg_level_${level.name.lowercase()}")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RegulationLevelHeader(
    level: AcademicYear,
    count: Int,
    isCurrentUserLevel: Boolean
) {
    val label = if (level == AcademicYear.ALL) {
        "لوائح عامة لجميع المستويات"
    } else {
        "لوائح ${level.arabicLabel}"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (isCurrentUserLevel) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "مستواك",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Text(
            text = "$count ملف PDF",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RegulationPdfCard(
    regulation: RegulationDocument,
    scopeSubtitle: String,
    isDownloading: Boolean,
    isDownloaded: Boolean,
    isBookmarked: Boolean,
    canManage: Boolean,
    onViewPdf: () -> Unit,
    onDownloadPdf: () -> Unit,
    onToggleBookmark: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isUniversity = regulation.scope == RegulationScope.UNIVERSITY
    val accentColor = if (isUniversity) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
    val scopeBg = if (isUniversity) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
    val scopeFg = if (isUniversity) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onViewPdf)
            .testTag("regulation_card_${regulation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(accentColor)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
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
                        Surface(color = scopeBg, shape = RoundedCornerShape(8.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isUniversity) Icons.Rounded.AccountBalance else Icons.Rounded.Gavel,
                                    contentDescription = null,
                                    tint = scopeFg,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = regulation.scope.arabicLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = scopeFg,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = if (regulation.academicLevel == AcademicYear.ALL) "عام" else regulation.academicLevel.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        if (isDownloaded) {
                            OfflineAvailableBadge(tagSuffix = "reg_${regulation.id}")
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = regulation.documentCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = regulation.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = regulation.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${regulation.fileName} • ${regulation.formattedSize}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "$scopeSubtitle • ${regulation.versionLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onViewPdf,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("reg_view_${regulation.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.regulation_view_pdf))
                    }

                    OutlinedButton(
                        onClick = onDownloadPdf,
                        enabled = !isDownloading,
                        shape = RoundedCornerShape(12.dp),
                        colors = if (isDownloaded) {
                            ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        } else {
                            ButtonDefaults.outlinedButtonColors()
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                            .testTag("reg_download_${regulation.id}")
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.regulation_downloading))
                        } else if (isDownloaded) {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.regulation_downloaded))
                        } else {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.regulation_download))
                        }
                    }

                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("bookmark_regulation_${regulation.id}")
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = stringResource(
                                if (isBookmarked) R.string.bookmark_remove_cd else R.string.bookmark_add_cd
                            ),
                            tint = if (isBookmarked) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (canManage) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("reg_edit_${regulation.id}")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "تعديل اللائحة")
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("reg_archive_${regulation.id}")
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "أرشفة اللائحة",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RegulationEditorDialog(
    existing: RegulationDocument?,
    profile: UserProfile,
    departments: List<Department>,
    defaultDepartmentId: String = "",
    isBusy: Boolean,
    uploadProgress: UploadProgressState = UploadProgressState(),
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        title: String,
        description: String,
        documentCode: String,
        scope: RegulationScope,
        collegeId: String,
        departmentId: String,
        academicLevel: AcademicYear,
        versionLabel: String,
        fileName: String,
        fileSizeBytes: Long,
        pdfUrl: String,
        articleHighlights: String
    ) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val allowedDepts = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }

    var regScope by remember {
        mutableStateOf(
            existing?.scope ?: if (profile.isSystemAdmin) RegulationScope.UNIVERSITY else RegulationScope.DEPARTMENT
        )
    }
    var deptId by remember {
        mutableStateOf(
            existing?.departmentId?.takeIf { it.isNotBlank() }
                ?: defaultDepartmentId.takeIf { id -> allowedDepts.any { it.id == id } }
                ?: allowedDepts.firstOrNull()?.id
                ?: profile.departmentId
        )
    }
    val deptObj = departments.firstOrNull { it.id == deptId }
    val collegeId = existing?.collegeId ?: deptObj?.collegeId ?: profile.collegeId.ifBlank { "col_eng" }

    var academicLevel by remember { mutableStateOf(existing?.academicLevel ?: AcademicYear.ALL) }
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var documentCode by remember { mutableStateOf(existing?.documentCode.orEmpty()) }
    var versionLabel by remember { mutableStateOf(existing?.versionLabel ?: "2025/2026") }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var pdfUrl by remember { mutableStateOf(existing?.pdfUrl.orEmpty()) }
    var fileName by remember { mutableStateOf(existing?.fileName.orEmpty()) }
    var fileSizeBytes by remember { mutableLongStateOf(existing?.fileSizeBytes ?: 140_000L) }
    var highlights by remember { mutableStateOf(existing?.articleHighlights.orEmpty()) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        var pickedName = "regulation_document.pdf"
        var pickedSize = 128_000L
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) pickedName = cursor.getString(nameIdx) ?: pickedName
                if (sizeIdx >= 0) pickedSize = cursor.getLong(sizeIdx).coerceAtLeast(1024L)
            }
        }
        if (pickedSize > 20L * 1024L * 1024L) {
            onShowMessage("حجم ملف PDF يتجاوز الحد المسموح (20 م.ب).")
            return@rememberLauncherForActivityResult
        }
        fileName = pickedName
        fileSizeBytes = pickedSize
        pdfUrl = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة لائحة PDF جديدة" else "تعديل اللائحة") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null && profile.isSystemAdmin) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RegulationScope.entries.forEach { item ->
                            FilterChip(
                                selected = regScope == item,
                                onClick = { regScope = item },
                                label = { Text(item.arabicLabel) }
                            )
                        }
                    }
                } else if (!profile.isSystemAdmin) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "النطاق: لائحة قسم • ${deptObj?.nameAr ?: "القسم المعتمد"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                if (regScope == RegulationScope.DEPARTMENT && existing == null && allowedDepts.size > 1) {
                    AcademicDropdownField(
                        label = "القسم",
                        selectedLabel = deptObj?.nameAr ?: "اختر القسم",
                        options = allowedDepts.map { it.id to it.nameAr },
                        onOptionSelected = { deptId = it },
                        testTag = "reg_editor_dept"
                    )
                }

                AcademicDropdownField(
                    label = "المستوى الأكاديمي",
                    selectedLabel = academicLevel.arabicLabel,
                    options = AcademicYear.entries.map { it.name to it.arabicLabel },
                    onOptionSelected = { academicLevel = AcademicYear.fromRaw(it) },
                    testTag = "reg_editor_level"
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("عنوان اللائحة") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = documentCode,
                        onValueChange = { documentCode = it },
                        label = { Text("رمز الوثيقة") },
                        placeholder = { Text("REG-CS-01") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = versionLabel,
                        onValueChange = { versionLabel = it },
                        label = { Text("الإصدار") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("ملخص اللائحة") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = highlights,
                    onValueChange = { highlights = it },
                    label = { Text("المواد والبنود (لإنشاء PDF أو العرض السريع)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedButton(
                    enabled = !isBusy,
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (fileName.isBlank()) "اختيار ملف PDF من الجهاز (اختياري)" else "الملف: $fileName")
                }

                OutlinedTextField(
                    value = pdfUrl,
                    onValueChange = { pdfUrl = it },
                    enabled = !isBusy,
                    label = { Text("رابط PDF خارجي https:// (اختياري)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (uploadProgress.isUploading) {
                    UploadProgressCard(
                        progress = uploadProgress.progress,
                        statusLabel = uploadProgress.statusLabel,
                        completedFiles = uploadProgress.completedFiles,
                        totalFiles = uploadProgress.totalFiles
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id,
                        title,
                        description,
                        documentCode,
                        regScope,
                        collegeId,
                        if (regScope == RegulationScope.UNIVERSITY) "" else deptId,
                        academicLevel,
                        versionLabel,
                        fileName,
                        fileSizeBytes,
                        pdfUrl,
                        highlights
                    )
                },
                enabled = !isBusy
            ) {
                Text(
                    when {
                        uploadProgress.isUploading -> "جارٍ الرفع..."
                        existing == null -> "حفظ ونشر"
                        else -> "تحديث"
                    }
                )
            }
        },
        dismissButton = {
            TextButton(
                enabled = !uploadProgress.isUploading,
                onClick = onDismiss
            ) { Text("إلغاء") }
        }
    )
}
