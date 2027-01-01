package com.example.features.announcements.view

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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Publish
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.AnnouncementType
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.PostStatus
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.WeekdayArabic
import com.example.core.mvc.UiState
import com.example.core.ui.AnnouncementTypeBadge
import com.example.core.ui.ArabicDateTimeFormatter
import com.example.core.ui.EmptyAcademicState
import com.example.core.ui.FlutterPillSearchBar
import com.example.core.ui.InteractiveQuickStatPill
import com.example.core.ui.PinnedAnnouncementBadge
import com.example.core.ui.PortalTab
import com.example.core.ui.PostStatusChip
import com.example.core.ui.icon
import com.example.core.ui.theme.DeepAcademicTeal
import com.example.core.ui.theme.academicHeroGradientColors

private enum class AnnouncementScopeFilter(val arabicLabel: String) {
    ALL("الكل"),
    RECENT_WEEK("آخر 7 أيام"),
    DEPT_GENERAL("عام للقسم"),
    WITH_ATTACHMENTS("بمرفقات")
}

private enum class AnnouncementBoardStatusTab(val arabicLabel: String) {
    ALL("الكل"),
    PUBLISHED("المنشورة"),
    PINNED("المثبتة"),
    DRAFTS_ARCHIVED("المسودات والأرشيف")
}

private enum class AnnouncementRecencyGroup(val title: String) {
    RECENT_48H("أحدث الأخبار والتحديثات"),
    THIS_WEEK("خلال هذا الأسبوع"),
    EARLIER("أخبار وإعلانات سابقة")
}

private data class DepartmentTopicOption(
    val id: String,
    val label: String,
    val majorId: String? = null,
    val keywords: List<String> = emptyList()
)

private val DEFAULT_DEPARTMENT_TOPICS = listOf(
    DepartmentTopicOption("topic_exams", "الاختبارات", keywords = listOf("اختبار", "امتحان", "فصلي", "نهائي", "درجات")),
    DepartmentTopicOption("topic_schedules", "الجداول والمحاضرات", keywords = listOf("جدول", "محاضرة", "قاعة", "معمل", "شعبة")),
    DepartmentTopicOption("topic_projects", "مشاريع التخرج", keywords = listOf("مشروع", "تخرج", "بحث", "مناقشة")),
    DepartmentTopicOption("topic_training", "التدريب الميداني", keywords = listOf("تدريب", "ميداني", "عملي", "ورشة")),
    DepartmentTopicOption("topic_advising", "الإرشاد والتسجيل", keywords = listOf("تسجيل", "إرشاد", "سحب", "إضافة", "لائحة"))
)

