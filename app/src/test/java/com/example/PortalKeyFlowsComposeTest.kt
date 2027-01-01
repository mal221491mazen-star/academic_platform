package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.AnnouncementType
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.PostCategory
import com.example.core.model.PostStatus
import com.example.core.model.RegulationScope
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.model.WeekdayArabic
import com.example.core.mvc.UiState
import com.example.core.preferences.ThemePreference
import com.example.core.storage.OfflineCacheRegistry
import com.example.core.ui.OfflineAvailableBadge
import com.example.core.ui.theme.AcademicPlatformTheme
import com.example.features.announcements.view.AnnouncementFeedScreen
import com.example.features.profile.view.ProfileScreen
import com.example.features.regulations.model.RegulationDocument
import com.example.features.regulations.view.RegulationsScreen
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.schedule.model.SessionType
import com.example.features.schedule.view.ScheduleScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PortalKeyFlowsComposeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val csDept = Department(
        id = "dept_cs",
        collegeId = "col_eng",
        nameAr = "علوم الحاسوب",
        nameEn = "Computer Science",
        code = "CS"
    )

    private val studentProfile = UserProfile(
        uid = "stu_1",
        displayName = "طالب تجريبي",
        studentNumber = "20260001",
        role = UserRole.STUDENT,
        verificationStatus = VerificationStatus.APPROVED,
        collegeId = "col_eng",
        departmentId = "dept_cs",
        majorId = "major_ai",
        academicYear = AcademicYear.YEAR_2
    )

    private val facultyProfile = studentProfile.copy(
        uid = "fac_1",
        displayName = "د. عضو هيئة تدريس",
        studentNumber = "",
        role = UserRole.FACULTY_MEMBER,
        assignedDepartmentIds = listOf("dept_cs"),
        assignedCourseCodes = listOf("CS201")
    )

    private val headProfile = studentProfile.copy(
        uid = "head_1",
        displayName = "د. رئيس القسم",
        studentNumber = "",
        role = UserRole.DEPARTMENT_HEAD,
        assignedDepartmentIds = listOf("dept_cs")
    )

    private val sampleEntry = CourseScheduleEntry(
        id = "sched_1",
        collegeId = "col_eng",
        departmentId = "dept_cs",
        majorId = "major_ai",
        groupId = "",
        academicYear = AcademicYear.YEAR_2,
        dayOfWeek = WeekdayArabic.SUNDAY,
        startTime = "08:30",
        endTime = "10:00",
        courseCode = "CS201",
        courseName = "هياكل البيانات",
        instructorName = "د. سارة",
        room = "قاعة 101",
        sessionType = SessionType.LECTURE
    )

    @Test
    fun offlineAvailableBadge_displaysLocalizedArabicLabelAndTag() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val expectedLabel = context.getString(R.string.offline_available_badge)

        composeTestRule.setContent {
            AcademicPlatformTheme {
                OfflineAvailableBadge(tagSuffix = "test_item")
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("offline_available_badge_test_item").assertIsDisplayed()
        composeTestRule.onNodeWithText(expectedLabel).assertIsDisplayed()
    }

    @Test
    fun scheduleScreen_showsExportButtonsForStudent_andHidesAdminAddButton() {
        composeTestRule.setContent {
            AcademicPlatformTheme {
                ScheduleScreen(
                    profile = studentProfile,
                    departments = listOf(csDept),
                    majors = emptyList(),
                    schedulesState = UiState.Success(listOf(sampleEntry)),
                    postsState = UiState.Success(emptyList()),
                    selectedManagementDeptId = "dept_cs",
                    isBusy = false,
                    onSelectDepartment = {},
                    onSaveScheduleEntry = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, onSaved -> onSaved() },
                    onDeleteScheduleEntry = {},
                    onSeedSampleSchedule = {},
                    onOpenSchedulePost = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("schedule_export_pdf_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("schedule_export_ics_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_add_schedule_top").assertDoesNotExist()
    }

    @Test
    fun scheduleScreen_enforcesAdminAddVisibilityByRole() {
        var activeProfile by mutableStateOf(facultyProfile)

        composeTestRule.setContent {
            AcademicPlatformTheme {
                ScheduleScreen(
                    profile = activeProfile,
                    departments = listOf(csDept),
                    majors = emptyList(),
                    schedulesState = UiState.Success(listOf(sampleEntry)),
                    postsState = UiState.Success(emptyList()),
                    selectedManagementDeptId = "dept_cs",
                    isBusy = false,
                    onSelectDepartment = {},
                    onSaveScheduleEntry = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, onSaved -> onSaved() },
                    onDeleteScheduleEntry = {},
                    onSeedSampleSchedule = {},
                    onOpenSchedulePost = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_add_schedule_top").assertDoesNotExist()
        composeTestRule.onNodeWithTag("schedule_export_pdf_button").assertExists()

        // Switch profile to department head and re-verify admin action
        activeProfile = headProfile
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("btn_add_schedule_top").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun regulationsScreen_showsOfflineBadgeOnlyForCachedDocument() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cachedReg = RegulationDocument(
            id = "reg_cached_1",
            title = "دليل الطالب المعتمد",
            description = "لائحة متاحة دون اتصال",
            documentCode = "REG-C1",
            scope = RegulationScope.UNIVERSITY,
            collegeId = "",
            departmentId = "",
            academicLevel = AcademicYear.ALL,
            versionLabel = "2026",
            fileName = "student_guide.pdf",
            fileSizeBytes = 1024L,
            pdfUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/student_guide.pdf?alt=media",
            articleHighlights = "",
            createdByUid = "head_1"
        )
        val uncachedReg = cachedReg.copy(
            id = "reg_remote_2",
            title = "لائحة الاختبارات",
            documentCode = "REG-R2",
            fileName = "exam_rules.pdf"
        )

        val cacheFile = OfflineCacheRegistry.regulationCacheFile(
            cacheRootDir = context.cacheDir,
            regulationId = cachedReg.id,
            fileName = cachedReg.fileName,
            documentCode = cachedReg.documentCode
        )
        try {
            cacheFile.parentFile?.mkdirs()
            cacheFile.writeText("PDF-DATA")

            composeTestRule.setContent {
                AcademicPlatformTheme {
                    RegulationsScreen(
                        profile = studentProfile,
                        departments = listOf(csDept),
                        regulationsState = UiState.Success(listOf(cachedReg, uncachedReg)),
                        postsState = UiState.Success(emptyList()),
                        isBusy = false,
                        onSaveRegulation = { _, _, _, _, _, _, _, _, _, _, _, _, _, onSaved -> onSaved() },
                        onDeleteRegulation = {},
                        onSeedSampleRegulations = {},
                        onOpenRegulationPost = {},
                        onShowMessage = {}
                    )
                }
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("regulations_lazy_list")
                .performScrollToNode(hasTestTag("regulation_card_reg_cached_1"))
            composeTestRule.waitUntil(timeoutMillis = 5_000L) {
                composeTestRule
                    .onAllNodes(
                        hasTestTag("offline_available_badge_reg_reg_cached_1"),
                        useUnmergedTree = true
                    )
                    .fetchSemanticsNodes()
                    .isNotEmpty()
            }
            composeTestRule.onNodeWithTag(
                "offline_available_badge_reg_reg_cached_1",
                useUnmergedTree = true
            ).assertIsDisplayed()
            composeTestRule.onNodeWithTag(
                "offline_available_badge_reg_reg_remote_2",
                useUnmergedTree = true
            ).assertDoesNotExist()
        } finally {
            cacheFile.delete()
        }
    }

    @Test
    fun profileScreen_inDarkTheme_allowsThemeSelectionAndSavedShortcuts() {
        var selectedTheme by mutableStateOf(ThemePreference.DARK)
        var openedSavedAnnouncements = false
        var openedSavedRegulations = false

        val college = College(
            id = "col_eng",
            nameAr = "كلية الهندسة وتقنية المعلومات",
            nameEn = "College of Engineering"
        )

        composeTestRule.setContent {
            AcademicPlatformTheme(themePreference = selectedTheme) {
                ProfileScreen(
                    profile = studentProfile,
                    email = "student@university.edu",
                    colleges = listOf(college),
                    departments = listOf(csDept),
                    majors = emptyList(),
                    themePreference = selectedTheme,
                    onSelectThemePreference = { selectedTheme = it },
                    savedAnnouncementsCount = 3,
                    savedRegulationsCount = 2,
                    onOpenSavedAnnouncements = { openedSavedAnnouncements = true },
                    onOpenSavedRegulations = { openedSavedRegulations = true },
                    onToggleNotifications = {},
                    onSignOut = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_saved_items_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_open_saved_announcements").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("profile_open_saved_regulations").performScrollTo().performClick()

        assertTrue(openedSavedAnnouncements)
        assertTrue(openedSavedRegulations)

        composeTestRule.onNodeWithTag("theme_preference_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("theme_mode_light").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemePreference.LIGHT, selectedTheme)

        composeTestRule.onNodeWithTag("theme_mode_system").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(ThemePreference.SYSTEM, selectedTheme)
    }

    @Test
    fun announcementFeedScreen_togglesBookmarkAndFiltersSavedItems() {
        val now = System.currentTimeMillis()
        val post1 = AcademicPost(
            id = "post_1",
            title = "إعلان موعد الاختبار النصفي",
            content = "تفاصيل الاختبار النصفي لمقرر هياكل البيانات.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.ALL,
            audienceKey = "dept:dept_cs",
            scope = AcademicPostScope.DEPARTMENT,
            announcementType = AnnouncementType.EXAM_NOTICE,
            createdByUid = "head_1",
            createdByName = "رئيس القسم",
            updatedByUid = "head_1",
            createdAtMillis = now,
            publishedAtMillis = now,
            updatedAtMillis = now
        )
        val post2 = post1.copy(
            id = "post_2",
            title = "ورشة عمل البرمجة التنافسية",
            content = "دعوة عامة لحضور ورشة العمل."
        )

        var bookmarkedIds by mutableStateOf(emptySet<String>())

        composeTestRule.setContent {
            AcademicPlatformTheme {
                AnnouncementFeedScreen(
                    profile = studentProfile,
                    departments = listOf(csDept),
                    majors = emptyList(),
                    announcementsState = UiState.Success(listOf(post1, post2)),
                    todayClassesCount = 2,
                    activeTasksCount = 1,
                    regulationsCount = 1,
                    unreadNotificationsCount = 0,
                    pendingStudentsCount = 0,
                    selectedManagementDeptId = "dept_cs",
                    isBusy = false,
                    onSelectDepartment = {},
                    onOpenAnnouncement = {},
                    onCreateAnnouncement = {},
                    onSeedSampleAnnouncements = {},
                    onNavigateTab = {},
                    bookmarkedIds = bookmarkedIds,
                    onToggleBookmark = { post ->
                        bookmarkedIds = if (post.id in bookmarkedIds) {
                            bookmarkedIds - post.id
                        } else {
                            bookmarkedIds + post.id
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("announcements_lazy_list")
            .performScrollToNode(hasTestTag("bookmark_announcement_post_1"))
        composeTestRule.onNodeWithTag("bookmark_announcement_post_1")
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(setOf("post_1"), bookmarkedIds)

        composeTestRule.onNodeWithTag("announcements_lazy_list")
            .performScrollToNode(hasTestTag("ann_filter_saved"))
        composeTestRule.onNodeWithTag("ann_filter_saved")
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("announcements_lazy_list")
            .performScrollToNode(hasTestTag("bookmark_announcement_post_1"))
        composeTestRule.onNodeWithText("إعلان موعد الاختبار النصفي").assertExists()
        composeTestRule.onNodeWithText("ورشة عمل البرمجة التنافسية").assertDoesNotExist()
    }

    @Test
    fun regulationsScreen_togglesBookmarkAndFiltersSavedItems() {
        val reg1 = RegulationDocument(
            id = "reg_1",
            title = "لائحة الدراسة والاختبارات",
            description = "ضوابط الحضور والاختبارات الفصلية",
            documentCode = "REG-01",
            scope = RegulationScope.UNIVERSITY,
            collegeId = "",
            departmentId = "",
            academicLevel = AcademicYear.ALL,
            versionLabel = "2026",
            fileName = "study_rules.pdf",
            fileSizeBytes = 2048L,
            pdfUrl = "https://example.com/study_rules.pdf",
            articleHighlights = "",
            createdByUid = "head_1"
        )
        val reg2 = reg1.copy(
            id = "reg_2",
            title = "دليل مشاريع التخرج",
            documentCode = "REG-02",
            fileName = "grad_guide.pdf"
        )

        var bookmarkedIds by mutableStateOf(emptySet<String>())

        composeTestRule.setContent {
            AcademicPlatformTheme(themePreference = ThemePreference.DARK) {
                RegulationsScreen(
                    profile = studentProfile,
                    departments = listOf(csDept),
                    regulationsState = UiState.Success(listOf(reg1, reg2)),
                    postsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSaveRegulation = { _, _, _, _, _, _, _, _, _, _, _, _, _, onSaved -> onSaved() },
                    onDeleteRegulation = {},
                    onSeedSampleRegulations = {},
                    onOpenRegulationPost = {},
                    onShowMessage = {},
                    bookmarkedIds = bookmarkedIds,
                    onToggleBookmark = { reg ->
                        bookmarkedIds = if (reg.id in bookmarkedIds) {
                            bookmarkedIds - reg.id
                        } else {
                            bookmarkedIds + reg.id
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("regulations_lazy_list")
            .performScrollToNode(hasTestTag("bookmark_regulation_reg_1"))
        composeTestRule.onNodeWithTag("bookmark_regulation_reg_1")
            .performClick()
        composeTestRule.waitForIdle()
        assertEquals(setOf("reg_1"), bookmarkedIds)

        composeTestRule.onNodeWithTag("regulations_lazy_list")
            .performScrollToNode(hasTestTag("reg_filter_saved"))
        composeTestRule.onNodeWithTag("reg_filter_saved")
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("regulations_lazy_list")
            .performScrollToNode(hasTestTag("bookmark_regulation_reg_1"))
        composeTestRule.onNodeWithText("لائحة الدراسة والاختبارات").assertExists()
        composeTestRule.onNodeWithText("دليل مشاريع التخرج").assertDoesNotExist()
    }
}
