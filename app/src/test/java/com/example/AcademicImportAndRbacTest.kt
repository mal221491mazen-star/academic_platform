package com.example

import com.example.domain.importer.ImportSecurityHasher
import com.example.domain.importer.ScheduleImportAnalyzer
import com.example.domain.importer.ScheduleImportRowStatus
import com.example.domain.importer.SpreadsheetParser
import com.example.domain.importer.StudentImportRowStatus
import com.example.domain.importer.StudentRosterImportAnalyzer
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicPostScope
import com.example.domain.model.AcademicTask
import com.example.domain.model.AcademicTaskType
import com.example.domain.model.AcademicYear
import com.example.domain.model.AnnouncementType
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.NotificationDispatchLog
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.example.domain.model.RegulationDocument
import com.example.domain.model.RegulationScope
import com.example.domain.model.SessionType
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.StudyGroup
import com.example.domain.model.TargetedNotification
import com.example.domain.model.TaskPriority
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.domain.model.WeekdayArabic
import com.example.domain.repository.AuditLogRepository
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.PostRepository
import com.example.domain.repository.RegulationRepository
import com.example.domain.repository.ScheduleRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserProfileRepository
import com.example.domain.repository.AuthUserSession
import com.example.domain.repository.BatchCommitOutcome
import com.example.domain.storage.StoragePathResolver
import com.example.domain.usecase.AssignDepartmentRoleUseCase
import com.example.domain.usecase.CommitScheduleImportWithNotificationUseCase
import com.example.domain.usecase.DeleteAcademicTaskUseCase
import com.example.domain.usecase.DeleteCourseScheduleUseCase
import com.example.domain.usecase.DeleteRegulationUseCase
import com.example.domain.usecase.GovernanceReportExporter
import com.example.domain.usecase.RecordRegulationOpenedUseCase
import com.example.domain.usecase.ReviewStudentEnrollmentUseCase
import com.example.domain.usecase.SaveAcademicPostUseCase
import com.example.domain.usecase.SaveAcademicTaskUseCase
import com.example.domain.usecase.SaveRegulationUseCase
import com.example.domain.usecase.ToggleAnnouncementPinUseCase
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AcademicImportAndRbacTest {

    private val csDept = Department(
        id = "dept_cs",
        collegeId = "col_eng",
        nameAr = "علوم الحاسوب",
        nameEn = "Computer Science",
        code = "CS"
    )
    private val isDept = Department(
        id = "dept_is",
        collegeId = "col_eng",
        nameAr = "نظم المعلومات",
        nameEn = "Information Systems",
        code = "IS"
    )
    private val aiMajor = Major(
        id = "major_ai",
        collegeId = "col_eng",
        departmentId = "dept_cs",
        nameAr = "الذكاء الاصطناعي",
        nameEn = "Artificial Intelligence"
    )
    private val groupA = StudyGroup(
        id = "grp_cs_a",
        collegeId = "col_eng",
        departmentId = "dept_cs",
        majorId = "major_ai",
        nameAr = "مجموعة A",
        code = "A"
    )
    private val groupB = StudyGroup(
        id = "grp_cs_b",
        collegeId = "col_eng",
        departmentId = "dept_cs",
        majorId = "major_ai",
        nameAr = "مجموعة B",
        code = "B"
    )

    private val csHead = UserProfile(
        uid = "head_cs",
        displayName = "د. خالد",
        studentNumber = "",
        role = UserRole.DEPARTMENT_HEAD,
        verificationStatus = VerificationStatus.APPROVED,
        collegeId = "col_eng",
        departmentId = "dept_cs",
        majorId = "major_ai",
        academicYear = AcademicYear.ALL,
        assignedDepartmentIds = listOf("dept_cs")
    )

    private val readOnlyDean = UserProfile(
        uid = "dean_ro",
        displayName = "د. عميد",
        studentNumber = "",
        role = UserRole.DEAN,
        verificationStatus = VerificationStatus.APPROVED,
        collegeId = "col_eng",
        departmentId = "dept_cs",
        majorId = "",
        academicYear = AcademicYear.ALL,
        assignedDepartmentIds = listOf("dept_cs", "dept_is"),
        canManageDepartmentHeads = false
    )

    private val delegatedDean = readOnlyDean.copy(
        uid = "dean_del",
        canManageDepartmentHeads = true
    )

    @Test
    fun `spreadsheet parser parses UTF8 BOM CSV with Arabic headers and quoted values`() {
        val csv = "\uFEFFالرقم الجامعي,اسم الطالب,القسم,التخصص,المجموعة,السنة الدراسية,البريد الجامعي\n" +
            "20250001,\"أحمد، محمد علي\",CS,الذكاء الاصطناعي,A,الثانية,ahmed@univ.edu\n"

        val parsed = SpreadsheetParser.parse("students.csv", csv.toByteArray(Charsets.UTF_8)).getOrThrow()

        assertEquals("CSV", parsed.formatLabel)
        assertEquals(7, parsed.headers.size)
        assertEquals(1, parsed.rows.size)
        assertEquals(2, parsed.rows[0].rowNumber)
        assertEquals("أحمد، محمد علي", parsed.rows[0].cells[1])
    }

    @Test
    fun `spreadsheet parser parses valid minimal XLSX workbook with sharedStrings numeric ids and fractional time`() {
        val xlsxBytes = buildMinimalXlsx(
            sharedStrings = listOf(
                "رمز المقرر",
                "اسم المقرر",
                "القسم",
                "التخصص",
                "المجموعة",
                "السنة الدراسية",
                "اليوم",
                "وقت البداية",
                "وقت النهاية",
                "القاعة",
                "نوع الجلسة",
                "CS101",
                "مقدمة في البرمجة",
                "CS",
                "مشترك",
                "A",
                "الأولى",
                "الأحد",
                "قاعة 101",
                "محاضرة"
            ),
            rowsXml = """
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c>
                  <c r="B1" t="s"><v>1</v></c>
                  <c r="C1" t="s"><v>2</v></c>
                  <c r="D1" t="s"><v>3</v></c>
                  <c r="E1" t="s"><v>4</v></c>
                  <c r="F1" t="s"><v>5</v></c>
                  <c r="G1" t="s"><v>6</v></c>
                  <c r="H1" t="s"><v>7</v></c>
                  <c r="I1" t="s"><v>8</v></c>
                  <c r="J1" t="s"><v>9</v></c>
                  <c r="K1" t="s"><v>10</v></c>
                </row>
                <row r="2">
                  <c r="A2" t="s"><v>11</v></c>
                  <c r="B2" t="s"><v>12</v></c>
                  <c r="C2" t="s"><v>13</v></c>
                  <c r="D2" t="s"><v>14</v></c>
                  <c r="E2" t="s"><v>15</v></c>
                  <c r="F2" t="s"><v>16</v></c>
                  <c r="G2" t="s"><v>17</v></c>
                  <c r="H2"><v>0.3541666667</v></c>
                  <c r="I2"><v>0.4166666667</v></c>
                  <c r="J2" t="s"><v>18</v></c>
                  <c r="K2" t="s"><v>19</v></c>
                </row>
            """.trimIndent()
        )

        val parsed = SpreadsheetParser.parse("schedule.xlsx", xlsxBytes).getOrThrow()

        assertEquals("XLSX", parsed.formatLabel)
        assertEquals(1, parsed.rows.size)
        assertEquals("CS101", parsed.rows[0].cells[0])
        assertEquals("08:30", parsed.rows[0].cells[7])
        assertEquals("10:00", parsed.rows[0].cells[8])
    }

    @Test
    fun `students_3 xlsx sample parses and passes student roster analysis with zero errors`() {
        val sampleFile = listOf(
            java.io.File("students_3.xlsx"),
            java.io.File("../students_3.xlsx")
        ).firstOrNull { it.exists() } ?: return

        val parsed = SpreadsheetParser.parse(sampleFile.name, sampleFile.readBytes()).getOrThrow()
        assertEquals("XLSX", parsed.formatLabel)
        assertEquals(3, parsed.rows.size)

        val analysis = StudentRosterImportAnalyzer.analyze(
            spreadsheet = parsed,
            actor = csHead,
            authorizedDepartmentId = "dept_cs",
            departments = com.example.data.repository.DefaultAcademicCatalog.departments,
            majors = com.example.data.repository.DefaultAcademicCatalog.majors,
            groups = com.example.data.repository.DefaultAcademicCatalog.studyGroups,
            existingRoster = emptyList()
        )

        assertTrue(analysis.missingRequiredColumns.isEmpty())
        assertEquals(3, analysis.newCount)
        assertEquals(0, analysis.errorCount)
    }

    @Test
    fun `schedule_is_it_7_courses xlsx sample parses and passes schedule analysis with zero errors and zero conflicts`() {
        val sampleFile = listOf(
            java.io.File("schedule_is_it_7_courses.xlsx"),
            java.io.File("../schedule_is_it_7_courses.xlsx")
        ).firstOrNull { it.exists() } ?: return

        val parsed = SpreadsheetParser.parse(sampleFile.name, sampleFile.readBytes()).getOrThrow()
        assertEquals("XLSX", parsed.formatLabel)
        assertEquals(7, parsed.rows.size)

        val isHead = csHead.copy(uid = "head_is", departmentId = "dept_is", assignedDepartmentIds = listOf("dept_is"))
        val itMajor = Major(
            id = "major_it",
            collegeId = "col_eng",
            departmentId = "dept_is",
            nameAr = "تقنية المعلومات",
            nameEn = "Information Technology"
        )
        val analysis = ScheduleImportAnalyzer.analyze(
            spreadsheet = parsed,
            actor = isHead,
            authorizedDepartmentId = "dept_is",
            departments = com.example.data.repository.DefaultAcademicCatalog.departments,
            majors = com.example.data.repository.DefaultAcademicCatalog.majors + itMajor,
            groups = com.example.data.repository.DefaultAcademicCatalog.studyGroups,
            existingSchedules = emptyList()
        )

        assertTrue(analysis.missingRequiredColumns.isEmpty())
        assertEquals(7, analysis.newCount)
        assertEquals(0, analysis.errorCount)
        assertEquals(0, analysis.conflictCount)
    }

    @Test
    fun `spreadsheet parser rejects legacy xls OLE binary and oversized files`() {
        val oleBytes = byteArrayOf(0xD0.toByte(), 0xCF.toByte(), 0x11.toByte(), 0xE0.toByte(), 0, 0, 0, 0)
        assertTrue(SpreadsheetParser.parse("old.xls", oleBytes).isFailure)
        assertTrue(SpreadsheetParser.parse("renamed.xlsx", oleBytes).isFailure)

        val huge = ByteArray(SpreadsheetParser.MAX_FILE_SIZE_BYTES + 16) { 'a'.code.toByte() }
        assertTrue(SpreadsheetParser.parse("huge.csv", huge).isFailure)
    }

    @Test
    fun `student roster analyzer detects cross-dept duplicates errors diffs and bound conflicts`() {
        val csv = """
            الرقم الجامعي,اسم الطالب,القسم,التخصص,المجموعة,السنة الدراسية,البريد الجامعي,رمز التفعيل
            20250001,سلمى أحمد,CS,الذكاء الاصطناعي,A,2,salma@univ.edu,ACT111
            20250002,خالد علي,CS,الذكاء الاصطناعي,B,2,khalid@univ.edu,
            20250003,طالب غير مصرح,IS,الذكاء الاصطناعي,A,2,,
            20250001,مكرر داخل الملف,CS,الذكاء الاصطناعي,A,2,,
            ,بدون رقم,CS,الذكاء الاصطناعي,Z,9,,
        """.trimIndent()

        val parsed = SpreadsheetParser.parse("roster.csv", csv.toByteArray()).getOrThrow()
        val existing = listOf(
            StudentRosterEntry(
                studentNumber = "20250002",
                fullName = "خالد علي",
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "major_ai",
                groupId = "grp_cs_a", // changed from A -> B in CSV
                academicYear = AcademicYear.YEAR_2,
                universityEmail = "khalid@univ.edu",
                boundUid = "uid_khalid_bound"
            )
        )

        val analysis = StudentRosterImportAnalyzer.analyze(
            spreadsheet = parsed,
            actor = csHead,
            authorizedDepartmentId = "dept_cs",
            departments = listOf(csDept, isDept),
            majors = listOf(aiMajor),
            groups = listOf(groupA, groupB),
            existingRoster = existing
        )

        assertEquals(5, analysis.totalRows)
        assertEquals(StudentImportRowStatus.NEW, analysis.rows[0].status)
        assertEquals(
            ImportSecurityHasher.buildActivationTicketKey("20250001", "ACT111"),
            analysis.rows[0].resolvedEntry?.activationCodeSha256
        )
        assertEquals(StudentImportRowStatus.CONFLICT_BOUND, analysis.rows[1].status)
        assertEquals(StudentImportRowStatus.ERROR, analysis.rows[2].status)
        assertEquals(StudentImportRowStatus.DUPLICATE_IN_FILE, analysis.rows[3].status)
        assertEquals(StudentImportRowStatus.ERROR, analysis.rows[4].status)
        assertEquals(1, analysis.validApplicableCount)
    }

    @Test
    fun `schedule analyzer validates end after start optional instructor and detects room and group conflicts`() {
        val csv = """
            رمز المقرر,اسم المقرر,القسم,التخصص,المجموعة,السنة الدراسية,اليوم,وقت البداية,وقت النهاية,اسم المدرس,القاعة,نوع الجلسة
            CS201,هياكل البيانات,CS,الذكاء الاصطناعي,A,2,الأحد,08:30,10:00,,قاعة 101,محاضرة
            CS202,خوارزميات,CS,الذكاء الاصطناعي,A,2,الأحد,09:30,11:00,د. طارق,قاعة 101,محاضرة
            CS203,مقرر بوقت معكوس,CS,مشترك,مشترك,1,الإثنين,12:00,10:00,د. سارة,قاعة 102,تطبيق
        """.trimIndent()

        val parsed = SpreadsheetParser.parse("sched.csv", csv.toByteArray()).getOrThrow()
        val existingSchedules = listOf(
            CourseScheduleEntry(
                id = "ex_1",
                collegeId = "col_eng",
                departmentId = "dept_cs",
                majorId = "major_ai",
                groupId = "grp_cs_b",
                academicYear = AcademicYear.YEAR_2,
                dayOfWeek = WeekdayArabic.SUNDAY,
                startTime = "08:00",
                endTime = "09:00",
                courseCode = "CS199",
                courseName = "مقرر سابق",
                instructorName = "",
                room = "قاعة 200",
                sessionType = SessionType.LECTURE
            )
        )

        val analysis = ScheduleImportAnalyzer.analyze(
            spreadsheet = parsed,
            actor = csHead,
            authorizedDepartmentId = "dept_cs",
            departments = listOf(csDept, isDept),
            majors = listOf(aiMajor),
            groups = listOf(groupA, groupB),
            existingSchedules = existingSchedules
        )

        assertEquals(3, analysis.totalRows)
        // CS201 & CS202 overlap in both Room (قاعة 101) AND Group A Year 2 on Sunday
        assertEquals(ScheduleImportRowStatus.CONFLICT, analysis.rows[0].status)
        assertEquals(ScheduleImportRowStatus.CONFLICT, analysis.rows[1].status)
        assertTrue(analysis.rows[0].conflicts.any { it.typeLabel == "تعارض قاعة" })
        assertTrue(analysis.rows[0].conflicts.any { it.typeLabel == "تعارض مجموعة" })
        assertEquals(ScheduleImportRowStatus.ERROR, analysis.rows[2].status)
    }

    @Test
    fun `rbac helpers enforce dean read-only vs delegated head management and 9-key group audience`() {
        assertTrue(readOnlyDean.canViewDepartment("dept_cs"))
        assertTrue(readOnlyDean.canViewDepartment("dept_is"))
        assertFalse(readOnlyDean.canManageDepartment("dept_cs"))
        assertFalse(readOnlyDean.canManageDepartmentHeadsIn("dept_cs"))

        assertTrue(delegatedDean.canManageDepartmentHeadsIn("dept_cs"))
        assertFalse(delegatedDean.canManageDepartmentHeadsIn("dept_arch"))
        assertFalse(delegatedDean.canManageDepartment("dept_cs"))

        val boundStudent = UserProfile(
            uid = "stu_1",
            displayName = "طالب",
            studentNumber = "20260010",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            rosterBound = true
        )
        assertTrue(boundStudent.isIdentityLockedForStudentEdit())
        val keys = boundStudent.studentAudienceKeys()
        assertEquals(9, keys.size)
        assertTrue("UNIVERSITY" in keys)
        assertTrue("dept:dept_cs|major:major_ai|group:grp_cs_a|year:YEAR_2" in keys)

        val count = CommitScheduleImportWithNotificationUseCase.estimateTargetAudienceCount(
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            approvedUsers = listOf(boundStudent),
            roster = emptyList()
        )
        assertEquals(1, count)
    }

    @Test
    fun `save academic post and toggle announcement pin enforce department RBAC, metadata, notifications, and audit logs`() = runBlocking {
        val fakePostRepo = FakePostRepository()
        val fakeNotifRepo = FakeNotificationRepository()
        val fakeAuditRepo = FakeAuditLogRepository()
        val saveUseCase = SaveAcademicPostUseCase(fakePostRepo, fakeNotifRepo, fakeAuditRepo)
        val pinUseCase = ToggleAnnouncementPinUseCase(fakePostRepo, fakeAuditRepo)

        // Authorized CS head publishes a pinned URGENT announcement
        val saveRes = saveUseCase(
            actor = csHead,
            existingPostId = null,
            title = "تنبيه عاجل حول الامتحان النصفي",
            content = "تُعقد امتحانات منتصف الفصل في الموعد المحدد بقاعة المؤتمرات.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = true,
            pinned = true,
            announcementType = AnnouncementType.URGENT
        )
        assertTrue(saveRes.isSuccess)
        val savedId = saveRes.getOrThrow()
        val savedPost = fakePostRepo.posts.getValue(savedId)
        assertTrue(savedPost.pinned)
        assertEquals(AnnouncementType.URGENT, savedPost.announcementType)
        assertEquals("dept:dept_cs|major:major_ai|group:grp_cs_a|year:YEAR_2", savedPost.audienceKey)
        assertEquals(1, fakeNotifRepo.created.size)
        assertEquals(1, fakeAuditRepo.actions.size)
        assertEquals("POST_CREATED_PUBLISHED", fakeAuditRepo.actions[0])

        // CS head cannot post into IS department
        val crossDeptRes = saveUseCase(
            actor = csHead,
            existingPostId = null,
            title = "إعلان غير مصرح",
            content = "محاولة النشر في قسم آخر غير مصرح.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_is",
            majorId = "",
            groupId = "",
            academicYear = AcademicYear.ALL,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = false,
            pinned = true,
            announcementType = AnnouncementType.GENERAL_NEWS
        )
        assertTrue(crossDeptRes.isFailure)
        assertTrue(crossDeptRes.exceptionOrNull() is IllegalAccessException)

        // Authorized CS head unpins announcement and records POST_UNPINNED audit entry
        val unpinRes = pinUseCase(csHead, savedPost, pinned = false)
        assertTrue(unpinRes.isSuccess)
        assertFalse(fakePostRepo.posts.getValue(savedId).pinned)
        assertEquals("POST_UNPINNED", fakeAuditRepo.actions.last())

        // Student or read-only Dean cannot toggle pin
        val studentActor = UserProfile(
            uid = "stu_cs",
            displayName = "طالب",
            studentNumber = "20250099",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2
        )
        assertTrue(pinUseCase(studentActor, savedPost, true).isFailure)
        assertTrue(pinUseCase(readOnlyDean, savedPost, true).isFailure)
    }

    @Test
    fun `save academic task creates targeted TASK notification when notifyAudience is true and skips when false`() = runBlocking {
        val fakeTaskRepo = FakeTaskRepository()
        val fakeNotifRepo = FakeNotificationRepository()
        val fakeAuditRepo = FakeAuditLogRepository()
        val saveTaskUseCase = SaveAcademicTaskUseCase(fakeTaskRepo, fakeAuditRepo, fakeNotifRepo)

        val notifyRes = saveTaskUseCase(
            actor = csHead,
            existingId = null,
            title = "مشروع تصميم الخوارزميات",
            description = "تسليم التقرير النهائي مع الكود المصدري عبر المنصة.",
            courseCode = "CS301",
            courseName = "تصميم الخوارزميات",
            taskType = AcademicTaskType.PROJECT,
            priority = TaskPriority.HIGH,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = 1_800_000_000_000L,
            points = 20,
            instructorName = "د. خالد",
            submissionMethod = "المنصة",
            notifyAudience = true
        )
        assertTrue(notifyRes.isSuccess)
        val taskId = notifyRes.getOrThrow()
        assertEquals(1, fakeNotifRepo.created.size)
        val notif = fakeNotifRepo.created.first()
        assertEquals(taskId, notif.postId)
        assertEquals(PostCategory.TASK, notif.category)
        assertEquals("dept_cs", notif.departmentId)
        assertEquals("grp_cs_a", notif.groupId)
        assertEquals("dept:dept_cs|major:major_ai|group:grp_cs_a|year:YEAR_2", notif.audienceKey)

        val silentRes = saveTaskUseCase(
            actor = csHead,
            existingId = taskId,
            title = "مشروع تصميم الخوارزميات (محدث)",
            description = "تحديث وصف المهمة دون إرسال إشعار إضافي.",
            courseCode = "CS301",
            courseName = "تصميم الخوارزميات",
            taskType = AcademicTaskType.PROJECT,
            priority = TaskPriority.MEDIUM,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = 1_800_000_000_000L,
            points = 20,
            instructorName = "د. خالد",
            submissionMethod = "المنصة",
            notifyAudience = false
        )
        assertTrue(silentRes.isSuccess)
        assertEquals(1, fakeNotifRepo.created.size)
    }

    @Test
    fun `faculty member RBAC restricts course content to assigned departments and course codes and denies admin schedule regulation and student actions`() = runBlocking {
        val fakePostRepo = FakePostRepository()
        val fakeTaskRepo = FakeTaskRepository()
        val fakeNotifRepo = FakeNotificationRepository()
        val fakeAuditRepo = FakeAuditLogRepository()
        val savePostUseCase = SaveAcademicPostUseCase(fakePostRepo, fakeNotifRepo, fakeAuditRepo)
        val saveTaskUseCase = SaveAcademicTaskUseCase(fakeTaskRepo, fakeAuditRepo, fakeNotifRepo)

        val facultyCs = UserProfile(
            uid = "fac_cs_1",
            displayName = "أ. سالم",
            studentNumber = "",
            role = UserRole.FACULTY_MEMBER,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.ALL,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("CS201")
        )

        assertTrue(facultyCs.canViewDepartment("dept_cs"))
        assertFalse(facultyCs.canViewDepartment("dept_is"))
        assertTrue(facultyCs.canManageCourse("dept_cs", "cs201"))
        assertFalse(facultyCs.canManageCourse("dept_cs", "CS999"))
        assertFalse(facultyCs.canManageDepartment("dept_cs"))
        assertFalse(facultyCs.canApproveStudentsIn("dept_cs"))

        // Allowed: ANNOUNCEMENT for assigned (dept_cs, CS201)
        val allowedPost = savePostUseCase(
            actor = facultyCs,
            existingPostId = null,
            title = "تنبيه محاضرة هياكل البيانات",
            content = "تُقام المحاضرة في المختبر 2 غدًا.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = null,
            courseName = "هياكل البيانات",
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = true,
            courseCode = "CS201",
            isSharedCourse = true
        )
        assertTrue(allowedPost.isSuccess)
        val savedFacultyPost = fakePostRepo.posts.getValue(allowedPost.getOrThrow())
        assertTrue(savedFacultyPost.isSharedCourse)
        assertEquals("dept:dept_cs|year:YEAR_2", savedFacultyPost.audienceKey)

        // Denied: unassigned course code CS999 or disallowed category SCHEDULE
        val wrongCoursePost = savePostUseCase(
            actor = facultyCs,
            existingPostId = null,
            title = "تنبيه لمقرر غير مسند",
            content = "يجب رفض هذا الطلب.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = null,
            courseName = "مقرر آخر",
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = false,
            courseCode = "CS999"
        )
        assertTrue(wrongCoursePost.isFailure)

        val scheduleCategoryPost = savePostUseCase(
            actor = facultyCs,
            existingPostId = null,
            title = "منشور جدول غير مصرح",
            content = "عضو التدريس لا ينشر الجداول.",
            category = PostCategory.SCHEDULE,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = null,
            courseName = "هياكل البيانات",
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = false,
            courseCode = "CS201"
        )
        assertTrue(scheduleCategoryPost.isFailure)

        // Task creation allowed for CS201, denied for CS999
        val allowedTask = saveTaskUseCase(
            actor = facultyCs,
            existingId = null,
            title = "واجب الأشجار المتوازنة",
            description = "حل المسائل البرمجية الثلاث.",
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            taskType = AcademicTaskType.ASSIGNMENT,
            priority = TaskPriority.HIGH,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = 1_800_000_000_000L,
            points = 10,
            instructorName = "أ. سالم",
            submissionMethod = "المنصة",
            notifyAudience = true
        )
        assertTrue(allowedTask.isSuccess)
    }

    @Test
    fun `granular time-bounded dean delegations honor independent flags and expiry while role revocation resets to STUDENT`() = runBlocking {
        val now = System.currentTimeMillis()
        val future = now + 3_600_000L
        val past = now - 60_000L

        val studentApproverDean = readOnlyDean.copy(
            uid = "dean_stu",
            canApproveStudents = true,
            canManageContentAndSchedules = false,
            canManageDepartmentHeads = false,
            delegationExpiresAtMillis = future
        )
        assertTrue(studentApproverDean.canApproveStudentsIn("dept_cs", now))
        assertFalse(studentApproverDean.canManageDepartmentContentIn("dept_cs", now))
        assertFalse(studentApproverDean.canManageDepartmentHeadsIn("dept_cs", now))

        val expiredDean = studentApproverDean.copy(
            canManageDepartmentHeads = true,
            canManageContentAndSchedules = true,
            delegationExpiresAtMillis = past
        )
        assertTrue(expiredDean.hasExpiredDelegation(now))
        assertFalse(expiredDean.canApproveStudentsIn("dept_cs", now))
        assertFalse(expiredDean.canManageDepartmentContentIn("dept_cs", now))
        assertFalse(expiredDean.canManageDepartmentHeadsIn("dept_cs", now))

        val fakeUserRepo = FakeUserProfileRepository()
        val fakeAuditRepo = FakeAuditLogRepository()
        val assignRoleUseCase = AssignDepartmentRoleUseCase(fakeUserRepo, fakeAuditRepo)

        // DeptHead promotes student in dept_cs -> FACULTY_MEMBER, then revokes -> STUDENT
        val targetStudent = UserProfile(
            uid = "u_stu_promo",
            displayName = "د. طارق",
            studentNumber = "20230011",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_4
        )
        val promoteFacultyRes = assignRoleUseCase(
            actor = csHead,
            targetUser = targetStudent,
            newRole = UserRole.FACULTY_MEMBER,
            newStatus = VerificationStatus.APPROVED,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("cs201", "CS301")
        )
        assertTrue(promoteFacultyRes.isSuccess)
        assertEquals(listOf("CS201", "CS301"), fakeUserRepo.lastAssignedCourses)

        val facultyTarget = targetStudent.copy(
            role = UserRole.FACULTY_MEMBER,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("CS201", "CS301")
        )
        val revokeRes = assignRoleUseCase(
            actor = csHead,
            targetUser = facultyTarget,
            newRole = UserRole.STUDENT,
            newStatus = VerificationStatus.APPROVED,
            assignedDepartmentIds = emptyList()
        )
        assertTrue(revokeRes.isSuccess)
        assertEquals(UserRole.STUDENT, fakeUserRepo.lastAssignedRole)
        assertTrue(fakeUserRepo.lastAssignedDepts.isEmpty())
        assertTrue(fakeUserRepo.lastAssignedCourses.isEmpty())
        assertEquals("ROLE_REVOKED_TO_STUDENT", fakeAuditRepo.actions.last())
    }

    @Test
    fun `review student enrollment enforces mandatory reason on rejection and suspension and clears it on approval`() = runBlocking {
        val fakeUserRepo = FakeUserProfileRepository()
        val fakeAuditRepo = FakeAuditLogRepository()
        val reviewUseCase = ReviewStudentEnrollmentUseCase(fakeUserRepo, fakeAuditRepo)
        val pendingStudent = UserProfile(
            uid = "stu_pending_1",
            displayName = "منى سالم",
            studentNumber = "20260088",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.PENDING,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_1
        )

        val shortReject = reviewUseCase(csHead, pendingStudent, VerificationStatus.REJECTED, reason = "خطأ")
        assertTrue(shortReject.isFailure)

        val validReject = reviewUseCase(
            actor = csHead,
            student = pendingStudent,
            newStatus = VerificationStatus.REJECTED,
            reason = "الرقم الجامعي غير موجود في سجل القسم."
        )
        assertTrue(validReject.isSuccess)
        assertEquals(VerificationStatus.REJECTED, fakeUserRepo.lastVerificationStatus)
        assertEquals("الرقم الجامعي غير موجود في سجل القسم.", fakeUserRepo.lastStatusReason)

        val validApprove = reviewUseCase(
            actor = csHead,
            student = pendingStudent.copy(verificationStatus = VerificationStatus.REJECTED, statusReason = "سبب قديم"),
            newStatus = VerificationStatus.APPROVED,
            reason = "سبب لا يجب بقاؤه"
        )
        assertTrue(validApprove.isSuccess)
        assertEquals(VerificationStatus.APPROVED, fakeUserRepo.lastVerificationStatus)
        assertEquals("", fakeUserRepo.lastStatusReason)
    }

    @Test
    fun `university announcements are admin-only include 9th UNIVERSITY audience key and estimate audience counts`() = runBlocking {
        val fakePostRepo = FakePostRepository()
        val fakeNotifRepo = FakeNotificationRepository()
        val fakeAuditRepo = FakeAuditLogRepository()
        val savePostUseCase = SaveAcademicPostUseCase(fakePostRepo, fakeNotifRepo, fakeAuditRepo)

        // Dept Head cannot publish UNIVERSITY scope announcement
        val deniedUniv = savePostUseCase(
            actor = csHead,
            existingPostId = null,
            title = "تعميم جامعي غير مصرح",
            content = "رئيس القسم لا ينشر تعميمات جامعية.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "",
            departmentId = "",
            majorId = "",
            groupId = "",
            academicYear = AcademicYear.ALL,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = true,
            scope = AcademicPostScope.UNIVERSITY
        )
        assertTrue(deniedUniv.isFailure)

        val sysAdmin = csHead.copy(uid = "admin_1", role = UserRole.SYSTEM_ADMIN, assignedDepartmentIds = listOf("dept_cs", "dept_is"))
        val allowedUniv = savePostUseCase(
            actor = sysAdmin,
            existingPostId = null,
            title = "التقويم الجامعي الموحد",
            content = "بدء التسجيل المبكر في جميع الكليات يوم الأحد.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = true,
            pinned = true,
            announcementType = AnnouncementType.URGENT,
            scope = AcademicPostScope.UNIVERSITY
        )
        assertTrue(allowedUniv.isSuccess)
        val saved = fakePostRepo.posts.getValue(allowedUniv.getOrThrow())
        assertEquals(AcademicPost.UNIVERSITY_AUDIENCE_KEY, saved.audienceKey)
        assertEquals("", saved.departmentId)

        val student = UserProfile(
            uid = "stu_u",
            displayName = "طالب",
            studentNumber = "20260001",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2
        )
        val keys = student.studentAudienceKeys()
        assertEquals(9, keys.size)
        assertTrue("UNIVERSITY" in keys)

        val otherStudent = student.copy(uid = "stu_is", departmentId = "dept_is", majorId = "major_bis", groupId = "")
        val univCount = CommitScheduleImportWithNotificationUseCase.estimateTargetAudienceCount(
            departmentId = "",
            majorId = "",
            groupId = "",
            academicYear = AcademicYear.ALL,
            approvedUsers = listOf(student, otherStudent, csHead),
            roster = emptyList(),
            scope = AcademicPostScope.UNIVERSITY
        )
        assertEquals(2, univCount)
    }

    @Test
    fun `soft archive operations and regulation opened audit logging work per role`() = runBlocking {
        val fakeAuditRepo = FakeAuditLogRepository()
        val fakeScheduleRepo = FakeScheduleRepository()
        val fakeRegulationRepo = FakeRegulationRepository()
        val fakeTaskRepo = FakeTaskRepository()

        val deleteSchedule = DeleteCourseScheduleUseCase(fakeScheduleRepo, fakeAuditRepo)
        val deleteRegulation = DeleteRegulationUseCase(fakeRegulationRepo, fakeAuditRepo)
        val deleteTask = DeleteAcademicTaskUseCase(fakeTaskRepo, fakeAuditRepo)
        val recordOpened = RecordRegulationOpenedUseCase(fakeAuditRepo)

        val sampleSchedule = CourseScheduleEntry(
            id = "sched_1",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.SUNDAY,
            startTime = "08:00",
            endTime = "09:30",
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            instructorName = "أ. سالم",
            room = "101",
            sessionType = SessionType.LECTURE
        )
        assertTrue(deleteSchedule(csHead, sampleSchedule).isSuccess)
        assertEquals("SCHEDULE_ARCHIVED", fakeAuditRepo.actions.last())

        val univReg = RegulationDocument(
            id = "reg_u",
            title = "اللائحة الموحدة",
            description = "وصف اللائحة الجامعية.",
            documentCode = "REG-U1",
            scope = RegulationScope.UNIVERSITY,
            collegeId = "col_eng",
            departmentId = "",
            academicLevel = AcademicYear.ALL,
            versionLabel = "2026",
            fileName = "reg_u.pdf",
            fileSizeBytes = 1024L,
            pdfUrl = "https://univ.edu/reg_u.pdf",
            articleHighlights = "مادة 1",
            createdByUid = "admin_1"
        )
        // Dept Head cannot archive UNIVERSITY regulation; approved student CAN log REGULATION_OPENED
        assertTrue(deleteRegulation(csHead, univReg).isFailure)
        val deptReg = univReg.copy(id = "reg_cs", scope = RegulationScope.DEPARTMENT, departmentId = "dept_cs")
        assertTrue(deleteRegulation(csHead, deptReg).isSuccess)
        assertEquals("REGULATION_ARCHIVED", fakeAuditRepo.actions.last())

        val student = UserProfile(
            uid = "stu_reg",
            displayName = "طالب",
            studentNumber = "20260005",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2
        )
        assertTrue(recordOpened(student, univReg, "VIEW_PDF").isSuccess)
        assertEquals("REGULATION_OPENED", fakeAuditRepo.actions.last())

        val task = AcademicTask(
            id = "t_1",
            title = "واجب",
            description = "تفاصيل الواجب.",
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            taskType = AcademicTaskType.ASSIGNMENT,
            priority = TaskPriority.HIGH,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            audienceKey = "dept:dept_cs",
            dueAtMillis = 1_800_000_000_000L,
            points = 10,
            instructorName = "أ. سالم",
            submissionMethod = "المنصة",
            createdByUid = csHead.uid,
            createdByName = csHead.displayName
        )
        assertTrue(deleteTask(csHead, task).isSuccess)
        assertEquals("TASK_ARCHIVED", fakeAuditRepo.actions.last())
    }

    @Test
    fun `GovernanceReportExporter produces role-scoped UTF-8 BOM CSV with zero PII and neutralized formulas`() {
        val formulaStudent = UserProfile(
            uid = "secret_uid_123",
            displayName = "=CMD|'/C calc'!A0",
            studentNumber = "20269999",
            role = UserRole.STUDENT,
            verificationStatus = VerificationStatus.APPROVED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2
        )
        val formulaTask = AcademicTask(
            id = "task_csv_1",
            title = "+SUM(A1:A2)",
            description = "وصف",
            courseCode = "CS201",
            courseName = "@evilCourse",
            taskType = AcademicTaskType.ASSIGNMENT,
            priority = TaskPriority.HIGH,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            academicYear = AcademicYear.YEAR_2,
            audienceKey = "dept:dept_cs",
            dueAtMillis = 1_800_000_000_000L,
            points = 15,
            instructorName = "أ. سالم",
            submissionMethod = "المنصة",
            active = true,
            createdByUid = csHead.uid,
            createdByName = csHead.displayName
        )
        val unassignedTask = formulaTask.copy(id = "task_csv_2", courseCode = "CS999", title = "مقرر آخر")

        val deanCsv = GovernanceReportExporter.buildRoleScopedCsv(
            actor = readOnlyDean,
            departments = listOf(csDept, isDept),
            users = listOf(formulaStudent),
            posts = emptyList(),
            tasks = listOf(formulaTask, unassignedTask),
            schedules = emptyList(),
            regulations = emptyList(),
            completedTaskIds = emptySet()
        )
        assertTrue(deanCsv.startsWith("\uFEFF"))
        assertTrue(deanCsv.contains("DEPARTMENT_SUMMARY"))
        assertTrue(deanCsv.contains("'+SUM(A1:A2)"))
        assertTrue(deanCsv.contains("'@evilCourse"))
        assertFalse(deanCsv.contains("20269999"))
        assertFalse(deanCsv.contains("secret_uid_123"))

        val facultyActor = csHead.copy(
            uid = "fac_csv",
            role = UserRole.FACULTY_MEMBER,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("CS201")
        )
        val facultyCsv = GovernanceReportExporter.buildRoleScopedCsv(
            actor = facultyActor,
            departments = listOf(csDept),
            users = listOf(formulaStudent),
            posts = emptyList(),
            tasks = listOf(formulaTask, unassignedTask),
            schedules = emptyList(),
            regulations = emptyList(),
            completedTaskIds = emptySet()
        )
        assertTrue(facultyCsv.contains("FACULTY_COURSE_TASK"))
        assertFalse(facultyCsv.contains("DEPARTMENT_SUMMARY"))
        assertFalse(facultyCsv.contains("CS999"))
        assertFalse(facultyCsv.contains("20269999"))
    }

    @Test
    fun `StoragePathResolver sanitizes Arabic filenames and produces exact storage rules paths`() {
        val pdfRuleRegex = Regex("^[a-zA-Z0-9._\\-]+\\.[pP][dD][fF]$")
        val attachmentRuleRegex = Regex("^[a-zA-Z0-9._\\-]+$")

        val arabicPdf = StoragePathResolver.sanitizePdfFileName("لائحة_القسم_2026.pdf", "ab12cd34")
        assertTrue(arabicPdf.length in 5..180)
        assertTrue(pdfRuleRegex.matches(arabicPdf))
        assertTrue(arabicPdf.endsWith("_ab12cd34.pdf"))

        val asciiPdf = StoragePathResolver.sanitizePdfFileName("CS Bylaws (v2).PDF", "seed99")
        assertTrue(asciiPdf.length in 5..180)
        assertTrue(pdfRuleRegex.matches(asciiPdf))

        val arabicDoc = StoragePathResolver.sanitizeAttachmentFileName(
            rawFileName = "تقرير تحليل المتطلبات",
            mimeType = "application/pdf",
            uniqueSeed = "u1v2"
        )
        assertTrue(arabicDoc.length in 3..180)
        assertTrue(attachmentRuleRegex.matches(arabicDoc))
        assertTrue(arabicDoc.endsWith(".pdf"))

        val wordAttachment = StoragePathResolver.sanitizeAttachmentFileName(
            rawFileName = "خطة العمل النهائية.docx",
            mimeType = "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            uniqueSeed = "k8m3"
        )
        assertTrue(attachmentRuleRegex.matches(wordAttachment))
        assertTrue(wordAttachment.endsWith(".docx"))

        assertEquals(
            "regulations/university/reg_100/$arabicPdf",
            StoragePathResolver.regulationStoragePath(RegulationScope.UNIVERSITY, "", "reg_100", arabicPdf)
        )
        assertEquals(
            "regulations/departments/dept_cs/reg_200/$arabicPdf",
            StoragePathResolver.regulationStoragePath(RegulationScope.DEPARTMENT, "dept_cs", "reg_200", arabicPdf)
        )
        assertEquals(
            "posts/university/post_1/$arabicDoc",
            StoragePathResolver.postAttachmentStoragePath(AcademicPostScope.UNIVERSITY, "", "post_1", arabicDoc)
        )
        assertEquals(
            "posts/dept_is/post_2/$wordAttachment",
            StoragePathResolver.postAttachmentStoragePath(AcademicPostScope.DEPARTMENT, "dept_is", "post_2", wordAttachment)
        )
        assertEquals(
            "tasks/dept_cs/task_5/$arabicDoc",
            StoragePathResolver.taskAttachmentStoragePath("dept_cs", "task_5", arabicDoc)
        )

        assertTrue(StoragePathResolver.isFirebaseStorageUrl("gs://gen-lang-client-0723638232.firebasestorage.app/regulations/university/r1/doc.pdf"))
        assertTrue(StoragePathResolver.isFirebaseStorageUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/file.pdf?alt=media"))
        assertTrue(StoragePathResolver.isFirebaseStorageUrl("https://gen-lang-client-0723638232.firebasestorage.app/o/file.pdf"))
        assertFalse(StoragePathResolver.isFirebaseStorageUrl("content://com.android.providers.downloads/document/12"))
        assertFalse(StoragePathResolver.isFirebaseStorageUrl("https://example.edu/regulation.pdf"))
    }

    @Test
    fun `SaveRegulationUseCase preserves preallocatedId on create and SaveAcademicPostUseCase honors recordAudit`() = runBlocking {
        val regRepo = FakeRegulationRepository()
        val auditRepo = FakeAuditLogRepository()
        val saveReg = SaveRegulationUseCase(regRepo, auditRepo)

        val preId = regRepo.allocateRegulationId()
        val saveRes = saveReg(
            actor = csHead,
            existingId = null,
            title = "لائحة مشاريع التخرج المعتمدة",
            description = "الضوابط المحدثة لمشاريع التخرج في قسم علوم الحاسوب.",
            documentCode = "REG-CS-GP",
            scope = RegulationScope.DEPARTMENT,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            academicLevel = AcademicYear.YEAR_4,
            versionLabel = "2026",
            fileName = "لائحة_التخرج.pdf",
            fileSizeBytes = 256_000L,
            pdfUrl = "https://firebasestorage.googleapis.com/v0/b/demo/o/regulations%2Fdepartments%2Fdept_cs%2F$preId%2Freg.pdf?alt=media",
            articleHighlights = "المادة 1",
            preallocatedId = preId
        )
        assertTrue(saveRes.isSuccess)
        assertEquals(preId, saveRes.getOrNull())
        assertEquals(1, regRepo.savedEntries.size)
        assertTrue(regRepo.savedEntries.first().second) // isNew == true
        assertEquals(preId, regRepo.savedEntries.first().first.id)

        val postRepo = FakePostRepository()
        val notifRepo = FakeNotificationRepository()
        val savePost = SaveAcademicPostUseCase(postRepo, notifRepo, auditRepo)

        val draftId = savePost(
            actor = csHead,
            existingPostId = null,
            title = "إعلان مرفق سحابي",
            content = "تفاصيل المنشور مع مرفق مرفوع إلى التخزين السحابي.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.DRAFT,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.ALL,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = emptyList(),
            notifyAudience = false,
            recordAudit = false
        ).getOrThrow()
        assertEquals(1, auditRepo.actions.size) // no extra audit from transient draft

        val cloudAttachment = PostAttachment(
            fileName = "دليل_التسجيل.pdf",
            mimeType = "application/pdf",
            sizeBytes = 102400L,
            urlOrReference = "https://firebasestorage.googleapis.com/v0/b/demo/o/posts%2Fdept_cs%2F$draftId%2Fguide.pdf?alt=media"
        )
        val publishRes = savePost(
            actor = csHead,
            existingPostId = draftId,
            title = "إعلان مرفق سحابي",
            content = "تفاصيل المنشور مع مرفق مرفوع إلى التخزين السحابي.",
            category = PostCategory.ANNOUNCEMENT,
            status = PostStatus.PUBLISHED,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "",
            academicYear = AcademicYear.ALL,
            dueAtMillis = null,
            courseName = null,
            taskInstructions = null,
            attachments = listOf(cloudAttachment),
            notifyAudience = true,
            recordAudit = true
        )
        assertTrue(publishRes.isSuccess)
        assertEquals(2, auditRepo.actions.size)
        assertEquals(1, notifRepo.created.size)
        assertEquals(cloudAttachment.urlOrReference, postRepo.posts[draftId]?.attachments?.firstOrNull()?.urlOrReference)
    }

    @Test
    fun `AppCheckConfig preserves required Firebase App Check debug and release contract keys`() {
        assertEquals("FIREBASE_APPCHECK_DEBUG_TOKEN", com.example.di.APP_CHECK_DEBUG_TOKEN_EXTRA)
        assertEquals("com.google.firebase.appcheck.debug.DEBUG_SECRET", com.example.di.APP_CHECK_DEBUG_SECRET_KEY)
        assertEquals("recaptcha_site_key", com.example.di.APP_CHECK_RECAPTCHA_SITE_KEY_RES)
        assertEquals(
            "com.google.firebase.appcheck.debug.store.DEFAULT_KEY",
            com.example.di.debugStoreNameForPersistenceKey("DEFAULT_KEY")
        )
    }

    private class FakeUserProfileRepository : UserProfileRepository {
        var lastVerificationStatus: VerificationStatus? = null
        var lastStatusReason: String? = null
        var lastAssignedRole: UserRole? = null
        var lastAssignedDepts: List<String> = emptyList()
        var lastAssignedCourses: List<String> = emptyList()

        override fun observeUserProfile(uid: String): Flow<UserProfile?> = flowOf(null)
        override fun observeDepartmentUsers(departmentId: String): Flow<List<UserProfile>> = flowOf(emptyList())
        override fun observeAllUsers(): Flow<List<UserProfile>> = flowOf(emptyList())
        override suspend fun upsertOwnEnrollment(
            session: AuthUserSession,
            displayName: String,
            studentNumber: String,
            collegeId: String,
            departmentId: String,
            majorId: String,
            groupId: String,
            academicYear: AcademicYear
        ): Result<Unit> = Result.success(Unit)
        override suspend fun ensureBootstrappedAdminProfile(session: AuthUserSession): Result<Unit> = Result.success(Unit)
        override suspend fun updateVerificationStatus(targetUid: String, newStatus: VerificationStatus, reason: String): Result<Unit> {
            lastVerificationStatus = newStatus
            lastStatusReason = reason
            return Result.success(Unit)
        }
        override suspend fun updateAffiliationByStaff(
            targetUid: String,
            studentNumber: String,
            majorId: String,
            groupId: String,
            academicYear: AcademicYear,
            rosterBound: Boolean
        ): Result<Unit> = Result.success(Unit)
        override suspend fun assignRoleAndDepartments(
            targetUid: String,
            role: UserRole,
            verificationStatus: VerificationStatus,
            assignedDepartmentIds: List<String>,
            canManageDepartmentHeads: Boolean,
            assignedCourseCodes: List<String>,
            canApproveStudents: Boolean,
            canManageContentAndSchedules: Boolean,
            delegationExpiresAtMillis: Long
        ): Result<Unit> {
            lastAssignedRole = role
            lastAssignedDepts = assignedDepartmentIds
            lastAssignedCourses = assignedCourseCodes
            return Result.success(Unit)
        }
        override suspend fun updateNotificationsEnabled(uid: String, enabled: Boolean): Result<Unit> = Result.success(Unit)
    }

    private class FakeScheduleRepository : ScheduleRepository {
        override fun observeStudentSchedule(profile: UserProfile): Flow<List<CourseScheduleEntry>> = flowOf(emptyList())
        override fun observeDepartmentSchedule(departmentId: String, includeInactive: Boolean): Flow<List<CourseScheduleEntry>> = flowOf(emptyList())
        override fun observeAllSchedules(): Flow<List<CourseScheduleEntry>> = flowOf(emptyList())
        override suspend fun saveScheduleEntry(entry: CourseScheduleEntry, isNew: Boolean): Result<String> = Result.success("sched_1")
        override suspend fun saveScheduleEntriesBatch(
            creates: List<CourseScheduleEntry>,
            updates: List<CourseScheduleEntry>,
            actorUid: String,
            batchId: String
        ): Result<BatchCommitOutcome> = Result.success(BatchCommitOutcome(batchId, creates.size, updates.size, 0, 0))
        override suspend fun deleteScheduleEntry(scheduleId: String): Result<Unit> = Result.success(Unit)
        override suspend fun seedInitialScheduleIfEmpty(creatorUid: String, departmentId: String?): Result<Unit> = Result.success(Unit)
    }

    private class FakeRegulationRepository : RegulationRepository {
        val savedEntries = mutableListOf<Pair<RegulationDocument, Boolean>>()
        private var counter = 1
        override fun observeRegulationsForStudent(departmentId: String): Flow<List<RegulationDocument>> = flowOf(emptyList())
        override fun observeRegulationsForDepartmentHead(assignedDepartmentIds: List<String>): Flow<List<RegulationDocument>> = flowOf(emptyList())
        override fun observeAllRegulations(): Flow<List<RegulationDocument>> = flowOf(emptyList())
        override fun allocateRegulationId(): String = "reg_alloc_${counter++}"
        override suspend fun saveRegulation(regulation: RegulationDocument, isNew: Boolean): Result<String> {
            val id = regulation.id.ifBlank { allocateRegulationId() }
            savedEntries += regulation.copy(id = id) to isNew
            return Result.success(id)
        }
        override suspend fun deleteRegulation(regulationId: String): Result<Unit> = Result.success(Unit)
        override suspend fun seedInitialRegulationsIfEmpty(creatorUid: String, departmentId: String?): Result<Unit> = Result.success(Unit)
    }

    private class FakePostRepository : PostRepository {
        val posts = linkedMapOf<String, AcademicPost>()
        private var counter = 1

        override fun observePublishedPostsForStudent(profile: UserProfile): Flow<List<AcademicPost>> = flowOf(emptyList())
        override fun observeDepartmentPosts(departmentId: String): Flow<List<AcademicPost>> = flowOf(emptyList())
        override fun observeAllPosts(): Flow<List<AcademicPost>> = flowOf(emptyList())
        override fun observeRecentAnnouncements(profile: UserProfile, managementDeptId: String?): Flow<List<AcademicPost>> = flowOf(emptyList())
        override suspend fun getPostById(postId: String): Result<AcademicPost?> = Result.success(posts[postId])
        override suspend fun savePost(post: AcademicPost, isNew: Boolean): Result<String> {
            val id = if (isNew || post.id.isBlank()) "post_${counter++}" else post.id
            posts[id] = post.copy(id = id)
            return Result.success(id)
        }
        override suspend fun updatePostStatus(postId: String, newStatus: PostStatus, updatedByUid: String): Result<Unit> {
            val existing = posts[postId] ?: return Result.failure(NoSuchElementException(postId))
            posts[postId] = existing.copy(status = newStatus, updatedByUid = updatedByUid)
            return Result.success(Unit)
        }
        override suspend fun updatePostPinned(postId: String, pinned: Boolean, updatedByUid: String): Result<Unit> {
            val existing = posts[postId] ?: return Result.failure(NoSuchElementException(postId))
            posts[postId] = existing.copy(pinned = pinned, updatedByUid = updatedByUid)
            return Result.success(Unit)
        }
        override suspend fun seedInitialAnnouncementsIfEmpty(creatorUid: String, creatorName: String, departmentId: String?): Result<Unit> =
            Result.success(Unit)
    }

    private class FakeNotificationRepository : NotificationRepository {
        val created = mutableListOf<TargetedNotification>()
        override fun observeNotificationsForStudent(profile: UserProfile): Flow<List<TargetedNotification>> = flowOf(emptyList())
        override fun observeDepartmentNotifications(departmentId: String): Flow<List<TargetedNotification>> = flowOf(emptyList())
        override fun observeAllNotifications(): Flow<List<TargetedNotification>> = flowOf(emptyList())
        override fun observeReadNotificationIds(uid: String): Flow<Set<String>> = flowOf(emptySet())
        override fun observeNotificationDispatches(departmentId: String?): Flow<List<NotificationDispatchLog>> = flowOf(emptyList())
        override suspend fun createTargetedNotification(
            postId: String,
            title: String,
            body: String,
            category: PostCategory,
            departmentId: String,
            groupId: String,
            audienceKey: String,
            createdByUid: String
        ): Result<String> {
            val id = "notif_${created.size + 1}"
            created += TargetedNotification(
                id = id,
                postId = postId,
                title = title,
                body = body,
                category = category,
                departmentId = departmentId,
                groupId = groupId,
                audienceKey = audienceKey,
                createdByUid = createdByUid,
                createdAtMillis = 1_700_000_000_000L
            )
            return Result.success(id)
        }
        override suspend fun recordNotificationDispatchLog(log: NotificationDispatchLog): Result<Unit> = Result.success(Unit)
        override suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> = Result.success(Unit)
    }

    private class FakeAuditLogRepository : AuditLogRepository {
        val actions = mutableListOf<String>()
        override fun observeAuditLogs(departmentId: String?): Flow<List<AuditLogEntry>> = flowOf(emptyList())
        override suspend fun recordLog(
            action: String,
            actorUid: String,
            actorName: String,
            departmentId: String,
            targetType: String,
            targetId: String,
            summary: String,
            outcome: String,
            scope: String
        ): Result<Unit> {
            actions += action
            return Result.success(Unit)
        }
    }

    private class FakeTaskRepository : TaskRepository {
        val tasks = linkedMapOf<String, AcademicTask>()
        private var counter = 1

        override fun observeTasksForStudent(profile: UserProfile): Flow<List<AcademicTask>> = flowOf(emptyList())
        override fun observeDepartmentTasks(departmentId: String): Flow<List<AcademicTask>> = flowOf(emptyList())
        override fun observeAllTasks(): Flow<List<AcademicTask>> = flowOf(emptyList())
        override suspend fun setTaskCompleted(uid: String, taskId: String, completed: Boolean): Result<Unit> = Result.success(Unit)
        override suspend fun saveTask(task: AcademicTask, isNew: Boolean): Result<String> {
            val id = if (isNew || task.id.isBlank()) "task_${counter++}" else task.id
            tasks[id] = task.copy(id = id)
            return Result.success(id)
        }
        override suspend fun deleteTask(taskId: String): Result<Unit> = Result.success(Unit)
        override suspend fun seedInitialTasksIfEmpty(creatorUid: String, creatorName: String, departmentId: String?): Result<Unit> = Result.success(Unit)
    }

    private fun buildMinimalXlsx(sharedStrings: List<String>, rowsXml: String): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            fun put(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }

            put(
                "xl/workbook.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"
                          xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
                  <sheets><sheet name="Sheet1" sheetId="1" r:id="rId1"/></sheets>
                </workbook>""".trimIndent()
            )
            put(
                "xl/_rels/workbook.xml.rels",
                """<?xml version="1.0" encoding="UTF-8"?>
                <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
                  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
                </Relationships>""".trimIndent()
            )
            val ssItems = sharedStrings.joinToString("") { s -> "<si><t>$s</t></si>" }
            put(
                "xl/sharedStrings.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="${sharedStrings.size}" uniqueCount="${sharedStrings.size}">
                  $ssItems
                </sst>""".trimIndent()
            )
            put(
                "xl/worksheets/sheet1.xml",
                """<?xml version="1.0" encoding="UTF-8"?>
                <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
                  <sheetData>$rowsXml</sheetData>
                </worksheet>""".trimIndent()
            )
        }
        return baos.toByteArray()
    }
}
