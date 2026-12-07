package com.example

import com.example.domain.importer.ImportSecurityHasher
import com.example.domain.importer.ScheduleImportAnalyzer
import com.example.domain.importer.ScheduleImportRowStatus
import com.example.domain.importer.SpreadsheetParser
import com.example.domain.importer.StudentImportRowStatus
import com.example.domain.importer.StudentRosterImportAnalyzer
import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.SessionType
import com.example.domain.model.StudentRosterEntry
import com.example.domain.model.StudyGroup
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.domain.model.WeekdayArabic
import com.example.domain.usecase.CommitScheduleImportWithNotificationUseCase
import java.io.ByteArrayOutputStream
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
    fun `rbac helpers enforce dean read-only vs delegated head management and 8-key group audience`() {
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
        assertEquals(8, keys.size)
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
