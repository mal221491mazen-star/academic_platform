package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.RegulationScope
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.model.WeekdayArabic
import com.example.core.mvc.UiState
import com.example.core.storage.OfflineCacheRegistry
import com.example.core.ui.OfflineAvailableBadge
import com.example.core.ui.theme.AcademicPlatformTheme
import com.example.features.regulations.model.RegulationDocument
import com.example.features.regulations.view.RegulationsScreen
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.schedule.model.SessionType
import com.example.features.schedule.view.ScheduleScreen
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
        composeTestRule.setContent {
            AcademicPlatformTheme {
                ScheduleScreen(
                    profile = facultyProfile,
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

        // Re-verify department head sees the admin action
        composeTestRule.setContent {
            AcademicPlatformTheme {
                ScheduleScreen(
                    profile = headProfile,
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

            composeTestRule.onNodeWithTag("offline_available_badge_reg_reg_cached_1")
                .performScrollTo()
                .assertIsDisplayed()
            composeTestRule.onNodeWithTag("offline_available_badge_reg_reg_remote_2")
                .assertDoesNotExist()
        } finally {
            cacheFile.delete()
        }
    }
}
