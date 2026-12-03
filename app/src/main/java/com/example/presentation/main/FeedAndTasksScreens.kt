package com.example.presentation.main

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Assignment
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.UserProfile
import com.example.domain.model.WeekdayArabic
import com.example.presentation.common.ArabicDateTimeFormatter
import com.example.presentation.common.CategoryBadge
import com.example.presentation.common.EmptyAcademicState
import com.example.presentation.common.InteractiveQuickStatPill
import com.example.presentation.common.PostStatusChip
import com.example.presentation.common.UiState
import com.example.presentation.common.accentColor

@Composable
fun AcademicFeedScreen(
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    postsState: UiState<List<AcademicPost>>,
    schedulesState: UiState<List<CourseScheduleEntry>>,
    unreadNotificationsCount: Int,
    pendingStudentsCount: Int,
    searchQuery: String,
    selectedCategory: PostCategory?,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (PostCategory?) -> Unit,
    onOpenPost: (AcademicPost) -> Unit,
    onNavigateTab: (PortalTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val deptName = departments.firstOrNull { it.id == profile.departmentId }?.nameAr ?: "القسم الأكاديمي"
    val majorName = majors.firstOrNull { it.id == profile.majorId }?.nameAr.orEmpty()
    val todayWeekday = remember { WeekdayArabic.todayOrSaturday() }

    val allScopedPosts = remember(postsState, profile) {
        (postsState as? UiState.Success)?.data
            ?.filter { if (profile.isStaff) true else it.status == PostStatus.PUBLISHED }
            .orEmpty()
    }
    val todayClassesCount = remember(schedulesState, profile, todayWeekday) {
        (schedulesState as? UiState.Success)?.data
            ?.count { entry ->
                entry.dayOfWeek == todayWeekday &&
                    (profile.isStaff ||
                        ((entry.academicYear == AcademicYear.ALL || entry.academicYear == profile.academicYear) &&
                            (entry.majorId.isBlank() || entry.majorId == profile.majorId)))
            } ?: 0
    }
    val activeTasksCount = remember(allScopedPosts) {
        allScopedPosts.count { it.category == PostCategory.TASK }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 780.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    DepartmentBannerCard(
                        profile = profile,
                        deptName = deptName,
                        majorName = majorName
                    )
                }

                // Interactive Quick Action Stat Strip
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
                                modifier = Modifier.testTag("quick_pill_schedule")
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
                                modifier = Modifier.testTag("quick_pill_tasks")
                            )
                        }
                        if (profile.isStaff) {
                            item {
                                InteractiveQuickStatPill(
                                    icon = Icons.Rounded.HowToReg,
                                    label = "طلبات بانتظار الاعتماد",
                                    countText = "$pendingStudentsCount",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = { onNavigateTab(PortalTab.ADMIN) },
                                    modifier = Modifier.testTag("quick_pill_admin")
                                )
                            }
                        } else {
                            item {
                                InteractiveQuickStatPill(
                                    icon = Icons.Rounded.Notifications,
                                    label = "تنبيهات غير مقروءة",
                                    countText = "$unreadNotificationsCount",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                    onClick = { onNavigateTab(PortalTab.NOTIFICATIONS) },
                                    modifier = Modifier.testTag("quick_pill_notifications")
                                )
                            }
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchQueryChange,
                        placeholder = { Text("ابحث في الإعلانات، الجداول، اللوائح، المهام...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { onSearchQueryChange("") }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "مسح البحث")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("feed_search_input")
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedCategory == null,
                                onClick = { onSelectCategory(null) },
                                label = { Text("الكل (${allScopedPosts.size})") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("filter_all")
                            )
                        }
                        items(PostCategory.entries) { category ->
                            val count = allScopedPosts.count { it.category == category }
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = {
                                    onSelectCategory(if (selectedCategory == category) null else category)
                                },
                                label = { Text("${category.arabicLabel} ($count)") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("filter_${category.name.lowercase()}")
                            )
                        }
                    }
                }

                when (postsState) {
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
                                icon = Icons.Rounded.Inbox,
                                title = "تعذر تحميل المحتوى",
                                subtitle = postsState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        val visiblePosts = allScopedPosts.filter { post ->
                            val categoryOk = selectedCategory == null || post.category == selectedCategory
                            val q = searchQuery.trim()
                            val searchOk = q.isEmpty() ||
                                post.title.contains(q, ignoreCase = true) ||
                                post.content.contains(q, ignoreCase = true) ||
                                (post.courseName?.contains(q, ignoreCase = true) == true)
                            categoryOk && searchOk
                        }

                        if (visiblePosts.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.Rounded.Inbox,
                                    title = "لا توجد منشورات مطابقة حاليًا",
                                    subtitle = "ستظهر هنا الإعلانات والجداول واللوائح والمهام الموجهة إلى مجموعتك الأكاديمية."
                                )
                            }
                        } else {
                            items(visiblePosts, key = { it.id }) { post ->
                                AcademicPostCard(
                                    post = post,
                                    departments = departments,
                                    majors = majors,
                                    showStatusChip = profile.isStaff,
                                    onClick = { onOpenPost(post) }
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
private fun DepartmentBannerCard(
    profile: UserProfile,
    deptName: String,
    majorName: String
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(132.dp)
            .clip(RoundedCornerShape(22.dp))
    ) {
        AsyncImage(
            model = R.drawable.img_academic_hero,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.primary)
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.92f),
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = Color.White.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = profile.role.arabicLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (profile.academicYear != AcademicYear.ALL) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = profile.academicYear.arabicLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
            Column {
                Text(
                    text = "أهلًا، ${profile.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (majorName.isNotBlank()) "$deptName • $majorName" else deptName,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun AcademicPostCard(
    post: AcademicPost,
    departments: List<Department>,
    majors: List<Major>,
    showStatusChip: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val deptName = departments.firstOrNull { it.id == post.departmentId }?.nameAr ?: "القسم"
    val majorName = majors.firstOrNull { it.id == post.majorId }?.nameAr
    val audienceText = buildString {
        append(deptName)
        if (!majorName.isNullOrBlank()) append(" • $majorName")
        if (post.academicYear != AcademicYear.ALL) append(" • ${post.academicYear.arabicLabel}")
    }
    val accent = post.category.accentColor()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("post_card_${post.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accent)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CategoryBadge(category = post.category)
                    if (showStatusChip) {
                        PostStatusChip(status = post.status)
                    } else {
                        Text(
                            text = ArabicDateTimeFormatter.formatDateTime(post.publishedAtMillis ?: post.updatedAtMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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

                if (post.category == PostCategory.TASK && post.dueAtMillis != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "موعد التسليم: ${ArabicDateTimeFormatter.formatDate(post.dueAtMillis)} (${ArabicDateTimeFormatter.formatRelativeDue(post.dueAtMillis)})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = audienceText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (post.attachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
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
                                    modifier = Modifier.size(14.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${post.attachments.size} مرفق",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