@Composable
fun AnnouncementFeedScreen(
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup> = emptyList(),
    announcementsState: UiState<List<AcademicPost>>,
    todayClassesCount: Int,
    activeTasksCount: Int,
    regulationsCount: Int,
    unreadNotificationsCount: Int,
    pendingStudentsCount: Int,
    selectedManagementDeptId: String,
    isBusy: Boolean,
    onSelectDepartment: (String) -> Unit,
    onOpenAnnouncement: (AcademicPost) -> Unit,
    onCreateAnnouncement: () -> Unit,
    onEditAnnouncement: (AcademicPost) -> Unit = {},
    onTogglePin: (AcademicPost, Boolean) -> Unit = { _, _ -> },
    onQuickPublish: (AcademicPost) -> Unit = {},
    onSeedSampleAnnouncements: () -> Unit,
    onNavigateTab: (PortalTab) -> Unit,
    bookmarkedIds: Set<String> = emptySet(),
    initialSavedOnly: Boolean = false,
    onToggleBookmark: (AcademicPost) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val activeDeptId = remember(profile, selectedManagementDeptId, departments) {
        when {
            profile.isSystemAdmin -> selectedManagementDeptId.ifBlank { profile.departmentId.ifBlank { departments.firstOrNull()?.id.orEmpty() } }
            profile.isDepartmentHead || profile.isDean || profile.isFacultyMember ->
                selectedManagementDeptId.takeIf { it in profile.assignedDepartmentIds }
                    ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
            else -> profile.departmentId
        }
    }
    val activeDeptName = departments.firstOrNull { it.id == activeDeptId }?.nameAr ?: "القسم الأكاديمي"

    var searchQuery by remember { mutableStateOf("") }
    var scopeFilter by remember { mutableStateOf(AnnouncementScopeFilter.ALL) }
    var selectedYearFilter by remember { mutableStateOf<AcademicYear?>(null) }
    var selectedTopicId by remember { mutableStateOf<String?>(null) }
    var selectedAnnouncementType by remember { mutableStateOf<AnnouncementType?>(null) }
    var boardStatusTab by remember { mutableStateOf(AnnouncementBoardStatusTab.ALL) }
    var showSavedOnly by remember(initialSavedOnly) { mutableStateOf(initialSavedOnly) }
    var onlyTargetedToMyYear by remember(profile.uid) { mutableStateOf(false) }
    var showFiltersPanel by remember { mutableStateOf(false) }
    val canManageActiveDept = profile.canManageDepartment(activeDeptId)
    val canCreateAnnouncement = profile.canCreateAnyCourseContent(activeDeptId)
    val canViewManagementScope = profile.isStaff || profile.isFacultyMember

    val departmentTopics = remember(majors, activeDeptId) {
        val majorTopics = majors
            .filter { activeDeptId.isBlank() || it.departmentId == activeDeptId }
            .map { major ->
                DepartmentTopicOption(
                    id = "major_${major.id}",
                    label = major.nameAr,
                    majorId = major.id,
                    keywords = listOf(major.nameAr, major.nameEn)
                )
            }
        DEFAULT_DEPARTMENT_TOPICS + majorTopics
    }
    val activeTopic = remember(departmentTopics, selectedTopicId) {
        departmentTopics.firstOrNull { it.id == selectedTopicId }
    }

    val todayWeekday = remember { WeekdayArabic.todayOrSaturday() }

    val allScopedAnnouncements = remember(announcementsState, canViewManagementScope, activeDeptId) {
        (announcementsState as? UiState.Success)?.data
            ?.filter { post ->
                (canViewManagementScope || post.status == PostStatus.PUBLISHED) &&
                    (post.scope == AcademicPostScope.UNIVERSITY || activeDeptId.isBlank() || post.departmentId == activeDeptId)
            }
            ?.sortedWith(
                compareByDescending<AcademicPost> { it.pinned }
                    .thenByDescending { it.publishedAtMillis ?: it.updatedAtMillis }
            )
            .orEmpty()
    }

    val now = System.currentTimeMillis()
    val sevenDaysMs = 7L * 24L * 3600L * 1000L
    val twoDaysMs = 48L * 3600L * 1000L

    val recentWeekCount = remember(allScopedAnnouncements, now) {
        allScopedAnnouncements.count { post ->
            val ts = post.publishedAtMillis ?: post.updatedAtMillis
            ts > 0L && (now - ts) <= sevenDaysMs
        }
    }
    val pinnedTotalCount = remember(allScopedAnnouncements) {
        allScopedAnnouncements.count { it.pinned }
    }
    val savedScopedCount = remember(allScopedAnnouncements, bookmarkedIds) {
        allScopedAnnouncements.count { it.id in bookmarkedIds }
    }

    val filteredAnnouncements = remember(
        allScopedAnnouncements,
        departments,
        majors,
        studyGroups,
        searchQuery,
        scopeFilter,
        selectedYearFilter,
        activeTopic,
        selectedAnnouncementType,
        boardStatusTab,
        showSavedOnly,
        bookmarkedIds,
        canManageActiveDept,
        onlyTargetedToMyYear,
        profile,
        now
    ) {
        val q = searchQuery.trim()
        allScopedAnnouncements.filter { post ->
            val ts = post.publishedAtMillis ?: post.updatedAtMillis
            val dept = departments.firstOrNull { it.id == post.departmentId }
            val major = majors.firstOrNull { it.id == post.majorId }
            val group = studyGroups.firstOrNull { it.id == post.groupId }
            val searchOk = q.isEmpty() ||
                post.title.contains(q, ignoreCase = true) ||
                post.content.contains(q, ignoreCase = true) ||
                post.createdByName.contains(q, ignoreCase = true) ||
                post.announcementType.arabicLabel.contains(q, ignoreCase = true) ||
                post.academicYear.arabicLabel.contains(q, ignoreCase = true) ||
                (dept != null && (dept.nameAr.contains(q, ignoreCase = true) ||
                    dept.nameEn.contains(q, ignoreCase = true) ||
                    dept.code.contains(q, ignoreCase = true))) ||
                (major != null && (major.nameAr.contains(q, ignoreCase = true) ||
                    major.nameEn.contains(q, ignoreCase = true))) ||
                (group != null && group.nameAr.contains(q, ignoreCase = true)) ||
                post.attachments.any { it.fileName.contains(q, ignoreCase = true) }

            val topicOk = if (activeTopic == null) {
                true
            } else {
                val matchesMajor = activeTopic.majorId != null && post.majorId == activeTopic.majorId
                val matchesKeywords = activeTopic.keywords.any { kw ->
                    kw.isNotBlank() && (
                        post.title.contains(kw, ignoreCase = true) ||
                            post.content.contains(kw, ignoreCase = true) ||
                            post.attachments.any { it.fileName.contains(kw, ignoreCase = true) }
                        )
                }
                matchesMajor || matchesKeywords
            }

            val typeOk = selectedAnnouncementType == null || post.announcementType == selectedAnnouncementType

            val statusTabOk = if (!(canCreateAnnouncement || canViewManagementScope)) {
                true
            } else {
                when (boardStatusTab) {
                    AnnouncementBoardStatusTab.ALL -> true
                    AnnouncementBoardStatusTab.PUBLISHED -> post.status == PostStatus.PUBLISHED
                    AnnouncementBoardStatusTab.PINNED -> post.pinned
                    AnnouncementBoardStatusTab.DRAFTS_ARCHIVED -> post.status != PostStatus.PUBLISHED
                }
            }

            val scopeOk = when (scopeFilter) {
                AnnouncementScopeFilter.ALL -> true
                AnnouncementScopeFilter.RECENT_WEEK -> ts > 0L && (now - ts) <= sevenDaysMs
                AnnouncementScopeFilter.DEPT_GENERAL -> post.majorId.isBlank() && post.academicYear == AcademicYear.ALL
                AnnouncementScopeFilter.WITH_ATTACHMENTS -> post.attachments.isNotEmpty()
            }
            val yearOk = selectedYearFilter == null || post.academicYear == selectedYearFilter
            val mineOk = !onlyTargetedToMyYear || canViewManagementScope ||
                (post.academicYear == profile.academicYear || post.majorId == profile.majorId || (profile.groupId.isNotBlank() && post.groupId == profile.groupId))
            val savedOk = !showSavedOnly || post.id in bookmarkedIds
            searchOk && topicOk && typeOk && statusTabOk && scopeOk && yearOk && mineOk && savedOk
        }
    }

    val pinnedAnnouncements = remember(filteredAnnouncements) {
        filteredAnnouncements.filter { it.pinned }
    }
    val regularAnnouncements = remember(filteredAnnouncements) {
        filteredAnnouncements.filterNot { it.pinned }
    }

    val groupedAnnouncements = remember(regularAnnouncements, now) {
        regularAnnouncements.groupBy { post ->
            val ts = post.publishedAtMillis ?: post.updatedAtMillis
            val age = if (ts > 0L) (now - ts).coerceAtLeast(0L) else Long.MAX_VALUE
            when {
                age <= twoDaysMs -> AnnouncementRecencyGroup.RECENT_48H
                age <= sevenDaysMs -> AnnouncementRecencyGroup.THIS_WEEK
                else -> AnnouncementRecencyGroup.EARLIER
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
                modifier = Modifier.testTag("announcements_lazy_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    AnnouncementSummaryHeaderCard(
                        displayName = profile.displayName,
                        deptName = activeDeptName,
                        totalCount = allScopedAnnouncements.size,
                        pinnedCount = pinnedTotalCount,
                        recentWeekCount = recentWeekCount,
                        isStudent = !canViewManagementScope,
                        onlyTargetedToMyYear = onlyTargetedToMyYear,
                        onToggleTargeted = { onlyTargetedToMyYear = it },
                        onFilterRecentWeek = {
                            scopeFilter = if (scopeFilter == AnnouncementScopeFilter.RECENT_WEEK) {
                                AnnouncementScopeFilter.ALL
                            } else {
                                AnnouncementScopeFilter.RECENT_WEEK
                            }
                        }
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            InteractiveQuickStatPill(
                                icon = Icons.Rounded.CalendarMonth,
                                label = "حصص ${todayWeekday.arabicLabel}",
                                countText = "$todayClassesCount",
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                onClick = { onNavigateTab(PortalTab.SCHEDULE) },
                                modifier = Modifier.testTag("ann_quick_schedule")
                            )
                        }
                        item {
                            InteractiveQuickStatPill(
                                icon = Icons.AutoMirrored.Rounded.Assignment,
                                label = "المهام النشطة",
                                countText = "$activeTasksCount",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                onClick = { onNavigateTab(PortalTab.TASKS) },
                                modifier = Modifier.testTag("ann_quick_tasks")
                            )
                        }
                        item {
                            InteractiveQuickStatPill(
                                icon = Icons.Rounded.Gavel,
                                label = "اللوائح PDF",
                                countText = "$regulationsCount",
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                onClick = { onNavigateTab(PortalTab.REGULATIONS) },
                                modifier = Modifier.testTag("ann_quick_regulations")
                            )
                        }
                        if (profile.isStaff) {
                            item {
                                InteractiveQuickStatPill(
                                    icon = Icons.Rounded.HowToReg,
                                    label = "طلبات الاعتماد",
                                    countText = "$pendingStudentsCount",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    onClick = { onNavigateTab(PortalTab.ADMIN) },
                                    modifier = Modifier.testTag("ann_quick_admin")
                                )
                            }
                        } else {
                            item {
                                InteractiveQuickStatPill(
                                    icon = Icons.Rounded.Notifications,
                                    label = "تنبيهات جديدة",
                                    countText = "$unreadNotificationsCount",
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    onClick = { onNavigateTab(PortalTab.NOTIFICATIONS) },
                                    modifier = Modifier.testTag("ann_quick_notifications")
                                )
                            }
                        }
                    }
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
                    FlutterPillSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholderText = "ابحث بكلمة مفتاحية أو موضوع في القسم...",
                        resultCountLabel = if (searchQuery.isNotBlank() || activeTopic != null) {
                            "${filteredAnnouncements.size}"
                        } else {
                            null
                        },
                        testTag = "ann_search_input"
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedAnnouncementType == null && !showSavedOnly,
                                onClick = {
                                    selectedAnnouncementType = null
                                    showSavedOnly = false
                                },
                                label = { Text("كل الأخبار والتحديثات") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("ann_type_all")
                            )
                        }
                        item {
                            FilterChip(
                                selected = showSavedOnly,
                                onClick = { showSavedOnly = !showSavedOnly },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (showSavedOnly) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("${stringResource(R.string.filter_saved_chip)} ($savedScopedCount)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("ann_filter_saved")
                            )
                        }
                        items(AnnouncementType.entries, key = { it.name }) { typeOption ->
                            FilterChip(
                                selected = selectedAnnouncementType == typeOption,
                                onClick = {
                                    selectedAnnouncementType = if (selectedAnnouncementType == typeOption) null else typeOption
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = typeOption.icon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(typeOption.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("ann_type_${typeOption.name.lowercase()}")
                            )
                        }
                    }
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        item {
                            FilterChip(
                                selected = selectedTopicId == null,
                                onClick = { selectedTopicId = null },
                                label = { Text("كل المواضيع") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Tag,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("ann_topic_all")
                            )
                        }
                        items(departmentTopics, key = { it.id }) { topic ->
                            FilterChip(
                                selected = selectedTopicId == topic.id,
                                onClick = {
                                    selectedTopicId = if (selectedTopicId == topic.id) null else topic.id
                                },
                                label = { Text(topic.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("ann_${topic.id}")
                            )
                        }
                    }
                }

                item {
                    AnnouncementFilterCard(
                        expanded = showFiltersPanel,
                        onToggleExpanded = { showFiltersPanel = !showFiltersPanel },
                        scopeFilter = scopeFilter,
                        onSelectScope = { scopeFilter = it },
                        selectedYear = selectedYearFilter,
                        onSelectYear = { selectedYearFilter = if (selectedYearFilter == it) null else it },
                        hasCustomFilters = searchQuery.isNotBlank() ||
                            selectedTopicId != null ||
                            selectedAnnouncementType != null ||
                            scopeFilter != AnnouncementScopeFilter.ALL ||
                            selectedYearFilter != null ||
                            onlyTargetedToMyYear ||
                            showSavedOnly,
                        onResetFilters = {
                            searchQuery = ""
                            selectedTopicId = null
                            selectedAnnouncementType = null
                            scopeFilter = AnnouncementScopeFilter.ALL
                            selectedYearFilter = null
                            onlyTargetedToMyYear = false
                            showSavedOnly = false
                        }
                    )
                }

                if (canCreateAnnouncement || canViewManagementScope) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (canCreateAnnouncement) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onCreateAnnouncement,
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("btn_create_announcement_top")
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("نشر خبر أو تحديث")
                                    }
                                    if (canManageActiveDept && allScopedAnnouncements.isEmpty()) {
                                        OutlinedButton(
                                            onClick = onSeedSampleAnnouncements,
                                            enabled = !isBusy,
                                            modifier = Modifier.testTag("btn_seed_announcements_top")
                                        ) {
                                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("تهيئة لوحة الإعلانات")
                                        }
                                    }
                                }
                            }
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(AnnouncementBoardStatusTab.entries, key = { it.name }) { statusTab ->
                                    FilterChip(
                                        selected = boardStatusTab == statusTab,
                                        onClick = { boardStatusTab = statusTab },
                                        label = { Text(statusTab.arabicLabel) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.testTag("ann_board_tab_${statusTab.name.lowercase()}")
                                    )
                                }
                            }
                        }
                    }
                }

                when (announcementsState) {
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
                                icon = Icons.Rounded.Campaign,
                                title = "تعذر تحميل لوحة إعلانات القسم",
                                subtitle = announcementsState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (pinnedAnnouncements.isEmpty() && groupedAnnouncements.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = if (showSavedOnly) Icons.Rounded.BookmarkBorder else Icons.Rounded.Campaign,
                                    title = if (showSavedOnly) {
                                        stringResource(R.string.empty_saved_announcements_title)
                                    } else {
                                        "لا توجد أخبار أو إعلانات مطابقة حاليًا"
                                    },
                                    subtitle = when {
                                        showSavedOnly -> stringResource(R.string.empty_saved_announcements_subtitle)
                                        allScopedAnnouncements.isEmpty() ->
                                            "لم تُنشر أخبار أو تحديثات في لوحة هذا القسم بعد. ستظهر هنا أحدث التعميمات والأخبار الأكاديمية."
                                        else ->
                                            "جرّب مسح التصفية أو تغيير كلمات البحث لعرض المزيد من إعلانات القسم."
                                    },
                                    actionContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (searchQuery.isNotBlank() ||
                                                selectedTopicId != null ||
                                                selectedAnnouncementType != null ||
                                                scopeFilter != AnnouncementScopeFilter.ALL ||
                                                selectedYearFilter != null ||
                                                onlyTargetedToMyYear ||
                                                showSavedOnly ||
                                                boardStatusTab != AnnouncementBoardStatusTab.ALL
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        searchQuery = ""
                                                        selectedTopicId = null
                                                        selectedAnnouncementType = null
                                                        scopeFilter = AnnouncementScopeFilter.ALL
                                                        selectedYearFilter = null
                                                        onlyTargetedToMyYear = false
                                                        showSavedOnly = false
                                                        boardStatusTab = AnnouncementBoardStatusTab.ALL
                                                    }
                                                ) {
                                                    Text("عرض كل الإعلانات")
                                                }
                                            }
                                            if (canCreateAnnouncement) {
                                                Button(
                                                    onClick = onCreateAnnouncement,
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("نشر خبر أو تحديث")
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        } else {
                            if (pinnedAnnouncements.isNotEmpty()) {
                                item(key = "ann_header_pinned") {
                                    AnnouncementSectionHeader(
                                        title = "إعلانات مثبتة أعلى اللوحة",
                                        count = pinnedAnnouncements.size
                                    )
                                }
                                items(pinnedAnnouncements, key = { "pinned_${it.id}" }) { post ->
                                    val ts = post.publishedAtMillis ?: post.updatedAtMillis
                                    val isNew = ts > 0L && (now - ts) <= twoDaysMs
                                    val canManagePost = if (post.scope == AcademicPostScope.UNIVERSITY) {
                                        profile.isSystemAdmin
                                    } else {
                                        profile.canManageCourse(post.departmentId, post.courseCode)
                                    }
                                    AnnouncementCard(
                                        post = post,
                                        departments = departments,
                                        majors = majors,
                                        studyGroups = studyGroups,
                                        isRecent = isNew,
                                        isBookmarked = post.id in bookmarkedIds,
                                        showStatusChip = canViewManagementScope,
                                        canManage = canManagePost,
                                        isBusy = isBusy,
                                        onClick = { onOpenAnnouncement(post) },
                                        onToggleBookmark = { onToggleBookmark(post) },
                                        onTogglePin = { onTogglePin(post, !post.pinned) },
                                        onEdit = { onEditAnnouncement(post) },
                                        onQuickPublish = { onQuickPublish(post) }
                                    )
                                }
                            }
                            AnnouncementRecencyGroup.entries.forEach { group ->
                                val postsInGroup = groupedAnnouncements[group].orEmpty()
                                if (postsInGroup.isNotEmpty()) {
                                    item(key = "ann_header_${group.name}") {
                                        AnnouncementSectionHeader(
                                            title = group.title,
                                            count = postsInGroup.size
                                        )
                                    }
                                    items(postsInGroup, key = { it.id }) { post ->
                                        val ts = post.publishedAtMillis ?: post.updatedAtMillis
                                        val isNew = ts > 0L && (now - ts) <= twoDaysMs
                                        val canManagePost = if (post.scope == AcademicPostScope.UNIVERSITY) {
                                            profile.isSystemAdmin
                                        } else {
                                            profile.canManageCourse(post.departmentId, post.courseCode)
                                        }
                                        AnnouncementCard(
                                            post = post,
                                            departments = departments,
                                            majors = majors,
                                            studyGroups = studyGroups,
                                            isRecent = isNew,
                                            isBookmarked = post.id in bookmarkedIds,
                                            showStatusChip = canViewManagementScope,
                                            canManage = canManagePost,
                                            isBusy = isBusy,
                                            onClick = { onOpenAnnouncement(post) },
                                            onToggleBookmark = { onToggleBookmark(post) },
                                            onTogglePin = { onTogglePin(post, !post.pinned) },
                                            onEdit = { onEditAnnouncement(post) },
                                            onQuickPublish = { onQuickPublish(post) }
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

@Composable
private fun AnnouncementSummaryHeaderCard(
    displayName: String,
    deptName: String,
    totalCount: Int,
    pinnedCount: Int,
    recentWeekCount: Int,
    isStudent: Boolean,
    onlyTargetedToMyYear: Boolean,
    onToggleTargeted: (Boolean) -> Unit,
    onFilterRecentWeek: () -> Unit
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
                            text = "لوحة أخبار وتحديثات القسم",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "مرحبًا $displayName • $deptName • $totalCount إعلانات ($pinnedCount مثبت)",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        onClick = onFilterRecentWeek,
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("ann_recent_badge")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "هذا الأسبوع",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondary
                            )
                            Text(
                                text = "$recentWeekCount خبر",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isStudent) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { onToggleTargeted(false) },
                            color = if (!onlyTargetedToMyYear) Color.White else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("ann_preset_all")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!onlyTargetedToMyYear) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = DeepAcademicTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "كل إعلانات القسم",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (!onlyTargetedToMyYear) DeepAcademicTeal else Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            onClick = { onToggleTargeted(true) },
                            color = if (onlyTargetedToMyYear) Color.White else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("ann_preset_targeted")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (onlyTargetedToMyYear) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = DeepAcademicTeal,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "المخصصة لسنتي وتخصصي",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (onlyTargetedToMyYear) DeepAcademicTeal else Color.White,
                                    fontWeight = FontWeight.SemiBold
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
private fun AnnouncementFilterCard(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    scopeFilter: AnnouncementScopeFilter,
    onSelectScope: (AnnouncementScopeFilter) -> Unit,
    selectedYear: AcademicYear?,
    onSelectYear: (AcademicYear) -> Unit,
    hasCustomFilters: Boolean,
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
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        text = "تصفية حسب النطاق والسنة الدراسية",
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AnnouncementScopeFilter.entries) { filter ->
                            FilterChip(
                                selected = scopeFilter == filter,
                                onClick = { onSelectScope(filter) },
                                label = { Text(filter.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("ann_scope_${filter.name.lowercase()}")
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AcademicYear.entries) { year ->
                            FilterChip(
                                selected = selectedYear == year,
                                onClick = { onSelectYear(year) },
                                label = { Text(year.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                ),
                                modifier = Modifier.testTag("ann_year_${year.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnnouncementSectionHeader(
    title: String,
    count: Int
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "$count إعلان",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AnnouncementCard(
    post: AcademicPost,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    isRecent: Boolean,
    isBookmarked: Boolean,
    showStatusChip: Boolean,
    canManage: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onTogglePin: () -> Unit,
    onEdit: () -> Unit,
    onQuickPublish: () -> Unit
) {
    val deptName = departments.firstOrNull { it.id == post.departmentId }?.nameAr ?: "القسم"
    val majorLabel = majors.firstOrNull { it.id == post.majorId }?.nameAr ?: "إعلان عام للقسم"
    val groupLabel = studyGroups.firstOrNull { it.id == post.groupId }?.nameAr
    val audienceText = if (post.scope == AcademicPostScope.UNIVERSITY) {
        "على مستوى الجامعة"
    } else {
        buildString {
            append(deptName)
            if (post.isSharedCourse) {
                append(" • مقرر مشترك")
            } else {
                append(" • ")
                append(majorLabel)
                if (!groupLabel.isNullOrBlank()) {
                    append(" • ")
                    append(groupLabel)
                }
            }
            if (post.courseCode.isNotBlank()) {
                append(" • ${post.courseCode}")
            }
        }
    }
    val accentColor = when {
        post.pinned -> MaterialTheme.colorScheme.secondary
        post.announcementType == AnnouncementType.URGENT -> MaterialTheme.colorScheme.error
        post.majorId.isNotBlank() || post.academicYear != AcademicYear.ALL -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.primary
    }
    val cardContainerColor = if (post.pinned) {
        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.24f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val cardBorderColor = if (post.pinned) {
        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    val displayTime = ArabicDateTimeFormatter.formatDateTime(post.publishedAtMillis ?: post.updatedAtMillis)

    Card(
        colors = CardDefaults.cardColors(containerColor = cardContainerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (post.pinned) 3.dp else 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (post.pinned) 1.5.dp else 1.dp, cardBorderColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("announcement_card_${post.id}")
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
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        AnnouncementTypeBadge(type = post.announcementType)
                        if (post.pinned) {
                            PinnedAnnouncementBadge()
                        } else if (isRecent) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.secondary)
                                    )
                                    Text(
                                        text = "جديد",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    if (showStatusChip) {
                        PostStatusChip(status = post.status)
                    } else {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = post.academicYear.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Text(
                    text = post.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = post.content,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "${post.createdByName} • $displayTime",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (post.attachments.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "مرفقات",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${post.attachments.size} مرفق",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = audienceText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(
                            onClick = onToggleBookmark,
                            modifier = Modifier.testTag("bookmark_announcement_${post.id}")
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
                            if (post.status != PostStatus.PUBLISHED) {
                                TextButton(
                                    onClick = onQuickPublish,
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("ann_publish_${post.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Publish,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("نشر", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            IconButton(
                                onClick = onTogglePin,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("ann_pin_${post.id}")
                            ) {
                                Icon(
                                    imageVector = if (post.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = if (post.pinned) "إلغاء التثبيت" else "تثبيت أعلى اللوحة",
                                    tint = if (post.pinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            IconButton(
                                onClick = onEdit,
                                enabled = !isBusy,
                                modifier = Modifier.testTag("ann_edit_${post.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "تعديل الإعلان",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        } else {
                            Text(
                                text = "التفاصيل",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}
