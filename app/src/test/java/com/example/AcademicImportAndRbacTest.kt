package com.example

import com.example.core.catalog.DefaultAcademicCatalog
import com.example.core.config.APP_CHECK_DEBUG_SECRET_KEY
import com.example.core.config.APP_CHECK_DEBUG_TOKEN_EXTRA
import com.example.core.config.APP_CHECK_RECAPTCHA_SITE_KEY_RES
import com.example.core.config.FunctionsFallbackPolicy
import com.example.core.config.debugStoreNameForPersistenceKey
import com.example.core.model.AcademicPost
import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.PostAttachment
import com.example.core.model.PostCategory
import com.example.core.model.RegulationScope
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudyGroup
import com.example.core.model.TargetedNotification
import com.example.core.model.UserProfile
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.example.core.model.WeekdayArabic
import com.example.core.notifications.AcademicNotificationHelper
import com.example.core.notifications.FcmPayloadHelper
import com.example.core.notifications.TaskReminderItem
import com.example.core.notifications.TaskReminderSnapshotCodec
import com.example.core.spreadsheet.ImportSecurityHasher
import com.example.core.spreadsheet.SpreadsheetParser
import com.example.core.storage.OfflineCacheRegistry
import com.example.core.storage.StoragePathResolver
import com.example.features.governance.model.GovernancePolicy
import com.example.features.governance.model.StudentImportRowStatus
import com.example.features.governance.model.StudentRosterImportAnalyzer
import com.example.features.portal.model.GovernanceReportExporter
import com.example.features.schedule.model.CourseScheduleEntry
import com.example.features.schedule.model.MakeupRelationType
import com.example.features.schedule.model.ScheduleCalendarExporter
import com.example.features.schedule.model.ScheduleChangeStatus
import com.example.features.schedule.model.ScheduleChangeType
import com.example.features.schedule.model.ScheduleDeliveryMode
import com.example.features.schedule.model.ScheduleException
import com.example.features.schedule.model.ScheduleExceptionPolicy
import com.example.features.schedule.model.ScheduleImportAnalyzer
import com.example.features.schedule.model.ScheduleImportRowStatus
import com.example.features.schedule.model.SessionType
import com.example.features.tasks.model.AcademicTask
import com.example.features.tasks.model.AcademicTaskType
import com.example.features.tasks.model.TaskAttachmentPolicy
import com.example.features.tasks.model.TaskPriority
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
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
            File("students_3.xlsx"),
            File("../students_3.xlsx")
        ).firstOrNull { it.exists() } ?: return

        val parsed = SpreadsheetParser.parse(sampleFile.name, sampleFile.readBytes()).getOrThrow()
        assertEquals("XLSX", parsed.formatLabel)
        assertEquals(3, parsed.rows.size)

        val analysis = StudentRosterImportAnalyzer.analyze(
            spreadsheet = parsed,
            actor = csHead,
            authorizedDepartmentId = "dept_cs",
            departments = DefaultAcademicCatalog.departments,
            majors = DefaultAcademicCatalog.majors,
            groups = DefaultAcademicCatalog.studyGroups,
            existingRoster = emptyList()
        )

        assertTrue(analysis.missingRequiredColumns.isEmpty())
        assertEquals(3, analysis.newCount)
        assertEquals(0, analysis.errorCount)
    }

    @Test
    fun `schedule_is_it_7_courses xlsx sample parses and passes schedule analysis with zero errors and zero conflicts`() {
        val sampleFile = listOf(
            File("schedule_is_it_7_courses.xlsx"),
            File("../schedule_is_it_7_courses.xlsx")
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
            departments = DefaultAcademicCatalog.departments,
            majors = DefaultAcademicCatalog.majors + itMajor,
            groups = DefaultAcademicCatalog.studyGroups,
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
                groupId = "grp_cs_a",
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

        val count = AcademicPost.estimateTargetAudienceCount(
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            approvedUsers = listOf(boundStudent),
            roster = emptyList()
        )
        assertEquals(1, count)

        val otherStudent = boundStudent.copy(uid = "stu_is", departmentId = "dept_is", majorId = "major_bis", groupId = "")
        val univCount = AcademicPost.estimateTargetAudienceCount(
            departmentId = "",
            majorId = "",
            groupId = "",
            academicYear = AcademicYear.ALL,
            approvedUsers = listOf(boundStudent, otherStudent, csHead),
            roster = emptyList(),
            scope = AcademicPostScope.UNIVERSITY
        )
        assertEquals(2, univCount)
    }

    @Test
    fun `GovernancePolicy enforces granular dean delegations, role revocation, and mandatory review reasons`() {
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
        val promotePlan = GovernancePolicy.validateRoleAssignment(
            actor = csHead,
            targetUser = targetStudent,
            newRole = UserRole.FACULTY_MEMBER,
            newStatus = VerificationStatus.APPROVED,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("cs201", "CS301")
        ).getOrThrow()
        assertEquals(listOf("CS201", "CS301"), promotePlan.effectiveCourses)
        assertFalse(promotePlan.isRevocation)

        val facultyTarget = targetStudent.copy(
            role = UserRole.FACULTY_MEMBER,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("CS201", "CS301")
        )
        val revokePlan = GovernancePolicy.validateRoleAssignment(
            actor = csHead,
            targetUser = facultyTarget,
            newRole = UserRole.STUDENT,
            newStatus = VerificationStatus.APPROVED,
            assignedDepartmentIds = emptyList()
        ).getOrThrow()
        assertTrue(revokePlan.isRevocation)
        assertTrue(revokePlan.effectiveDepts.isEmpty())
        assertTrue(revokePlan.effectiveCourses.isEmpty())

        assertTrue(
            GovernancePolicy.validateStudentReview(
                csHead,
                targetStudent,
                VerificationStatus.REJECTED,
                "خطأ"
            ).isFailure
        )
        assertEquals(
            "الرقم الجامعي غير موجود في سجل القسم.",
            GovernancePolicy.validateStudentReview(
                csHead,
                targetStudent,
                VerificationStatus.REJECTED,
                "الرقم الجامعي غير موجود في سجل القسم."
            ).getOrThrow()
        )
        assertEquals(
            "",
            GovernancePolicy.validateStudentReview(
                csHead,
                targetStudent.copy(verificationStatus = VerificationStatus.REJECTED, statusReason = "سبب قديم"),
                VerificationStatus.APPROVED,
                "سبب لا يجب بقاؤه"
            ).getOrThrow()
        )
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

        val arabicDoc = StoragePathResolver.sanitizeAttachmentFileName(
            rawFileName = "تقرير تحليل المتطلبات",
            mimeType = "application/pdf",
            uniqueSeed = "u1v2"
        )
        assertTrue(arabicDoc.length in 3..180)
        assertTrue(attachmentRuleRegex.matches(arabicDoc))
        assertTrue(arabicDoc.endsWith(".pdf"))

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
            "posts/dept_is/post_2/$arabicDoc",
            StoragePathResolver.postAttachmentStoragePath(AcademicPostScope.DEPARTMENT, "dept_is", "post_2", arabicDoc)
        )
        assertTrue(StoragePathResolver.isFirebaseStorageUrl("https://firebasestorage.googleapis.com/v0/b/demo/o/file.pdf?alt=media"))
        assertFalse(StoragePathResolver.isFirebaseStorageUrl("content://com.android.providers.downloads/document/12"))
    }

    @Test
    fun `AppCheckConfig preserves required Firebase App Check debug and release contract keys`() {
        assertEquals("FIREBASE_APPCHECK_DEBUG_TOKEN", APP_CHECK_DEBUG_TOKEN_EXTRA)
        assertEquals("com.google.firebase.appcheck.debug.DEBUG_SECRET", APP_CHECK_DEBUG_SECRET_KEY)
        assertEquals("recaptcha_site_key", APP_CHECK_RECAPTCHA_SITE_KEY_RES)
        assertEquals(
            "com.google.firebase.appcheck.debug.store.DEFAULT_KEY",
            debugStoreNameForPersistenceKey("DEFAULT_KEY")
        )
    }

    @Test
    fun `ScheduleExceptionPolicy enforces RBAC, reason policy, online links, and makeup relation metadata`() {
        val csFaculty = csHead.copy(
            uid = "fac_cs",
            displayName = "د. سارة",
            role = UserRole.FACULTY_MEMBER,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("CS201")
        )

        val deniedUnassigned = ScheduleExceptionPolicy.validateAndBuildEntry(
            actor = csFaculty,
            existingId = null,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            courseCode = "CS499",
            courseName = "مقرر غير مسند",
            instructorName = "د. سارة",
            changeType = ScheduleChangeType.MAKEUP_LECTURE,
            status = ScheduleChangeStatus.PUBLISHED,
            deliveryMode = ScheduleDeliveryMode.IN_PERSON,
            eventDateMillis = 1_780_000_000_000L,
            eventDateLabel = "2026-10-12",
            dayOfWeek = WeekdayArabic.MONDAY,
            newStartTime = "10:00",
            newEndTime = "11:30",
            newRoom = "قاعة 204"
        )
        assertTrue(deniedUnassigned.isFailure)

        val deniedReasonPolicy = ScheduleExceptionPolicy.validateAndBuildEntry(
            actor = csFaculty,
            existingId = null,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            instructorName = "د. سارة",
            changeType = ScheduleChangeType.MAKEUP_LECTURE,
            status = ScheduleChangeStatus.PUBLISHED,
            deliveryMode = ScheduleDeliveryMode.ONLINE,
            onlineMeetingUrl = "https://meet.google.com/abc-defg-hij",
            makeupRelation = MakeupRelationType.REPLACEMENT,
            eventDateMillis = 1_780_000_000_000L,
            eventDateLabel = "2026-10-12",
            dayOfWeek = WeekdayArabic.MONDAY,
            newStartTime = "10:00",
            newEndTime = "11:30",
            reason = "",
            requireReasonByPolicy = true
        )
        assertTrue(deniedReasonPolicy.isFailure)

        val invalidUrl = ScheduleExceptionPolicy.validateAndBuildEntry(
            actor = csFaculty,
            existingId = null,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            instructorName = "د. سارة",
            changeType = ScheduleChangeType.MAKEUP_LECTURE,
            status = ScheduleChangeStatus.DRAFT,
            deliveryMode = ScheduleDeliveryMode.ONLINE,
            onlineMeetingUrl = "meet.google.com/no-scheme",
            eventDateMillis = 1_780_000_000_000L,
            eventDateLabel = "2026-10-12",
            dayOfWeek = WeekdayArabic.MONDAY,
            newStartTime = "10:00",
            newEndTime = "11:30"
        )
        assertTrue(invalidUrl.isFailure)

        val validDraft = ScheduleExceptionPolicy.validateAndBuildEntry(
            actor = csFaculty,
            existingId = null,
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            instructorName = "د. سارة",
            changeType = ScheduleChangeType.MAKEUP_LECTURE,
            status = ScheduleChangeStatus.DRAFT,
            deliveryMode = ScheduleDeliveryMode.ONLINE,
            onlineMeetingUrl = "https://meet.google.com/abc-defg-hij",
            makeupRelation = MakeupRelationType.REPLACEMENT,
            eventDateMillis = 1_780_000_000_000L,
            eventDateLabel = "2026-10-12",
            dayOfWeek = WeekdayArabic.MONDAY,
            newStartTime = "10:00",
            newEndTime = "11:30",
            reason = "تعويض محاضرة ملغاة لظرف طارئ",
            requireReasonByPolicy = true,
            notifyAudience = true
        ).getOrThrow()

        assertEquals("dept:dept_cs|major:major_ai|group:grp_cs_a|year:YEAR_2", validDraft.audienceKey)
        assertEquals(MakeupRelationType.REPLACEMENT, validDraft.makeupRelation)
        assertEquals(ScheduleChangeStatus.DRAFT, validDraft.status)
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

    @Test
    fun `task attachment policy validates count size and mime types`() {
        val validPdf = PostAttachment("lab3.pdf", "application/pdf", 1024L, "content://doc/1")
        val validImage = PostAttachment("diagram.png", "image/png", 2048L, "https://example.com/d.png")
        assertTrue(TaskAttachmentPolicy.validateAttachments(listOf(validPdf, validImage)).isSuccess)

        val tooMany = List(TaskAttachmentPolicy.MAX_ATTACHMENTS + 1) { idx ->
            validPdf.copy(fileName = "file_$idx.pdf")
        }
        assertTrue(TaskAttachmentPolicy.validateAttachments(tooMany).isFailure)

        val oversized = validPdf.copy(sizeBytes = TaskAttachmentPolicy.MAX_ATTACHMENT_SIZE_BYTES + 1L)
        assertTrue(TaskAttachmentPolicy.validateAttachments(listOf(oversized)).isFailure)

        val forbiddenMime = validPdf.copy(mimeType = "application/x-msdownload")
        assertTrue(TaskAttachmentPolicy.validateAttachments(listOf(forbiddenMime)).isFailure)

        val blankName = validPdf.copy(fileName = "   ")
        assertTrue(TaskAttachmentPolicy.validateAttachments(listOf(blankName)).isFailure)
    }

    @Test
    fun `task reminder snapshot codec round-trips escapes and prunes expired or completed items`() {
        val now = 1_000_000L
        val items = listOf(
            TaskReminderItem(
                id = "t_upcoming_2",
                title = "مشروع \\ الفصل \u001E الثاني",
                courseName = "هندسة البرمجيات \u001F CS304",
                dueAtMillis = now + 50_000L,
                active = true,
                completed = false
            ),
            TaskReminderItem(
                id = "t_upcoming_1",
                title = "تكليف مبكر",
                courseName = "خوارزميات",
                dueAtMillis = now + 10_000L,
                active = true,
                completed = false
            ),
            TaskReminderItem(
                id = "t_expired",
                title = "منتهي",
                courseName = "مقرر",
                dueAtMillis = now - 5_000L,
                active = true,
                completed = false
            ),
            TaskReminderItem(
                id = "t_completed",
                title = "مكتمل",
                courseName = "مقرر",
                dueAtMillis = now + 20_000L,
                active = true,
                completed = true
            ),
            TaskReminderItem(
                id = "t_inactive",
                title = "مؤرشف",
                courseName = "مقرر",
                dueAtMillis = now + 30_000L,
                active = false,
                completed = false
            )
        )

        val encoded = TaskReminderSnapshotCodec.encode(items, now)
        val decoded = TaskReminderSnapshotCodec.decode(encoded, now)

        assertEquals(2, decoded.size)
        assertEquals("t_upcoming_1", decoded[0].id)
        assertEquals("t_upcoming_2", decoded[1].id)
        assertEquals("مشروع \\ الفصل \u001E الثاني", decoded[1].title)
        assertEquals("هندسة البرمجيات \u001F CS304", decoded[1].courseName)

        // Decoding at a later time prunes newly expired items automatically
        val later = TaskReminderSnapshotCodec.decode(encoded, now + 25_000L)
        assertEquals(1, later.size)
        assertEquals("t_upcoming_2", later[0].id)
    }

    @Test
    fun `fcm payload helper validates tokens hashes deterministic doc ids and round-trips deep links`() {
        val sampleToken = "fcm_token_sample_1234567890_abcdefghijklmnopqrstuvwxyz"
        assertTrue(FcmPayloadHelper.isValidToken(sampleToken))
        assertFalse(FcmPayloadHelper.isValidToken("too_short"))
        assertFalse(FcmPayloadHelper.isValidToken("contains whitespace 12345678901234567890"))

        val docId1 = FcmPayloadHelper.tokenDocumentId(sampleToken)
        val docId2 = FcmPayloadHelper.tokenDocumentId("  $sampleToken  ")
        assertEquals(docId1, docId2)
        assertEquals(64, docId1.length)
        assertTrue(docId1.matches(Regex("^[a-f0-9]{64}$")))

        val taskNotification = TargetedNotification(
            id = "notif_task_1",
            postId = "task_99",
            title = "تكليف جديد",
            body = "يرجى تسليم التقرير",
            category = PostCategory.TASK,
            departmentId = "dept_cs",
            audienceKey = "dept:dept_cs|group:grp_a",
            createdByUid = "head_1",
            createdAtMillis = 12345L
        )
        val taskData = FcmPayloadHelper.buildFcmDataPayload(taskNotification)
        assertEquals("task_99", taskData[AcademicNotificationHelper.EXTRA_TASK_ID])
        assertEquals(AcademicNotificationHelper.TAB_TASKS, taskData[AcademicNotificationHelper.EXTRA_OPEN_TAB])
        val parsedTask = FcmPayloadHelper.parseNotificationData(taskData)
        assertEquals("notif_task_1", parsedTask?.id)
        assertEquals("task_99", parsedTask?.postId)
        assertEquals(PostCategory.TASK, parsedTask?.category)
        assertEquals("تكليف جديد", parsedTask?.title)

        val scheduleData = FcmPayloadHelper.buildFcmDataPayload(
            taskNotification.copy(id = "notif_sched_1", postId = "exc_7", category = PostCategory.SCHEDULE)
        )
        assertEquals(AcademicNotificationHelper.TAB_SCHEDULE, scheduleData[AcademicNotificationHelper.EXTRA_OPEN_TAB])
        assertEquals(null, scheduleData[AcademicNotificationHelper.EXTRA_TASK_ID])

        val regulationData = FcmPayloadHelper.buildFcmDataPayload(
            taskNotification.copy(id = "notif_reg_1", postId = "reg_3", category = PostCategory.REGULATION)
        )
        assertEquals(AcademicNotificationHelper.TAB_REGULATIONS, regulationData[AcademicNotificationHelper.EXTRA_OPEN_TAB])

        // Missing notification ID everywhere returns null cleanly
        assertEquals(null, FcmPayloadHelper.parseNotificationData(emptyMap()))
    }

    @Test
    fun `functions fallback policy only falls back when callable is undeployed`() {
        assertTrue(FunctionsFallbackPolicy.isFunctionUnavailable("UNIMPLEMENTED", "Function not implemented"))
        assertTrue(FunctionsFallbackPolicy.isFunctionUnavailable("NOT_FOUND", "NOT_FOUND"))
        assertFalse(FunctionsFallbackPolicy.isFunctionUnavailable("NOT_FOUND", "Student number not found in approved roster."))
        assertFalse(FunctionsFallbackPolicy.isFunctionUnavailable("PERMISSION_DENIED", "Unauthorized"))
        assertFalse(FunctionsFallbackPolicy.isFunctionUnavailable("ALREADY_EXISTS", "Already bound"))
        assertFalse(FunctionsFallbackPolicy.isFunctionUnavailable("INVALID_ARGUMENT", "Bad payload"))
    }

    @Test
    fun `ScheduleCalendarExporter generates RFC 5545 ICS with Arabic times RRULE and exceptions`() {
        assertEquals(Pair(8, 30), ScheduleCalendarExporter.parseHourMinute("٨:٣٠ ص"))
        assertEquals(Pair(14, 15), ScheduleCalendarExporter.parseHourMinute("2:15 PM"))
        assertEquals(Pair(0, 0), ScheduleCalendarExporter.parseHourMinute("12:00 AM"))
        assertEquals(Pair(12, 0), ScheduleCalendarExporter.parseHourMinute("12:00 م"))
        assertEquals("a\\, b\\; c\\nd", ScheduleCalendarExporter.escapeIcsText("a, b; c\nd"))

        val entry = CourseScheduleEntry(
            id = "sched_1",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            dayOfWeek = WeekdayArabic.SUNDAY,
            startTime = "08:30",
            endTime = "10:00",
            courseCode = "CS201",
            courseName = "هياكل البيانات, الخوارزميات",
            instructorName = "د. طارق",
            room = "قاعة 101; الدور الأول",
            sessionType = SessionType.LECTURE,
            academicTerm = "خريف 2026"
        )
        val onlineMakeup = ScheduleException(
            id = "exc_makeup",
            collegeId = "col_eng",
            departmentId = "dept_cs",
            majorId = "major_ai",
            groupId = "grp_cs_a",
            academicYear = AcademicYear.YEAR_2,
            audienceKey = "dept:dept_cs|major:major_ai|group:grp_cs_a|year:YEAR_2",
            courseCode = "CS201",
            courseName = "هياكل البيانات",
            instructorName = "د. طارق",
            changeType = ScheduleChangeType.MAKEUP_LECTURE,
            status = ScheduleChangeStatus.PUBLISHED,
            deliveryMode = ScheduleDeliveryMode.ONLINE,
            onlineMeetingUrl = "https://meet.google.com/abc-defg-hij",
            eventDateMillis = 1_760_000_000_000L,
            eventDateLabel = "2026-10-12",
            dayOfWeek = WeekdayArabic.MONDAY,
            newStartTime = "18:00",
            newEndTime = "19:30",
            reason = "تعويض محاضرة"
        )
        val cancelled = onlineMakeup.copy(
            id = "exc_cancel",
            changeType = ScheduleChangeType.CANCELLATION,
            status = ScheduleChangeStatus.CANCELLED,
            deliveryMode = ScheduleDeliveryMode.IN_PERSON,
            onlineMeetingUrl = "",
            newRoom = "قاعة 101"
        )
        val draftHidden = onlineMakeup.copy(
            id = "exc_draft",
            status = ScheduleChangeStatus.DRAFT
        )

        val ics = ScheduleCalendarExporter.buildCalendarIcs(
            entries = listOf(entry),
            exceptions = listOf(onlineMakeup, cancelled, draftHidden),
            calendarName = "جدول علوم الحاسوب",
            referenceMillis = 1_760_000_000_000L,
            timeZone = TimeZone.getTimeZone("UTC"),
            weeklyRepeatCount = 14
        )

        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.trimEnd().endsWith("END:VCALENDAR"))
        assertTrue(ics.contains("RRULE:FREQ=WEEKLY;COUNT=14;BYDAY=SU"))
        assertTrue(ics.contains("SUMMARY:هياكل البيانات\\, الخوارزميات (CS201) - محاضرة"))
        assertTrue(ics.contains("LOCATION:قاعة 101\\; الدور الأول"))
        assertTrue(ics.contains("UID:exc-exc_makeup@academic-dept.local"))
        assertTrue(ics.contains("URL:https://meet.google.com/abc-defg-hij"))
        assertTrue(ics.contains("STATUS:CONFIRMED"))
        assertTrue(ics.contains("UID:exc-exc_cancel@academic-dept.local"))
        assertTrue(ics.contains("STATUS:CANCELLED"))
        assertTrue(ics.contains("[ملغاة]"))
        assertFalse(ics.contains("UID:exc-exc_draft@academic-dept.local"))
    }

    @Test
    fun `OfflineCacheRegistry tracks non-empty cached regulations and attachments deterministically`() {
        val tempDir = Files.createTempDirectory("offline_cache_test").toFile()
        try {
            val regFile = OfflineCacheRegistry.regulationCacheFile(
                cacheRootDir = tempDir,
                regulationId = "reg_42",
                fileName = "دليل الطالب",
                documentCode = "REG-42"
            )
            assertTrue(regFile.name.startsWith("reg_42_"))
            assertTrue(regFile.name.endsWith(".pdf"))
            assertFalse(
                OfflineCacheRegistry.isRegulationCached(tempDir, "reg_42", "دليل الطالب", "REG-42")
            )

            regFile.parentFile?.mkdirs()
            regFile.writeBytes(byteArrayOf()) // empty file must NOT count as cached
            assertFalse(
                OfflineCacheRegistry.isRegulationCached(tempDir, "reg_42", "دليل الطالب", "REG-42")
            )

            regFile.writeBytes(byteArrayOf(1, 2, 3, 4))
            assertTrue(
                OfflineCacheRegistry.isRegulationCached(tempDir, "reg_42", "دليل الطالب", "REG-42")
            )

            val url = "https://firebasestorage.googleapis.com/v0/b/demo/o/task_sheet.pdf?alt=media"
            assertFalse(
                OfflineCacheRegistry.isAttachmentCached(tempDir, "sheet.pdf", "application/pdf", "")
            )
            assertFalse(
                OfflineCacheRegistry.isAttachmentCached(tempDir, "sheet.pdf", "application/pdf", url)
            )
            val attFile = OfflineCacheRegistry.attachmentCacheFile(tempDir, "sheet.pdf", "application/pdf", url)
            attFile.parentFile?.mkdirs()
            attFile.writeText("PDF-CONTENT")
            assertTrue(
                OfflineCacheRegistry.isAttachmentCached(tempDir, "sheet.pdf", "application/pdf", url)
            )
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun `department head recognition requires approved status and assigned department scope`() {
        assertTrue(csHead.isDepartmentHead)
        assertTrue(csHead.canApproveStudentsIn("dept_cs"))
        assertTrue(csHead.canManageDepartmentContentIn("dept_cs"))
        assertFalse(csHead.canApproveStudentsIn("dept_is"))
        assertFalse(csHead.canManageDepartmentContentIn("dept_is"))
        assertFalse(csHead.canManageDepartmentHeadsIn("dept_cs"))

        // Pending or suspended head profile must NOT gain department management access
        val pendingHead = csHead.copy(verificationStatus = VerificationStatus.PENDING)
        val suspendedHead = csHead.copy(verificationStatus = VerificationStatus.SUSPENDED)
        assertFalse(pendingHead.isDepartmentHead)
        assertFalse(pendingHead.canManageDepartmentContentIn("dept_cs"))
        assertFalse(suspendedHead.isDepartmentHead)
        assertFalse(suspendedHead.canApproveStudentsIn("dept_cs"))

        // Faculty member can only manage assigned course codes in assigned departments
        val faculty = csHead.copy(
            uid = "fac_scope",
            role = UserRole.FACULTY_MEMBER,
            assignedDepartmentIds = listOf("dept_cs"),
            assignedCourseCodes = listOf("CS201")
        )
        assertTrue(faculty.isFacultyMember)
        assertTrue(faculty.canManageCourse("dept_cs", "cs201"))
        assertFalse(faculty.canManageCourse("dept_cs", "CS999"))
        assertFalse(faculty.canManageCourse("dept_is", "CS201"))
        assertFalse(faculty.canApproveStudentsIn("dept_cs"))
    }
}
