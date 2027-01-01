package com.example.features.schedule.view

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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.ViewAgenda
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import kotlinx.coroutines.launch
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.features.schedule.model.MakeupRelationType
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.features.schedule.model.ScheduleChangeStatus
import com.example.features.schedule.model.ScheduleChangeType
import com.example.features.schedule.model.ScheduleDeliveryMode
import com.example.features.schedule.model.ScheduleException
import com.example.features.schedule.model.SessionType
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.model.WeekdayArabic
import com.example.core.ui.AcademicPostCard
import com.example.core.ui.EmptyAcademicState
import com.example.core.ui.FlutterPillSearchBar
import com.example.core.mvc.UiState
import com.example.core.ui.AcademicDropdownField
import com.example.core.ui.theme.DarkLabBg
import com.example.core.ui.theme.DarkLabFg
import com.example.core.ui.theme.DarkLectureBg
import com.example.core.ui.theme.DarkLectureFg
import com.example.core.ui.theme.DarkTutorialBg
import com.example.core.ui.theme.DarkTutorialFg
import com.example.core.ui.theme.LabBg
import com.example.core.ui.theme.LabFg
import com.example.core.ui.theme.LectureBg
import com.example.core.ui.theme.LectureFg
import com.example.core.ui.theme.LocalIsDarkTheme
import com.example.core.ui.theme.TutorialBg
import com.example.core.ui.theme.TutorialFg
import kotlin.math.roundToInt

@Composable
private fun SessionType.colors(): Pair<Color, Color> {
    val isDark = LocalIsDarkTheme.current
    return when (this) {
        SessionType.LECTURE -> if (isDark) DarkLectureBg to DarkLectureFg else LectureBg to LectureFg
        SessionType.LAB -> if (isDark) DarkLabBg to DarkLabFg else LabBg to LabFg
        SessionType.TUTORIAL -> if (isDark) DarkTutorialBg to DarkTutorialFg else TutorialBg to TutorialFg
    }
}

