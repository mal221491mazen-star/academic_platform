package com.example.presentation.main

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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.SessionType
import com.example.domain.model.UserProfile
import com.example.domain.model.WeekdayArabic
import com.example.presentation.common.EmptyAcademicState
import com.example.presentation.common.FlutterPillSearchBar
import com.example.presentation.common.UiState
import com.example.presentation.common.colors
import com.example.presentation.onboarding.AcademicDropdownField
import kotlin.math.roundToInt

private const val PROGRAM_FILTER_ALL = "__ALL_PROGRAMS__"
private const val PROGRAM_FILTER_SHARED = "__SHARED_ONLY__"

private enum class ScheduleViewMode(
    val arabicLabel: String,
    val icon: ImageVector
) {
    TABLE("جدول منظم", Icons.Rounded.TableRows),
    MATRIX("شبكة الأسبوع", Icons.Rounded.GridView),
    CARDS("بطاقات", Icons.Rounded.ViewAgenda)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    schedulesState: UiState<List<CourseScheduleEntry>>,
    postsState: UiState<List<AcademicPost>>,
    selectedManagementDeptId: String,
    isBusy: Boolean,
    onSelectDepartment: (String) -> Unit,
    onSaveScheduleEntry: (
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        academicYear: AcademicYear,
        dayOfWeek: WeekdayArabic,
        startTime: String,
        endTime: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        room: String,
        sessionType: SessionType,
        notes: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteScheduleEntry: (CourseScheduleEntry) -> Unit,
    onSeedSampleSchedule: () -> Unit,
    onOpenSchedulePost: (AcademicPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeDeptId = remember(profile, selectedManagementDeptId, departments) {
        when {
            profile.isSystemAdmin -> selectedManagementDeptId.ifBlank { profile.departmentId.ifBlank { departments.firstOrNull()?.id.orEmpty() } }
            profile.isDepartmentHead -> selectedManagementDeptId.takeIf { it in profile.assignedDepartmentIds }
                ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
            else -> profile.departmentId
        }
    }
    val activeDept = departments.firstOrNull { it.id == activeDeptId }
    val deptMajors = remember(majors, activeDeptId) {
        majors.filter { it.departmentId == activeDeptId }
    }

    // Default to the student's own year & program when applicable, or ALL for staff
    var myScheduleOnly by remember(profile.uid) { mutableStateOf(!profile.isStaff) }
    var selectedYear by remember(profile.uid) {
        mutableStateOf(
            if (!profile.isStaff && profile.academicYear != AcademicYear.ALL) profile.academicYear
            else AcademicYear.ALL
        )
    }
    var selectedProgramFilter by remember(profile.uid, activeDeptId) {
        mutableStateOf(
            if (!profile.isStaff && profile.majorId.isNotBlank()) profile.majorId
            else PROGRAM_FILTER_ALL
        )
    }
    var selectedDay by remember { mutableStateOf<WeekdayArabic?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(ScheduleViewMode.TABLE) }
    var showFiltersPanel by remember { mutableStateOf(false) }

    var detailEntry by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var editingEntry by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    val todayWeekday = remember { WeekdayArabic.todayOrSaturday() }

    val allSchedulesForDept = remember(schedulesState, activeDeptId) {
        val list = (schedulesState as? UiState.Success)?.data.orEmpty()
        if (activeDeptId.isBlank()) list else list.filter { it.departmentId == activeDeptId }
    }

    val filteredByYearAndProgram = remember(
        allSchedulesForDept,
        myScheduleOnly,
        selectedYear,
        selectedProgramFilter,
        searchQuery,
        profile
    ) {
        val q = searchQuery.trim()
        allSchedulesForDept.filter { entry ->
            val yearMatches = if (myScheduleOnly && !profile.isStaff) {
                entry.academicYear == AcademicYear.ALL || entry.academicYear == profile.academicYear
            } else {
                selectedYear == AcademicYear.ALL || entry.academicYear == selectedYear || entry.academicYear == AcademicYear.ALL
            }

            val programMatches = if (myScheduleOnly && !profile.isStaff) {
                entry.majorId.isBlank() || entry.majorId == profile.majorId
            } else {
                when (selectedProgramFilter) {
                    PROGRAM_FILTER_ALL -> true
                    PROGRAM_FILTER_SHARED -> entry.majorId.isBlank()
                    else -> entry.majorId == selectedProgramFilter || entry.majorId.isBlank()
                }
            }

            val queryMatches = q.isEmpty() ||
                entry.courseName.contains(q, ignoreCase = true) ||
                entry.courseCode.contains(q, ignoreCase = true) ||
                entry.instructorName.contains(q, ignoreCase = true) ||
                entry.room.contains(q, ignoreCase = true) ||
                entry.dayOfWeek.arabicLabel.contains(q, ignoreCase = true)

            yearMatches && programMatches && queryMatches
        }
    }

    val countsByDay = remember(filteredByYearAndProgram) {
        WeekdayArabic.entries.associateWith { day ->
            filteredByYearAndProgram.count { it.dayOfWeek == day }
        }
    }

    val displayedEntries = remember(filteredByYearAndProgram, selectedDay) {
        val base = if (selectedDay == null) {
            filteredByYearAndProgram
        } else {
            filteredByYearAndProgram.filter { it.dayOfWeek == selectedDay }
        }
        base.sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.startTime }, { it.courseCode }))
    }

    val groupedByDay = remember(displayedEntries) {
        displayedEntries.groupBy { it.dayOfWeek }
    }

    val schedulePosts = remember(postsState, profile, activeDeptId) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.filter { post ->
            post.category == PostCategory.SCHEDULE &&
                (profile.isStaff || post.status == PostStatus.PUBLISHED) &&
                (activeDeptId.isBlank() || post.departmentId == activeDeptId)
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header card with quick preset toggle
                item {
                    ScheduleSummaryHeaderCard(
                        deptName = activeDept?.nameAr ?: "القسم الأكاديمي",
                        sessionCount = filteredByYearAndProgram.size,
                        todayLabel = todayWeekday.arabicLabel,
                        todayCount = countsByDay[todayWeekday] ?: 0,
                        isStudent = !profile.isStaff,
                        myScheduleOnly = myScheduleOnly,
                        onToggleMySchedule = { enableMine ->
                            myScheduleOnly = enableMine
                            if (enableMine) {
                                selectedYear = profile.academicYear
                                selectedProgramFilter = profile.majorId.ifBlank { PROGRAM_FILTER_ALL }
                            } else {
                                selectedYear = AcademicYear.ALL
                                selectedProgramFilter = PROGRAM_FILTER_ALL
                            }
                        },
                        onSelectToday = {
                            selectedDay = if (selectedDay == todayWeekday) null else todayWeekday
                        }
                    )
                }

                // Staff department switcher if managing multiple departments
                if (profile.isStaff && departments.size > 1) {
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

                // Course / Instructor / Room search bar
                item {
                    FlutterPillSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholderText = "ابحث باسم المادة، الرمز، القاعة، أو المحاضر...",
                        resultCountLabel = if (searchQuery.isNotBlank()) "${displayedEntries.size}" else null,
                        testTag = "schedule_search_input"
                    )
                }

                // Interactive Year & Program filter card
                item {
                    ScheduleFilterCard(
                        expanded = showFiltersPanel,
                        onToggleExpanded = { showFiltersPanel = !showFiltersPanel },
                        selectedYear = selectedYear,
                        selectedProgramFilter = selectedProgramFilter,
                        deptMajors = deptMajors,
                        hasCustomFilters = searchQuery.isNotBlank() ||
                            selectedYear != AcademicYear.ALL ||
                            selectedProgramFilter != PROGRAM_FILTER_ALL ||
                            selectedDay != null,
                        onSelectYear = { year ->
                            myScheduleOnly = false
                            selectedYear = year
                        },
                        onSelectProgram = { programId ->
                            myScheduleOnly = false
                            selectedProgramFilter = programId
                        },
                        onResetFilters = {
                            myScheduleOnly = false
                            searchQuery = ""
                            selectedYear = AcademicYear.ALL
                            selectedProgramFilter = PROGRAM_FILTER_ALL
                            selectedDay = null
                        }
                    )
                }

                // View mode switcher (Organized Table / Weekly Matrix / Cards)
                item {
                    ScheduleViewModeSwitcher(
                        selectedMode = viewMode,
                        onSelectMode = { viewMode = it }
                    )
                }

                // Interactive weekday strip
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("schedule_weekday_strip")
                    ) {
                        item {
                            WeekdayFilterPill(
                                label = "كل الأسبوع",
                                count = filteredByYearAndProgram.size,
                                selected = selectedDay == null,
                                isToday = false,
                                onClick = { selectedDay = null },
                                testTag = "day_pill_all"
                            )
                        }
                        items(WeekdayArabic.entries) { day ->
                            WeekdayFilterPill(
                                label = day.arabicLabel,
                                count = countsByDay[day] ?: 0,
                                selected = selectedDay == day,
                                isToday = day == todayWeekday,
                                onClick = {
                                    selectedDay = if (selectedDay == day) null else day
                                },
                                testTag = "day_pill_${day.name.lowercase()}"
                            )
                        }
                    }
                }

                when (schedulesState) {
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
                                icon = Icons.Rounded.CalendarMonth,
                                title = "تعذر تحميل جدول المحاضرات",
                                subtitle = schedulesState.message
                            )
                        }
                    }
                    is UiState.Success -> {
                        if (displayedEntries.isEmpty()) {
                            item {
                                EmptyAcademicState(
                                    icon = Icons.Rounded.Schedule,
                                    title = "لا توجد محاضرات مطابقة للتصفية",
                                    subtitle = if (allSchedulesForDept.isEmpty()) {
                                        "لم تتم إضافة محاضرات أو معامل في جدول المحاضرات لهذا القسم بعد."
                                    } else {
                                        "جرّب تغيير البحث أو السنة الدراسية أو اختيار يوم آخر لعرض المواد."
                                    },
                                    actionContent = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (searchQuery.isNotBlank() ||
                                                selectedYear != AcademicYear.ALL ||
                                                selectedProgramFilter != PROGRAM_FILTER_ALL ||
                                                selectedDay != null
                                            ) {
                                                OutlinedButton(
                                                    onClick = {
                                                        myScheduleOnly = false
                                                        searchQuery = ""
                                                        selectedYear = AcademicYear.ALL
                                                        selectedProgramFilter = PROGRAM_FILTER_ALL
                                                        selectedDay = null
                                                    }
                                                ) {
                                                    Text("عرض كل الجدول")
                                                }
                                            }
                                            if (profile.canManageDepartment(activeDeptId)) {
                                                Button(
                                                    onClick = {
                                                        if (allSchedulesForDept.isEmpty()) {
                                                            onSeedSampleSchedule()
                                                        } else {
                                                            editingEntry = null
                                                            showEditorDialog = true
                                                        }
                                                    },
                                                    enabled = !isBusy
                                                ) {
                                                    Icon(
                                                        imageVector = if (allSchedulesForDept.isEmpty()) Icons.Rounded.AutoAwesome else Icons.Rounded.Add,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(if (allSchedulesForDept.isEmpty()) "تهيئة جدول أسبوعي" else "إضافة مقرر")
                                                }
                                            }
                                        }
                                    }
                                )
                            }
                        } else {
                            when (viewMode) {
                                ScheduleViewMode.TABLE -> {
                                    item(key = "schedule_organized_table") {
                                        ScheduleOrganizedTableCard(
                                            entries = displayedEntries,
                                            majors = majors,
                                            todayWeekday = todayWeekday,
                                            onClickEntry = { detailEntry = it }
                                        )
                                    }
                                }
                                ScheduleViewMode.MATRIX -> {
                                    item(key = "schedule_weekly_matrix") {
                                        ScheduleWeeklyMatrixCard(
                                            entries = displayedEntries,
                                            selectedDay = selectedDay,
                                            todayWeekday = todayWeekday,
                                            onClickEntry = { detailEntry = it }
                                        )
                                    }
                                }
                                ScheduleViewMode.CARDS -> {
                                    groupedByDay.forEach { (day, entries) ->
                                        item(key = "header_${day.name}") {
                                            DayGroupHeader(
                                                day = day,
                                                count = entries.size,
                                                isToday = day == todayWeekday
                                            )
                                        }
                                        items(entries, key = { it.id }) { entry ->
                                            ScheduleCourseCard(
                                                entry = entry,
                                                majors = majors,
                                                onClick = { detailEntry = entry }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Staff shortcut to add a course entry
                if (profile.canManageDepartment(activeDeptId)) {
                    item {
                        OutlinedButton(
                            onClick = {
                                editingEntry = null
                                showEditorDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("add_schedule_entry_button")
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إضافة حصة أو مقرر جديد للجدول")
                        }
                    }
                }

                // Related published schedule announcements / PDFs
                if (schedulePosts.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "إعلانات ومرفقات الجداول الرسمية",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            schedulePosts.forEach { post ->
                                AcademicPostCard(
                                    post = post,
                                    departments = departments,
                                    majors = majors,
                                    showStatusChip = profile.isStaff,
                                    onClick = { onOpenSchedulePost(post) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Course details modal sheet
    val currentDetail = detailEntry
    if (currentDetail != null) {
        val deptName = departments.firstOrNull { it.id == currentDetail.departmentId }?.nameAr ?: "القسم"
        val majorName = majors.firstOrNull { it.id == currentDetail.majorId }?.nameAr ?: "مشترك لجميع برامج القسم"
        val (typeBg, typeFg) = currentDetail.sessionType.colors()
        val canManage = profile.canManageDepartment(currentDetail.departmentId)

        ModalBottomSheet(onDismissRequest = { detailEntry = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = typeBg, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = currentDetail.sessionType.arabicLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = typeFg,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = currentDetail.courseCode,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = currentDetail.courseName,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ScheduleDetailRow("اليوم والوقت", "${currentDetail.dayOfWeek.arabicLabel} • ${currentDetail.startTime} - ${currentDetail.endTime}")
                        ScheduleDetailRow("القاعة / المعمل", currentDetail.room)
                        ScheduleDetailRow("أستاذ المقرر", currentDetail.instructorName)
                        ScheduleDetailRow("القسم", deptName)
                        ScheduleDetailRow("البرنامج", majorName)
                        ScheduleDetailRow("السنة الدراسية", currentDetail.academicYear.arabicLabel)
                    }
                }

                if (currentDetail.notes.isNotBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "ملاحظة: ${currentDetail.notes}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (canManage) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val target = currentDetail
                                detailEntry = null
                                editingEntry = target
                                showEditorDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("تعديل")
                        }
                        Button(
                            onClick = {
                                val target = currentDetail
                                detailEntry = null
                                onDeleteScheduleEntry(target)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            ),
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

    // Staff course schedule editor dialog
    if (showEditorDialog) {
        ScheduleEntryEditorDialog(
            existing = editingEntry,
            profile = profile,
            departments = departments,
            majors = majors,
            defaultDepartmentId = activeDeptId,
            isBusy = isBusy,
            onDismiss = {
                showEditorDialog = false
                editingEntry = null
            },
            onSave = { existingId, collegeId, deptId, majorId, year, day, start, end, code, name, instructor, room, type, notes ->
                onSaveScheduleEntry(
                    existingId,
                    collegeId,
                    deptId,
                    majorId,
                    year,
                    day,
                    start,
                    end,
                    code,
                    name,
                    instructor,
                    room,
                    type,
                    notes
                ) {
                    showEditorDialog = false
                    editingEntry = null
                }
            }
        )
    }
}

@Composable
private fun ScheduleSummaryHeaderCard(
    deptName: String,
    sessionCount: Int,
    todayLabel: String,
    todayCount: Int,
    isStudent: Boolean,
    myScheduleOnly: Boolean,
    onToggleMySchedule: (Boolean) -> Unit,
    onSelectToday: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.84f)
                        )
                    )
                )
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
                            text = "جدول المحاضرات",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$deptName • $sessionCount حصة مجدولة",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Surface(
                        onClick = onSelectToday,
                        color = MaterialTheme.colorScheme.secondary,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "اليوم: $todayLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Text(
                                text = "$todayCount حصص",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                if (isStudent) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            onClick = { onToggleMySchedule(true) },
                            color = if (myScheduleOnly) Color.White else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("schedule_preset_mine")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (myScheduleOnly) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                Text(
                                    text = "جدولي (سنتي وتخصصي)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (myScheduleOnly) MaterialTheme.colorScheme.primary else Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Surface(
                            onClick = { onToggleMySchedule(false) },
                            color = if (!myScheduleOnly) Color.White else Color.White.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("schedule_preset_all")
                        ) {
                            Text(
                                text = "جميع السنوات والبرامج",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (!myScheduleOnly) MaterialTheme.colorScheme.primary else Color.White,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleFilterCard(
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    selectedYear: AcademicYear,
    selectedProgramFilter: String,
    deptMajors: List<Major>,
    hasCustomFilters: Boolean,
    onSelectYear: (AcademicYear) -> Unit,
    onSelectProgram: (String) -> Unit,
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
                        text = "تصفية حسب السنة أو البرنامج",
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
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "السنة الدراسية",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AcademicYear.entries) { year ->
                            FilterChip(
                                selected = selectedYear == year,
                                onClick = { onSelectYear(year) },
                                label = { Text(year.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("schedule_year_${year.name.lowercase()}")
                            )
                        }
                    }

                    Text(
                        text = "البرنامج / التخصص",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = selectedProgramFilter == PROGRAM_FILTER_ALL,
                                onClick = { onSelectProgram(PROGRAM_FILTER_ALL) },
                                label = { Text("كل البرامج") },
                                modifier = Modifier.testTag("schedule_program_all")
                            )
                        }
                        item {
                            FilterChip(
                                selected = selectedProgramFilter == PROGRAM_FILTER_SHARED,
                                onClick = { onSelectProgram(PROGRAM_FILTER_SHARED) },
                                label = { Text("مقررات عامة") },
                                modifier = Modifier.testTag("schedule_program_shared")
                            )
                        }
                        items(deptMajors, key = { it.id }) { major ->
                            FilterChip(
                                selected = selectedProgramFilter == major.id,
                                onClick = { onSelectProgram(major.id) },
                                label = { Text(major.nameAr) },
                                modifier = Modifier.testTag("schedule_program_${major.id}")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekdayFilterPill(
    label: String,
    count: Int,
    selected: Boolean,
    isToday: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = Modifier.testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isToday) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondary)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
            Surface(
                color = if (selected) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                shape = CircleShape
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun DayGroupHeader(
    day: WeekdayArabic,
    count: Int,
    isToday: Boolean
) {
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
            Text(
                text = day.arabicLabel,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            if (isToday) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = "اليوم",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        Text(
            text = "$count حصص",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ScheduleViewModeSwitcher(
    selectedMode: ScheduleViewMode,
    onSelectMode: (ScheduleViewMode) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_view_mode_switcher")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ScheduleViewMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                Surface(
                    onClick = { onSelectMode(mode) },
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("schedule_mode_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = mode.icon,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = mode.arabicLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleOrganizedTableCard(
    entries: List<CourseScheduleEntry>,
    majors: List<Major>,
    todayWeekday: WeekdayArabic,
    onClickEntry: (CourseScheduleEntry) -> Unit
) {
    val totalMinutes = remember(entries) {
        entries.sumOf { parseDurationMinutes(it.startTime, it.endTime).coerceAtLeast(0) }
    }
    val totalHoursLabel = remember(totalMinutes) {
        formatTotalHoursLabel(totalMinutes)
    }
    val horizontalScrollState = rememberScrollState()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_organized_table_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card top bar with summary metrics
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "جدول المحاضرات المنظّم",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "اسحب الجدول أفقيًا أو اضغط على أي مادة لعرض التفاصيل",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(50)
                ) {
                    Text(
                        text = totalHoursLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontalScrollState)
            ) {
                // Table header row
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        .padding(vertical = 10.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Spacer(modifier = Modifier.width(6.dp))
                    TableHeaderCell("اليوم", Modifier.width(96.dp))
                    TableHeaderCell("الساعات", Modifier.width(136.dp))
                    TableHeaderCell("المادة والرمز", Modifier.width(190.dp))
                    TableHeaderCell("النوع والقاعة", Modifier.width(132.dp))
                    TableHeaderCell("المحاضر", Modifier.width(130.dp))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))

                // Table rows
                entries.forEachIndexed { index, entry ->
                    val (typeBg, typeFg) = entry.sessionType.colors()
                    val majorLabel = majors.firstOrNull { it.id == entry.majorId }?.nameAr ?: "مقرر عام"
                    val durationText = formatEntryDuration(entry.startTime, entry.endTime)
                    val isToday = entry.dayOfWeek == todayWeekday
                    val rowBg = if (index % 2 == 0) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.background.copy(alpha = 0.65f)
                    }

                    Row(
                        modifier = Modifier
                            .background(rowBg)
                            .clickable { onClickEntry(entry) }
                            .height(IntrinsicSize.Min)
                            .testTag("schedule_table_row_${entry.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Session-type accent stripe
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(typeFg)
                        )

                        Row(
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Day column
                            Column(
                                modifier = Modifier
                                    .width(96.dp)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = entry.dayOfWeek.arabicLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                                if (isToday) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "اليوم",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            }

                            // Hours column
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = "${entry.startTime} - ${entry.endTime}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (durationText.isNotBlank()) {
                                    Text(
                                        text = durationText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            // Course column
                            Column(
                                modifier = Modifier
                                    .width(190.dp)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = entry.courseCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Text(
                                        text = entry.academicYear.arabicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = entry.courseName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = majorLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Session type & Room column
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(color = typeBg, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = entry.sessionType.arabicLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = typeFg,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = entry.room,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Instructor column
                            Text(
                                text = entry.instructorName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(130.dp)
                            )
                        }
                    }

                    if (index < entries.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            // Summary footer
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "إجمالي المحاضرات المعروضة: ${entries.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = totalHoursLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TableHeaderCell(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier.padding(end = 6.dp)
    )
}

@Composable
private fun ScheduleWeeklyMatrixCard(
    entries: List<CourseScheduleEntry>,
    selectedDay: WeekdayArabic?,
    todayWeekday: WeekdayArabic,
    onClickEntry: (CourseScheduleEntry) -> Unit
) {
    val activeDays = remember(entries, selectedDay) {
        if (selectedDay != null) listOf(selectedDay)
        else WeekdayArabic.entries.filter { day -> entries.any { it.dayOfWeek == day } }
            .ifEmpty { WeekdayArabic.entries }
    }
    val timeSlots = remember(entries) {
        entries.map { it.startTime to it.endTime }
            .distinct()
            .sortedWith(compareBy({ it.first }, { it.second }))
    }
    val scrollState = rememberScrollState()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("schedule_weekly_matrix_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "شبكة الأيام والساعات",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${timeSlots.size} فترات زمنية",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(scrollState)
            ) {
                // Header row: Time column + Weekday columns
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        .padding(vertical = 10.dp, horizontal = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "الساعة",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.width(108.dp)
                    )
                    activeDays.forEach { day ->
                        Text(
                            text = if (day == todayWeekday) "${day.arabicLabel} • اليوم" else day.arabicLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (day == todayWeekday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.width(150.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                timeSlots.forEachIndexed { idx, (start, end) ->
                    val durationText = formatEntryDuration(start, end)
                    Row(
                        modifier = Modifier
                            .background(
                                if (idx % 2 == 0) MaterialTheme.colorScheme.surface
                                else MaterialTheme.colorScheme.background.copy(alpha = 0.55f)
                            )
                            .padding(vertical = 8.dp, horizontal = 10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(
                            modifier = Modifier
                                .width(108.dp)
                                .padding(end = 6.dp, top = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "$start - $end",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (durationText.isNotBlank()) {
                                Text(
                                    text = durationText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        activeDays.forEach { day ->
                            val cellEntries = entries.filter {
                                it.dayOfWeek == day && it.startTime == start && it.endTime == end
                            }
                            Column(
                                modifier = Modifier
                                    .width(150.dp)
                                    .padding(horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (cellEntries.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "—",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                } else {
                                    cellEntries.forEach { entry ->
                                        val (typeBg, typeFg) = entry.sessionType.colors()
                                        Surface(
                                            onClick = { onClickEntry(entry) },
                                            color = typeBg.copy(alpha = 0.72f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, typeFg.copy(alpha = 0.35f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Text(
                                                    text = entry.courseCode,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = typeFg
                                                )
                                                Text(
                                                    text = entry.courseName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = entry.room,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (idx < timeSlots.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }
            }
        }
    }
}

private fun parseTimeToMinutes(raw: String): Int? {
    val normalized = raw.trim().map { ch ->
        when (ch) {
            in '٠'..'٩' -> ('0' + (ch - '٠'))
            else -> ch
        }
    }.joinToString("")
    val parts = normalized.split(":")
    if (parts.size != 2) return null
    val hour = parts[0].filter { it.isDigit() }.toIntOrNull() ?: return null
    val minute = parts[1].filter { it.isDigit() }.toIntOrNull() ?: return null
    return hour * 60 + minute
}

private fun parseDurationMinutes(start: String, end: String): Int {
    val s = parseTimeToMinutes(start) ?: return 0
    val e = parseTimeToMinutes(end) ?: return 0
    return (e - s).coerceAtLeast(0)
}

private fun formatEntryDuration(start: String, end: String): String {
    val mins = parseDurationMinutes(start, end)
    if (mins <= 0) return ""
    val hours = mins / 60.0
    val rounded = (hours * 10).roundToInt() / 10.0
    return when {
        rounded == 1.0 -> "ساعة واحدة"
        rounded == 2.0 -> "ساعتان"
        rounded % 1.0 == 0.0 -> "${rounded.toInt()} ساعات"
        else -> "$rounded ساعة"
    }
}

private fun formatTotalHoursLabel(totalMinutes: Int): String {
    if (totalMinutes <= 0) return "0 ساعات"
    val hours = totalMinutes / 60.0
    val rounded = (hours * 10).roundToInt() / 10.0
    return if (rounded % 1.0 == 0.0) {
        "${rounded.toInt()} ساعة أسبوعيًا"
    } else {
        "$rounded ساعة أسبوعيًا"
    }
}

@Composable
private fun ScheduleCourseCard(
    entry: CourseScheduleEntry,
    majors: List<Major>,
    onClick: () -> Unit
) {
    val (typeBg, typeFg) = entry.sessionType.colors()
    val majorLabel = majors.firstOrNull { it.id == entry.majorId }?.nameAr ?: "مقرر عام"

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("schedule_card_${entry.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            // Color-coded session type accent bar
            Box(
                modifier = Modifier
                    .width(6.dp)
                    .fillMaxHeight()
                    .background(typeFg)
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
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${entry.startTime} - ${entry.endTime}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                        Surface(color = typeBg, shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = entry.sessionType.arabicLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = typeFg,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = entry.courseCode,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = entry.courseName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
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
                            text = entry.instructorName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = entry.room,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.School,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "$majorLabel • ${entry.academicYear.arabicLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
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

@Composable
private fun ScheduleDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun ScheduleEntryEditorDialog(
    existing: CourseScheduleEntry?,
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    defaultDepartmentId: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        academicYear: AcademicYear,
        dayOfWeek: WeekdayArabic,
        startTime: String,
        endTime: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        room: String,
        sessionType: SessionType,
        notes: String
    ) -> Unit
) {
    val allowedDepts = remember(departments, profile) {
        if (profile.isSystemAdmin) departments
        else departments.filter { it.id in profile.assignedDepartmentIds }
    }
    var deptId by remember { mutableStateOf(existing?.departmentId ?: defaultDepartmentId.ifBlank { allowedDepts.firstOrNull()?.id.orEmpty() }) }
    val deptObj = departments.firstOrNull { it.id == deptId }
    val collegeId = existing?.collegeId ?: deptObj?.collegeId ?: profile.collegeId.ifBlank { "col_eng" }
    val deptMajors = remember(majors, deptId) { majors.filter { it.departmentId == deptId } }

    var majorId by remember { mutableStateOf(existing?.majorId.orEmpty()) }
    var academicYear by remember { mutableStateOf(existing?.academicYear ?: AcademicYear.YEAR_1) }
    var dayOfWeek by remember { mutableStateOf(existing?.dayOfWeek ?: WeekdayArabic.SUNDAY) }
    var sessionType by remember { mutableStateOf(existing?.sessionType ?: SessionType.LECTURE) }
    var courseCode by remember { mutableStateOf(existing?.courseCode.orEmpty()) }
    var courseName by remember { mutableStateOf(existing?.courseName.orEmpty()) }
    var instructorName by remember { mutableStateOf(existing?.instructorName.orEmpty()) }
    var room by remember { mutableStateOf(existing?.room.orEmpty()) }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "08:30") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "10:00") }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "إضافة مقرر للجدول" else "تعديل مقرر في الجدول") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (existing == null && allowedDepts.size > 1) {
                    AcademicDropdownField(
                        label = "القسم",
                        selectedLabel = deptObj?.nameAr ?: "اختر القسم",
                        options = allowedDepts.map { it.id to it.nameAr },
                        onOptionSelected = { id ->
                            deptId = id
                            majorId = ""
                        },
                        testTag = "schedule_editor_dept"
                    )
                }

                AcademicDropdownField(
                    label = "البرنامج / التخصص",
                    selectedLabel = deptMajors.firstOrNull { it.id == majorId }?.nameAr ?: "مقرر عام لجميع برامج القسم",
                    options = listOf("" to "مقرر عام لجميع برامج القسم") + deptMajors.map { it.id to it.nameAr },
                    onOptionSelected = { majorId = it },
                    testTag = "schedule_editor_major"
                )

                AcademicDropdownField(
                    label = "السنة الدراسية",
                    selectedLabel = academicYear.arabicLabel,
                    options = AcademicYear.entries.map { it.name to it.arabicLabel },
                    onOptionSelected = { academicYear = AcademicYear.fromRaw(it) },
                    testTag = "schedule_editor_year"
                )

                AcademicDropdownField(
                    label = "اليوم",
                    selectedLabel = dayOfWeek.arabicLabel,
                    options = WeekdayArabic.entries.map { it.name to it.arabicLabel },
                    onOptionSelected = { dayOfWeek = WeekdayArabic.fromRaw(it) },
                    testTag = "schedule_editor_day"
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SessionType.entries.forEach { t ->
                        FilterChip(
                            selected = sessionType == t,
                            onClick = { sessionType = t },
                            label = { Text(t.arabicLabel) }
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = courseCode,
                        onValueChange = { courseCode = it },
                        label = { Text("الرمز") },
                        placeholder = { Text("CS201") },
                        singleLine = true,
                        modifier = Modifier.weight(0.42f)
                    )
                    OutlinedTextField(
                        value = courseName,
                        onValueChange = { courseName = it },
                        label = { Text("اسم المقرر") },
                        singleLine = true,
                        modifier = Modifier.weight(0.58f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it },
                        label = { Text("من") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it },
                        label = { Text("إلى") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = instructorName,
                    onValueChange = { instructorName = it },
                    label = { Text("أستاذ المقرر") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("القاعة أو المعمل") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("ملاحظات (اختياري)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id,
                        collegeId,
                        deptId,
                        majorId,
                        academicYear,
                        dayOfWeek,
                        startTime,
                        endTime,
                        courseCode,
                        courseName,
                        instructorName,
                        room,
                        sessionType,
                        notes
                    )
                },
                enabled = !isBusy
            ) {
                Text(if (existing == null) "حفظ في الجدول" else "تحديث")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("إلغاء") }
        }
    )
}