private const val PROGRAM_FILTER_ALL = "__ALL_PROGRAMS__"
private const val PROGRAM_FILTER_SHARED = "__SHARED_ONLY__"
private const val GROUP_FILTER_ALL = "__ALL_GROUPS__"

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
    studyGroups: List<StudyGroup> = emptyList(),
    schedulesState: UiState<List<CourseScheduleEntry>>,
    scheduleExceptionsState: UiState<List<ScheduleException>> = UiState.Success(emptyList()),
    postsState: UiState<List<AcademicPost>>,
    selectedManagementDeptId: String,
    isBusy: Boolean,
    estimateAudienceCount: (
        scope: AcademicPostScope,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        isSharedCourse: Boolean
    ) -> Int = { _, _, _, _, _, _ -> 0 },
    onSelectDepartment: (String) -> Unit,
    onOpenExcelImport: (() -> Unit)? = null,
    onSaveScheduleEntry: (
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        dayOfWeek: WeekdayArabic,
        startTime: String,
        endTime: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        room: String,
        sessionType: SessionType,
        academicTerm: String,
        notes: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteScheduleEntry: (CourseScheduleEntry) -> Unit,
    onSaveScheduleException: (
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        linkedScheduleId: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        changeType: ScheduleChangeType,
        status: ScheduleChangeStatus,
        deliveryMode: ScheduleDeliveryMode,
        onlineMeetingUrl: String,
        makeupRelation: MakeupRelationType,
        eventDateMillis: Long,
        eventDateLabel: String,
        dayOfWeek: WeekdayArabic,
        originalTimeRange: String,
        originalRoom: String,
        newStartTime: String,
        newEndTime: String,
        newRoom: String,
        sessionType: SessionType,
        reason: String,
        notifyAudience: Boolean,
        onSaved: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, onSaved -> onSaved() },
    onUpdateScheduleExceptionStatus: (ScheduleException, ScheduleChangeStatus, Boolean) -> Unit = { _, _, _ -> },
    onToggleDeptReasonPolicy: (String, Boolean) -> Unit = { _, _ -> },
    onSeedSampleSchedule: () -> Unit,
    onOpenSchedulePost: (AcademicPost) -> Unit,
    onShowMessage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isExportingSchedule by remember { mutableStateOf(false) }
    val canViewManagementScope = profile.isStaff || profile.isFacultyMember
    val activeDeptId = remember(profile, selectedManagementDeptId, departments) {
        when {
            profile.isSystemAdmin -> selectedManagementDeptId.ifBlank { profile.departmentId.ifBlank { departments.firstOrNull()?.id.orEmpty() } }
            profile.isDean || profile.isDepartmentHead || profile.isFacultyMember ->
                selectedManagementDeptId.takeIf { it in profile.assignedDepartmentIds }
                    ?: profile.assignedDepartmentIds.firstOrNull().orEmpty()
            else -> profile.departmentId
        }
    }
    val activeDept = departments.firstOrNull { it.id == activeDeptId }
    val deptMajors = remember(majors, activeDeptId) {
        majors.filter { it.departmentId == activeDeptId }
    }
    val deptGroups = remember(studyGroups, activeDeptId) {
        studyGroups.filter { it.departmentId == activeDeptId }
    }

    // Default to the student's own year, program & group when applicable, or ALL for staff/faculty
    var myScheduleOnly by remember(profile.uid, canViewManagementScope) { mutableStateOf(!canViewManagementScope) }
    var selectedYear by remember(profile.uid, canViewManagementScope) {
        mutableStateOf(
            if (!canViewManagementScope && profile.academicYear != AcademicYear.ALL) profile.academicYear
            else AcademicYear.ALL
        )
    }
    var selectedProgramFilter by remember(profile.uid, activeDeptId, canViewManagementScope) {
        mutableStateOf(
            if (!canViewManagementScope && profile.majorId.isNotBlank()) profile.majorId
            else PROGRAM_FILTER_ALL
        )
    }
    var selectedGroupFilter by remember(profile.uid, activeDeptId, canViewManagementScope) {
        mutableStateOf(
            if (!canViewManagementScope && profile.groupId.isNotBlank()) profile.groupId
            else GROUP_FILTER_ALL
        )
    }
    var selectedDay by remember { mutableStateOf<WeekdayArabic?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableStateOf(ScheduleViewMode.TABLE) }
    var showFiltersPanel by remember { mutableStateOf(false) }

    var detailEntry by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var editingEntry by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var showEditorDialog by remember { mutableStateOf(false) }

    var exceptionStatusFilter by remember { mutableStateOf<ScheduleChangeStatus?>(null) }
    var detailException by remember { mutableStateOf<ScheduleException?>(null) }
    var editingException by remember { mutableStateOf<ScheduleException?>(null) }
    var prefillExceptionSchedule by remember { mutableStateOf<CourseScheduleEntry?>(null) }
    var showExceptionEditor by remember { mutableStateOf(false) }

    val todayWeekday = remember { WeekdayArabic.todayOrSaturday() }

    val allSchedulesForDept = remember(schedulesState, activeDeptId) {
        val list = (schedulesState as? UiState.Success)?.data.orEmpty()
        if (activeDeptId.isBlank()) list else list.filter { it.departmentId == activeDeptId }
    }

    val allExceptionsForDept = remember(scheduleExceptionsState, activeDeptId) {
        val list = (scheduleExceptionsState as? UiState.Success)?.data.orEmpty()
        if (activeDeptId.isBlank()) list else list.filter { it.departmentId == activeDeptId }
    }

    val filteredExceptionsForSection = remember(
        allExceptionsForDept,
        myScheduleOnly,
        selectedYear,
        selectedProgramFilter,
        selectedGroupFilter,
        searchQuery,
        exceptionStatusFilter,
        canViewManagementScope,
        profile
    ) {
        val q = searchQuery.trim()
        allExceptionsForDept.filter { ex ->
            val statusMatches = if (!canViewManagementScope) {
                ex.status == ScheduleChangeStatus.PUBLISHED
            } else {
                exceptionStatusFilter == null || ex.status == exceptionStatusFilter
            }
            val yearMatches = if (myScheduleOnly && !canViewManagementScope) {
                ex.academicYear == AcademicYear.ALL || ex.academicYear == profile.academicYear
            } else {
                selectedYear == AcademicYear.ALL || ex.academicYear == selectedYear || ex.academicYear == AcademicYear.ALL
            }
            val programMatches = if (myScheduleOnly && !canViewManagementScope) {
                ex.majorId.isBlank() || ex.majorId == profile.majorId
            } else {
                when (selectedProgramFilter) {
                    PROGRAM_FILTER_ALL -> true
                    PROGRAM_FILTER_SHARED -> ex.majorId.isBlank()
                    else -> ex.majorId == selectedProgramFilter || ex.majorId.isBlank()
                }
            }
            val groupMatches = if (myScheduleOnly && !canViewManagementScope) {
                ex.groupId.isBlank() || profile.groupId.isBlank() || ex.groupId.equals(profile.groupId, ignoreCase = true)
            } else {
                selectedGroupFilter == GROUP_FILTER_ALL || ex.groupId.isBlank() || ex.groupId.equals(selectedGroupFilter, ignoreCase = true)
            }
            val queryMatches = q.isEmpty() ||
                ex.courseName.contains(q, ignoreCase = true) ||
                ex.courseCode.contains(q, ignoreCase = true) ||
                ex.instructorName.contains(q, ignoreCase = true) ||
                ex.newRoom.contains(q, ignoreCase = true) ||
                ex.reason.contains(q, ignoreCase = true) ||
                ex.eventDateLabel.contains(q, ignoreCase = true) ||
                ex.dayOfWeek.arabicLabel.contains(q, ignoreCase = true)
            statusMatches && yearMatches && programMatches && groupMatches && queryMatches
        }
    }

    val publishedCalendarExceptions = remember(
        allExceptionsForDept,
        myScheduleOnly,
        selectedYear,
        selectedProgramFilter,
        selectedGroupFilter,
        searchQuery,
        canViewManagementScope,
        profile
    ) {
        val q = searchQuery.trim()
        allExceptionsForDept.filter { ex ->
            ex.status == ScheduleChangeStatus.PUBLISHED &&
                (if (myScheduleOnly && !canViewManagementScope) {
                    ex.academicYear == AcademicYear.ALL || ex.academicYear == profile.academicYear
                } else {
                    selectedYear == AcademicYear.ALL || ex.academicYear == selectedYear || ex.academicYear == AcademicYear.ALL
                }) &&
                (if (myScheduleOnly && !canViewManagementScope) {
                    ex.majorId.isBlank() || ex.majorId == profile.majorId
                } else {
                    when (selectedProgramFilter) {
                        PROGRAM_FILTER_ALL -> true
                        PROGRAM_FILTER_SHARED -> ex.majorId.isBlank()
                        else -> ex.majorId == selectedProgramFilter || ex.majorId.isBlank()
                    }
                }) &&
                (if (myScheduleOnly && !canViewManagementScope) {
                    ex.groupId.isBlank() || profile.groupId.isBlank() || ex.groupId.equals(profile.groupId, ignoreCase = true)
                } else {
                    selectedGroupFilter == GROUP_FILTER_ALL || ex.groupId.isBlank() || ex.groupId.equals(selectedGroupFilter, ignoreCase = true)
                }) &&
                (q.isEmpty() ||
                    ex.courseName.contains(q, ignoreCase = true) ||
                    ex.courseCode.contains(q, ignoreCase = true) ||
                    ex.instructorName.contains(q, ignoreCase = true) ||
                    ex.newRoom.contains(q, ignoreCase = true) ||
                    ex.eventDateLabel.contains(q, ignoreCase = true) ||
                    ex.dayOfWeek.arabicLabel.contains(q, ignoreCase = true))
        }
    }

    val displayedCalendarExceptions = remember(publishedCalendarExceptions, selectedDay) {
        val base = if (selectedDay == null) {
            publishedCalendarExceptions
        } else {
            publishedCalendarExceptions.filter { it.dayOfWeek == selectedDay }
        }
        base.sortedWith(compareBy({ it.dayOfWeek.sortOrder }, { it.eventDateLabel }, { it.newStartTime }))
    }

    val filteredByYearAndProgram = remember(
        allSchedulesForDept,
        myScheduleOnly,
        selectedYear,
        selectedProgramFilter,
        selectedGroupFilter,
        searchQuery,
        profile
    ) {
        val q = searchQuery.trim()
        allSchedulesForDept.filter { entry ->
            val yearMatches = if (myScheduleOnly && !canViewManagementScope) {
                entry.academicYear == AcademicYear.ALL || entry.academicYear == profile.academicYear
            } else {
                selectedYear == AcademicYear.ALL || entry.academicYear == selectedYear || entry.academicYear == AcademicYear.ALL
            }

            val programMatches = if (myScheduleOnly && !canViewManagementScope) {
                entry.majorId.isBlank() || entry.majorId == profile.majorId
            } else {
                when (selectedProgramFilter) {
                    PROGRAM_FILTER_ALL -> true
                    PROGRAM_FILTER_SHARED -> entry.majorId.isBlank()
                    else -> entry.majorId == selectedProgramFilter || entry.majorId.isBlank()
                }
            }

            val groupMatches = if (myScheduleOnly && !canViewManagementScope) {
                entry.groupId.isBlank() || profile.groupId.isBlank() || entry.groupId == profile.groupId
            } else {
                selectedGroupFilter == GROUP_FILTER_ALL || entry.groupId.isBlank() || entry.groupId == selectedGroupFilter
            }

            val queryMatches = q.isEmpty() ||
                entry.courseName.contains(q, ignoreCase = true) ||
                entry.courseCode.contains(q, ignoreCase = true) ||
                entry.instructorName.contains(q, ignoreCase = true) ||
                entry.room.contains(q, ignoreCase = true) ||
                entry.dayOfWeek.arabicLabel.contains(q, ignoreCase = true)

            yearMatches && programMatches && groupMatches && queryMatches
        }
    }

    val countsByDay = remember(filteredByYearAndProgram, publishedCalendarExceptions) {
        WeekdayArabic.entries.associateWith { day ->
            filteredByYearAndProgram.count { it.dayOfWeek == day } +
                publishedCalendarExceptions.count { it.dayOfWeek == day }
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
    val exceptionsByDay = remember(displayedCalendarExceptions) {
        displayedCalendarExceptions.groupBy { it.dayOfWeek }
    }
    val linkedScheduleIdsWithException = remember(publishedCalendarExceptions) {
        publishedCalendarExceptions.mapNotNull { it.linkedScheduleId.takeIf(String::isNotBlank) }.toSet()
    }

    val schedulePosts = remember(postsState, canViewManagementScope, activeDeptId) {
        val list = (postsState as? UiState.Success)?.data.orEmpty()
        list.filter { post ->
            post.category == PostCategory.SCHEDULE &&
                (canViewManagementScope || post.status == PostStatus.PUBLISHED) &&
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
                        isStudent = !canViewManagementScope,
                        myScheduleOnly = myScheduleOnly,
                        onToggleMySchedule = { enableMine ->
                            myScheduleOnly = enableMine
                            if (enableMine) {
                                selectedYear = profile.academicYear
                                selectedProgramFilter = profile.majorId.ifBlank { PROGRAM_FILTER_ALL }
                                selectedGroupFilter = profile.groupId.ifBlank { GROUP_FILTER_ALL }
                            } else {
                                selectedYear = AcademicYear.ALL
                                selectedProgramFilter = PROGRAM_FILTER_ALL
                                selectedGroupFilter = GROUP_FILTER_ALL
                            }
                        },
                        onSelectToday = {
                            selectedDay = if (selectedDay == todayWeekday) null else todayWeekday
                        }
                    )
                }

                // Staff/faculty department switcher if assigned to multiple departments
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

                // Interactive Year, Program & Group filter card
                item {
                    ScheduleFilterCard(
                        expanded = showFiltersPanel,
                        onToggleExpanded = { showFiltersPanel = !showFiltersPanel },
                        selectedYear = selectedYear,
                        selectedProgramFilter = selectedProgramFilter,
                        selectedGroupFilter = selectedGroupFilter,
                        deptMajors = deptMajors,
                        deptGroups = deptGroups,
                        hasCustomFilters = searchQuery.isNotBlank() ||
                            selectedYear != AcademicYear.ALL ||
                            selectedProgramFilter != PROGRAM_FILTER_ALL ||
                            selectedGroupFilter != GROUP_FILTER_ALL ||
                            selectedDay != null,
                        onSelectYear = { year ->
                            myScheduleOnly = false
                            selectedYear = year
                        },
                        onSelectProgram = { programId ->
                            myScheduleOnly = false
                            selectedProgramFilter = programId
                        },
                        onSelectGroup = { groupId ->
                            myScheduleOnly = false
                            selectedGroupFilter = groupId
                        },
                        onResetFilters = {
                            myScheduleOnly = false
                            searchQuery = ""
                            selectedYear = AcademicYear.ALL
                            selectedProgramFilter = PROGRAM_FILTER_ALL
                            selectedGroupFilter = GROUP_FILTER_ALL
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

                // Export weekly schedule (PDF & ICS calendar) — available to all users
                item(key = "schedule_export_actions") {
                    val exportPdfCd = stringResource(R.string.schedule_export_pdf_cd)
                    val exportIcsCd = stringResource(R.string.schedule_export_ics_cd)
                    val exportTitle = activeDept?.nameAr?.takeIf { it.isNotBlank() }?.let {
                        "${stringResource(R.string.title_tab_schedule)} — $it"
                    } ?: stringResource(R.string.title_tab_schedule)
                    val exportSubtitle = buildList {
                        if (selectedYear != AcademicYear.ALL) add(selectedYear.arabicLabel)
                        selectedDay?.let { add(it.arabicLabel) }
                    }.joinToString(" • ")

                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            OutlinedButton(
                                onClick = {
                                    if (displayedEntries.isEmpty() && displayedCalendarExceptions.isEmpty()) {
                                        onShowMessage(context.getString(R.string.schedule_export_empty))
                                        return@OutlinedButton
                                    }
                                    isExportingSchedule = true
                                    coroutineScope.launch {
                                        ScheduleExportManager.exportSchedulePdf(
                                            context = context,
                                            title = exportTitle,
                                            subtitle = exportSubtitle,
                                            entries = displayedEntries,
                                            exceptions = displayedCalendarExceptions
                                        ).onSuccess { exported ->
                                            onShowMessage(
                                                context.getString(
                                                    R.string.schedule_export_pdf_success,
                                                    exported.fileName,
                                                    exported.locationLabel
                                                )
                                            )
                                            ScheduleExportManager.openExportedFile(
                                                context = context,
                                                file = exported,
                                                mimeType = "application/pdf",
                                                chooserTitle = context.getString(R.string.schedule_export_share_title),
                                                onError = {
                                                    onShowMessage(
                                                        context.getString(
                                                            R.string.schedule_export_open_error,
                                                            exported.fileName
                                                        )
                                                    )
                                                }
                                            )
                                        }.onFailure { err ->
                                            onShowMessage(
                                                err.message ?: context.getString(R.string.schedule_export_pdf_error)
                                            )
                                        }
                                        isExportingSchedule = false
                                    }
                                },
                                enabled = !isExportingSchedule,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { contentDescription = exportPdfCd }
                                    .testTag("schedule_export_pdf_button")
                            ) {
                                if (isExportingSchedule) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        Icons.Rounded.PictureAsPdf,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.schedule_export_pdf))
                            }
                        }
                        item {
                            OutlinedButton(
                                onClick = {
                                    if (displayedEntries.isEmpty() && displayedCalendarExceptions.isEmpty()) {
                                        onShowMessage(context.getString(R.string.schedule_export_empty))
                                        return@OutlinedButton
                                    }
                                    isExportingSchedule = true
                                    coroutineScope.launch {
                                        ScheduleExportManager.exportScheduleIcs(
                                            context = context,
                                            title = exportTitle,
                                            entries = displayedEntries,
                                            exceptions = displayedCalendarExceptions
                                        ).onSuccess { exported ->
                                            onShowMessage(
                                                context.getString(
                                                    R.string.schedule_export_ics_success,
                                                    exported.fileName,
                                                    exported.locationLabel
                                                )
                                            )
                                            ScheduleExportManager.openExportedFile(
                                                context = context,
                                                file = exported,
                                                mimeType = "text/calendar",
                                                chooserTitle = context.getString(R.string.schedule_export_share_title),
                                                onError = {
                                                    onShowMessage(
                                                        context.getString(
                                                            R.string.schedule_export_open_error,
                                                            exported.fileName
                                                        )
                                                    )
                                                }
                                            )
                                        }.onFailure { err ->
                                            onShowMessage(
                                                err.message ?: context.getString(R.string.schedule_export_ics_error)
                                            )
                                        }
                                        isExportingSchedule = false
                                    }
                                },
                                enabled = !isExportingSchedule,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .semantics { contentDescription = exportIcsCd }
                                    .testTag("schedule_export_ics_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Event,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.schedule_export_ics))
                            }
                        }
                    }
                }

                if (profile.canManageDepartment(activeDeptId)) {
                    item {
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            item {
                                Button(
                                    onClick = {
                                        editingEntry = null
                                        showEditorDialog = true
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier.testTag("btn_add_schedule_top")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("إضافة مقرر للجدول")
                                }
                            }
                            if (onOpenExcelImport != null) {
                                item {
                                    OutlinedButton(
                                        onClick = onOpenExcelImport,
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("btn_import_schedule_excel")
                                    ) {
                                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("استيراد من Excel")
                                    }
                                }
                            }
                            if (allSchedulesForDept.isEmpty()) {
                                item {
                                    OutlinedButton(
                                        onClick = onSeedSampleSchedule,
                                        enabled = !isBusy,
                                        modifier = Modifier.testTag("btn_seed_schedule_top")
                                    ) {
                                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("تهيئة جدول تجريبي")
                                    }
                                }
                            }
                        }
                    }
                }

                // Dedicated section: Makeup Lectures & Temporary Schedule Changes
                item(key = "schedule_exceptions_section_item") {
                    ScheduleExceptionsSection(
                        profile = profile,
                        activeDept = activeDept,
                        majors = majors,
                        studyGroups = studyGroups,
                        exceptionsState = scheduleExceptionsState,
                        filteredExceptions = filteredExceptionsForSection,
                        statusFilter = exceptionStatusFilter,
                        isBusy = isBusy,
                        onSelectStatusFilter = { exceptionStatusFilter = it },
                        onAddClick = {
                            editingException = null
                            prefillExceptionSchedule = null
                            showExceptionEditor = true
                        },
                        onToggleDeptReasonPolicy = { requireReason ->
                            if (activeDeptId.isNotBlank()) {
                                onToggleDeptReasonPolicy(activeDeptId, requireReason)
                            }
                        },
                        onClickException = { detailException = it }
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
                                count = filteredByYearAndProgram.size + publishedCalendarExceptions.size,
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
                        if (displayedEntries.isEmpty() && displayedCalendarExceptions.isEmpty()) {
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
                                                        editingEntry = null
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
                                                    Text("إضافة مقرر")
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
                                            calendarExceptions = displayedCalendarExceptions,
                                            linkedScheduleIdsWithException = linkedScheduleIdsWithException,
                                            majors = majors,
                                            todayWeekday = todayWeekday,
                                            onClickEntry = { detailEntry = it },
                                            onClickException = { detailException = it }
                                        )
                                    }
                                }
                                ScheduleViewMode.MATRIX -> {
                                    item(key = "schedule_weekly_matrix") {
                                        ScheduleWeeklyMatrixCard(
                                            entries = displayedEntries,
                                            calendarExceptions = displayedCalendarExceptions,
                                            selectedDay = selectedDay,
                                            todayWeekday = todayWeekday,
                                            onClickEntry = { detailEntry = it },
                                            onClickException = { detailException = it }
                                        )
                                    }
                                }
                                ScheduleViewMode.CARDS -> {
                                    val activeDays = (groupedByDay.keys + exceptionsByDay.keys)
                                        .distinct()
                                        .sortedBy { it.sortOrder }
                                    activeDays.forEach { day ->
                                        val entries = groupedByDay[day].orEmpty()
                                        val dayExceptions = exceptionsByDay[day].orEmpty()
                                        item(key = "header_${day.name}") {
                                            DayGroupHeader(
                                                day = day,
                                                count = entries.size + dayExceptions.size,
                                                isToday = day == todayWeekday
                                            )
                                        }
                                        items(entries, key = { it.id }) { entry ->
                                            ScheduleCourseCard(
                                                entry = entry,
                                                majors = majors,
                                                hasLinkedTemporaryChange = entry.id in linkedScheduleIdsWithException,
                                                onClick = { detailEntry = entry }
                                            )
                                        }
                                        items(dayExceptions, key = { "cal_ex_${it.id}" }) { ex ->
                                            ScheduleCalendarExceptionCard(
                                                exception = ex,
                                                onClick = { detailException = ex }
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
                                    showStatusChip = canViewManagementScope,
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
        val groupName = studyGroups.firstOrNull { it.id == currentDetail.groupId }?.nameAr
            ?: if (currentDetail.groupId.isBlank()) "جميع المجموعات" else currentDetail.groupId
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
                        ScheduleDetailRow("أستاذ المقرر", currentDetail.instructorName.ifBlank { "غير محدد" })
                        ScheduleDetailRow("القسم", deptName)
                        ScheduleDetailRow("البرنامج", majorName)
                        ScheduleDetailRow("المجموعة الدراسية", groupName)
                        ScheduleDetailRow("السنة الدراسية", currentDetail.academicYear.arabicLabel)
                        if (currentDetail.academicTerm.isNotBlank()) {
                            ScheduleDetailRow("الفصل / الفترة", currentDetail.academicTerm)
                        }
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

                if (profile.canManageCourse(currentDetail.departmentId, currentDetail.courseCode)) {
                    OutlinedButton(
                        onClick = {
                            val target = currentDetail
                            detailEntry = null
                            editingException = null
                            prefillExceptionSchedule = target
                            showExceptionEditor = true
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("schedule_create_exception_from_entry")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("إنشاء محاضرة تعويضية / تغيير مؤقت لهذه الحصة")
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
                            modifier = Modifier
                                .weight(1f)
                                .testTag("schedule_archive_entry_button")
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

    // Staff course schedule editor dialog
    if (showEditorDialog) {
        ScheduleEntryEditorDialog(
            existing = editingEntry,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            defaultDepartmentId = activeDeptId,
            isBusy = isBusy,
            onDismiss = {
                showEditorDialog = false
                editingEntry = null
            },
            onSave = { existingId, collegeId, deptId, majorId, groupId, year, day, start, end, code, name, instructor, room, type, term, notes ->
                onSaveScheduleEntry(
                    existingId,
                    collegeId,
                    deptId,
                    majorId,
                    groupId,
                    year,
                    day,
                    start,
                    end,
                    code,
                    name,
                    instructor,
                    room,
                    type,
                    term,
                    notes
                ) {
                    showEditorDialog = false
                    editingEntry = null
                }
            }
        )
    }

    val activeDetailException = detailException
    if (activeDetailException != null) {
        ScheduleExceptionDetailSheet(
            exception = activeDetailException,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            isBusy = isBusy,
            onDismiss = { detailException = null },
            onEdit = { ex ->
                detailException = null
                editingException = ex
                prefillExceptionSchedule = null
                showExceptionEditor = true
            },
            onUpdateStatus = { ex, newStatus, notify ->
                detailException = null
                onUpdateScheduleExceptionStatus(ex, newStatus, notify)
            }
        )
    }

    if (showExceptionEditor) {
        ScheduleExceptionEditorDialog(
            existing = editingException,
            prefillFromSchedule = prefillExceptionSchedule,
            profile = profile,
            departments = departments,
            majors = majors,
            studyGroups = studyGroups,
            availableSchedules = allSchedulesForDept,
            defaultDepartmentId = activeDeptId,
            isBusy = isBusy,
            estimateAudienceCount = estimateAudienceCount,
            onDismiss = {
                showExceptionEditor = false
                editingException = null
                prefillExceptionSchedule = null
            },
            onSave = { existingId, collegeId, deptId, majorId, groupId, year, linkedId, code, name, instructor, chType, st, mode, url, relation, dateMillis, dateLabel, day, origTime, origRoom, start, end, room, sessType, rsn, notify ->
                onSaveScheduleException(
                    existingId,
                    collegeId,
                    deptId,
                    majorId,
                    groupId,
                    year,
                    linkedId,
                    code,
                    name,
                    instructor,
                    chType,
                    st,
                    mode,
                    url,
                    relation,
                    dateMillis,
                    dateLabel,
                    day,
                    origTime,
                    origRoom,
                    start,
                    end,
                    room,
                    sessType,
                    rsn,
                    notify
                ) {
                    showExceptionEditor = false
                    editingException = null
                    prefillExceptionSchedule = null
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
    selectedGroupFilter: String,
    deptMajors: List<Major>,
    deptGroups: List<StudyGroup>,
    hasCustomFilters: Boolean,
    onSelectYear: (AcademicYear) -> Unit,
    onSelectProgram: (String) -> Unit,
    onSelectGroup: (String) -> Unit,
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
                        text = "تصفية حسب السنة أو البرنامج أو المجموعة",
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

                    if (deptGroups.isNotEmpty()) {
                        Text(
                            text = "المجموعة الدراسية",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = selectedGroupFilter == GROUP_FILTER_ALL,
                                    onClick = { onSelectGroup(GROUP_FILTER_ALL) },
                                    label = { Text("كل المجموعات") },
                                    modifier = Modifier.testTag("schedule_group_all")
                                )
                            }
                            items(deptGroups, key = { it.id }) { group ->
                                FilterChip(
                                    selected = selectedGroupFilter == group.id,
                                    onClick = { onSelectGroup(group.id) },
                                    label = { Text(group.nameAr) },
                                    modifier = Modifier.testTag("schedule_group_${group.id}")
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
    calendarExceptions: List<ScheduleException>,
    linkedScheduleIdsWithException: Set<String>,
    majors: List<Major>,
    todayWeekday: WeekdayArabic,
    onClickEntry: (CourseScheduleEntry) -> Unit,
    onClickException: (ScheduleException) -> Unit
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

                // Table rows (permanent entries)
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
                                    if (entry.id in linkedScheduleIdsWithException) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "تغيير مؤقت",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = entry.academicYear.arabicLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
                                text = entry.instructorName.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(130.dp)
                            )
                        }
                    }

                    if (index < entries.lastIndex || calendarExceptions.isNotEmpty()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                    }
                }

                // Published temporary / makeup exceptions displayed in their day without altering permanent rows
                calendarExceptions.forEachIndexed { idx, ex ->
                    val (exBg, exFg) = ex.changeType.badgeColors()
                    Row(
                        modifier = Modifier
                            .background(exBg.copy(alpha = 0.28f))
                            .clickable { onClickException(ex) }
                            .height(IntrinsicSize.Min)
                            .testTag("schedule_table_exception_row_${ex.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .fillMaxHeight()
                                .background(exFg)
                        )
                        Row(
                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(96.dp)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = ex.dayOfWeek.arabicLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = exFg
                                )
                                Text(
                                    text = ex.eventDateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .width(136.dp)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = if (ex.newStartTime.isNotBlank() && ex.newEndTime.isNotBlank()) {
                                        "${ex.newStartTime} - ${ex.newEndTime}"
                                    } else {
                                        ex.originalTimeRange.ifBlank { "—" }
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = exFg
                                )
                                Surface(color = exFg, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = ex.changeType.shortCalendarTag(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Column(
                                modifier = Modifier
                                    .width(190.dp)
                                    .padding(end = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = ex.courseCode,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = exFg
                                )
                                Text(
                                    text = ex.courseName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Column(
                                modifier = Modifier
                                    .width(132.dp)
                                    .padding(end = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (ex.deliveryMode == ScheduleDeliveryMode.ONLINE) "عن بُعد" else ex.sessionType.arabicLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = exFg,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (ex.deliveryMode == ScheduleDeliveryMode.ONLINE) "رابط مرفق" else ex.newRoom.ifBlank { "—" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = ex.instructorName.ifBlank { "—" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.width(130.dp)
                            )
                        }
                    }
                    if (idx < calendarExceptions.lastIndex) {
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
                    text = "ثابت: ${entries.size} • تعويضية/مؤقتة: ${calendarExceptions.size}",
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
    calendarExceptions: List<ScheduleException>,
    selectedDay: WeekdayArabic?,
    todayWeekday: WeekdayArabic,
    onClickEntry: (CourseScheduleEntry) -> Unit,
    onClickException: (ScheduleException) -> Unit
) {
    val activeDays = remember(entries, calendarExceptions, selectedDay) {
        if (selectedDay != null) listOf(selectedDay)
        else WeekdayArabic.entries.filter { day ->
            entries.any { it.dayOfWeek == day } || calendarExceptions.any { it.dayOfWeek == day }
        }.ifEmpty { WeekdayArabic.entries }
    }
    val timeSlots = remember(entries, calendarExceptions) {
        val permanentSlots = entries.map { it.startTime to it.endTime }
        val exceptionSlots = calendarExceptions.mapNotNull { ex ->
            val start = ex.newStartTime.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val end = ex.newEndTime.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            start to end
        }
        (permanentSlots + exceptionSlots)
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
                            val cellExceptions = calendarExceptions.filter {
                                it.dayOfWeek == day && it.newStartTime == start && it.newEndTime == end
                            }
                            Column(
                                modifier = Modifier
                                    .width(150.dp)
                                    .padding(horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (cellEntries.isEmpty() && cellExceptions.isEmpty()) {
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
                                    cellExceptions.forEach { ex ->
                                        val (exBg, exFg) = ex.changeType.badgeColors()
                                        Surface(
                                            onClick = { onClickException(ex) },
                                            color = exBg.copy(alpha = 0.85f),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.5.dp, exFg.copy(alpha = 0.55f)),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp)
                                            ) {
                                                Surface(color = exFg, shape = RoundedCornerShape(4.dp)) {
                                                    Text(
                                                        text = "${ex.changeType.shortCalendarTag()} • ${ex.eventDateLabel}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Color.White,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                                Text(
                                                    text = ex.courseName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (ex.deliveryMode == ScheduleDeliveryMode.ONLINE) "عن بُعد" else ex.newRoom,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = exFg,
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
    hasLinkedTemporaryChange: Boolean = false,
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
                        if (hasLinkedTemporaryChange) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "تغيير مؤقت",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                )
                            }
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
                            text = entry.instructorName.ifBlank { "المحاضر: غير محدد" },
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEntryEditorDialog(
    existing: CourseScheduleEntry?,
    profile: UserProfile,
    departments: List<Department>,
    majors: List<Major>,
    studyGroups: List<StudyGroup>,
    defaultDepartmentId: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        dayOfWeek: WeekdayArabic,
        startTime: String,
        endTime: String,
        courseCode: String,
        courseName: String,
        instructorName: String,
        room: String,
        sessionType: SessionType,
        academicTerm: String,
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
    var groupId by remember { mutableStateOf(existing?.groupId.orEmpty()) }
    val deptGroups = remember(studyGroups, deptId, majorId) {
        studyGroups.filter {
            it.departmentId == deptId && (it.majorId.isBlank() || majorId.isBlank() || it.majorId == majorId)
        }
    }
    var academicYear by remember { mutableStateOf(existing?.academicYear ?: AcademicYear.YEAR_1) }
    var dayOfWeek by remember { mutableStateOf(existing?.dayOfWeek ?: WeekdayArabic.SUNDAY) }
    var sessionType by remember { mutableStateOf(existing?.sessionType ?: SessionType.LECTURE) }
    var courseCode by remember { mutableStateOf(existing?.courseCode.orEmpty()) }
    var courseName by remember { mutableStateOf(existing?.courseName.orEmpty()) }
    var instructorName by remember { mutableStateOf(existing?.instructorName.orEmpty()) }
    var room by remember { mutableStateOf(existing?.room.orEmpty()) }
    var startTime by remember { mutableStateOf(existing?.startTime ?: "08:30") }
    var endTime by remember { mutableStateOf(existing?.endTime ?: "10:00") }
    var academicTerm by remember { mutableStateOf(existing?.academicTerm ?: "الفصل الحالي") }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    val durationPreview = remember(startTime, endTime) { formatEntryDuration(startTime, endTime) }
    val timePresets = remember {
        listOf(
            "08:00" to "09:30",
            "09:30" to "11:00",
            "11:00" to "12:30",
            "12:30" to "14:00",
            "14:00" to "15:30"
        )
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
            // Hero Header Banner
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
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (existing == null) "إضافة مقرر للجدول" else "تعديل مقرر في الجدول",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${deptObj?.nameAr ?: "القسم الأكاديمي"} • ${dayOfWeek.arabicLabel} ($startTime - $endTime)",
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

            // Scrollable Form Sections
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Section 1: Session Type & Day
                ScheduleEditorSectionCard(title = "نوع الحصة ويوم المحاضرة") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SessionType.entries.forEach { type ->
                            val selected = sessionType == type
                            val (typeBg, typeFg) = type.colors()
                            val icon = when (type) {
                                SessionType.LECTURE -> Icons.AutoMirrored.Rounded.MenuBook
                                SessionType.LAB -> Icons.Rounded.Science
                                SessionType.TUTORIAL -> Icons.Rounded.Groups
                            }
                            Surface(
                                onClick = { sessionType = type },
                                color = if (selected) typeBg else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) typeFg else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                ),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) typeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = type.arabicLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) typeFg else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "يوم الأسبوع",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("schedule_editor_day")
                    ) {
                        items(WeekdayArabic.entries) { day ->
                            val selected = dayOfWeek == day
                            FilterChip(
                                selected = selected,
                                onClick = { dayOfWeek = day },
                                label = {
                                    Text(
                                        text = day.arabicLabel,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                leadingIcon = if (selected) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }
                }

                // Section 2: Course & Instructor Details
                ScheduleEditorSectionCard(title = "بيانات المقرر والقاعة") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = courseCode,
                            onValueChange = { courseCode = it },
                            label = { Text("الرمز *") },
                            placeholder = { Text("CS201") },
                            leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(0.42f)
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
                        value = instructorName,
                        onValueChange = { instructorName = it },
                        label = { Text("أستاذ المقرر (اختياري)") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = room,
                        onValueChange = { room = it },
                        label = { Text("القاعة أو المعمل *") },
                        leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Section 3: Time Slot
                ScheduleEditorSectionCard(
                    title = "التوقيت الزمني",
                    badgeText = durationPreview.takeIf { it.isNotBlank() }
                ) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(timePresets) { (presetStart, presetEnd) ->
                            val isSelected = startTime == presetStart && endTime == presetEnd
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    startTime = presetStart
                                    endTime = presetEnd
                                },
                                label = { Text("$presetStart - $presetEnd") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startTime,
                            onValueChange = { startTime = it },
                            label = { Text("من") },
                            leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endTime,
                            onValueChange = { endTime = it },
                            label = { Text("إلى") },
                            leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Section 4: Audience & Notes
                ScheduleEditorSectionCard(title = "الفئة المستهدفة والملاحظات") {
                    if (existing == null && allowedDepts.size > 1) {
                        AcademicDropdownField(
                            label = "القسم",
                            selectedLabel = deptObj?.nameAr ?: "اختر القسم",
                            options = allowedDepts.map { it.id to it.nameAr },
                            onOptionSelected = { id ->
                                deptId = id
                                majorId = ""
                                groupId = ""
                            },
                            testTag = "schedule_editor_dept"
                        )
                    }

                    Text(
                        text = "السنة الدراسية",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.testTag("schedule_editor_year")
                    ) {
                        items(AcademicYear.entries) { year ->
                            val selected = academicYear == year
                            FilterChip(
                                selected = selected,
                                onClick = { academicYear = year },
                                label = { Text(year.arabicLabel) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    AcademicDropdownField(
                        label = "البرنامج / التخصص",
                        selectedLabel = deptMajors.firstOrNull { it.id == majorId }?.nameAr ?: "مقرر عام لجميع برامج القسم",
                        options = listOf("" to "مقرر عام لجميع برامج القسم") + deptMajors.map { it.id to it.nameAr },
                        onOptionSelected = {
                            majorId = it
                            groupId = ""
                        },
                        testTag = "schedule_editor_major"
                    )

                    if (deptGroups.isNotEmpty()) {
                        AcademicDropdownField(
                            label = "المجموعة الدراسية",
                            selectedLabel = deptGroups.firstOrNull { it.id == groupId }?.nameAr ?: "جميع المجموعات",
                            options = listOf("" to "جميع المجموعات") + deptGroups.map { it.id to it.nameAr },
                            onOptionSelected = { groupId = it },
                            testTag = "schedule_editor_group"
                        )
                    }

                    OutlinedTextField(
                        value = academicTerm,
                        onValueChange = { academicTerm = it },
                        label = { Text("الفصل / الفترة الأكاديمية (اختياري)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("ملاحظات إضافية (اختياري)") },
                        leadingIcon = { Icon(Icons.Rounded.Notes, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        maxLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Sticky Bottom Action Bar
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
                            onSave(
                                existing?.id,
                                collegeId,
                                deptId,
                                majorId,
                                groupId,
                                academicYear,
                                dayOfWeek,
                                startTime,
                                endTime,
                                courseCode,
                                courseName,
                                instructorName,
                                room,
                                sessionType,
                                academicTerm,
                                notes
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
                            text = if (existing == null) "حفظ في الجدول" else "تحديث المقرر",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScheduleEditorSectionCard(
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
