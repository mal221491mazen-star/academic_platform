package com.example.features.governance.model

import com.example.core.model.AcademicYear
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.StudentRosterEntry
import com.example.core.model.StudentVerificationMethod
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.spreadsheet.AcademicLookupHelper
import com.example.core.spreadsheet.ImportSecurityHasher
import com.example.core.spreadsheet.ParsedSpreadsheet
import java.util.Locale

enum class StudentImportRowStatus(val arabicLabel: String) {
    NEW("سجل جديد"),
    UNCHANGED("مطابق بدون تغيير"),
    UPDATE_PROPOSED("تحديث مقترح"),
    CONFLICT_BOUND("تعارض مع حساب مرتبط"),
    DUPLICATE_IN_FILE("مكرر داخل الملف"),
    ERROR("خطأ في البيانات")
}

data class AnalyzedStudentImportRow(
    val rowNumber: Int,
    val rawStudentNumber: String,
    val rawFullName: String,
    val rawDepartment: String,
    val rawMajor: String,
    val rawGroup: String,
    val rawAcademicYear: String,
    val rawEmail: String,
    val resolvedEntry: StudentRosterEntry? = null,
    val existingEntry: StudentRosterEntry? = null,
    val plainActivationCode: String = "",
    val status: StudentImportRowStatus,
    val errors: List<String> = emptyList(),
    val diffSummary: String = ""
) {
    val isApplicable: Boolean
        get() = status == StudentImportRowStatus.NEW || status == StudentImportRowStatus.UPDATE_PROPOSED
}

data class StudentRosterImportAnalysis(
    val fileName: String,
    val formatLabel: String,
    val sheetName: String,
    val targetDepartmentId: String,
    val rows: List<AnalyzedStudentImportRow>,
    val missingRequiredColumns: List<String> = emptyList()
) {
    val totalRows: Int get() = rows.size
    val newCount: Int get() = rows.count { it.status == StudentImportRowStatus.NEW }
    val updateProposedCount: Int get() = rows.count { it.status == StudentImportRowStatus.UPDATE_PROPOSED }
    val unchangedCount: Int get() = rows.count { it.status == StudentImportRowStatus.UNCHANGED }
    val conflictBoundCount: Int get() = rows.count { it.status == StudentImportRowStatus.CONFLICT_BOUND }
    val duplicateInFileCount: Int get() = rows.count { it.status == StudentImportRowStatus.DUPLICATE_IN_FILE }
    val errorCount: Int get() = rows.count { it.status == StudentImportRowStatus.ERROR }
    val validApplicableCount: Int get() = rows.count { it.isApplicable }
}

object StudentRosterImportAnalyzer {
    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
    private val STUDENT_NO_ID_REGEX = Regex("^[A-Za-z0-9_\\-]+$")

    fun analyze(
        spreadsheet: ParsedSpreadsheet,
        actor: UserProfile,
        authorizedDepartmentId: String,
        departments: List<Department>,
        majors: List<Major>,
        groups: List<StudyGroup>,
        existingRoster: List<StudentRosterEntry>
    ): StudentRosterImportAnalysis {
        val headerMap = mapHeaders(spreadsheet.headers)
        val missingCols = mutableListOf<String>()
        if (headerMap["studentNumber"] == null) missingCols.add("الرقم الجامعي")
        if (headerMap["fullName"] == null) missingCols.add("اسم الطالب")
        if (headerMap["department"] == null) missingCols.add("القسم")
        if (headerMap["major"] == null) missingCols.add("التخصص")
        if (headerMap["group"] == null) missingCols.add("المجموعة")
        if (headerMap["academicYear"] == null) missingCols.add("السنة الدراسية")

        if (missingCols.isNotEmpty()) {
            return StudentRosterImportAnalysis(
                fileName = spreadsheet.fileName,
                formatLabel = spreadsheet.formatLabel,
                sheetName = spreadsheet.sheetName,
                targetDepartmentId = authorizedDepartmentId,
                rows = emptyList(),
                missingRequiredColumns = missingCols
            )
        }

        val existingByNumber = existingRoster.associateBy {
            ImportSecurityHasher.normalizeStudentNumber(it.studentNumber)
        }
        val seenInFile = mutableMapOf<String, Int>()
        val analyzed = ArrayList<AnalyzedStudentImportRow>(spreadsheet.rows.size)

        spreadsheet.rows.forEach { row ->
            fun cell(key: String): String {
                val idx = headerMap[key] ?: return ""
                return row.cells.getOrElse(idx) { "" }.trim()
            }

            val rawStudentNo = cell("studentNumber")
            val normStudentNo = ImportSecurityHasher.normalizeStudentNumber(rawStudentNo)
            val rawName = cell("fullName")
            val rawDept = cell("department")
            val rawMajor = cell("major")
            val rawGroup = cell("group")
            val rawYear = cell("academicYear")
            val rawEmail = cell("universityEmail").lowercase(Locale.ROOT)
            val rawCode = cell("activationCode").trim()

            val errors = mutableListOf<String>()

            if (normStudentNo.length < 3 || normStudentNo.length > 30 || !STUDENT_NO_ID_REGEX.matches(normStudentNo)) {
                errors.add("الرقم الجامعي فارغ أو يحتوي رموزًا غير صالحة (المسموح: حروف إنجليزية وأرقام و - و _)")
            }
            if (rawName.length < 2 || rawName.length > 100) {
                errors.add("اسم الطالب مطلوب (حرفان على الأقل)")
            }

            val matchedDept = AcademicLookupHelper.resolveDepartment(rawDept, departments)
            if (matchedDept == null) {
                errors.add("القسم «${rawDept.ifBlank { "-" }}» غير معرف في النظام")
            } else {
                val isAuthorized = actor.canManageDepartment(matchedDept.id) &&
                    (authorizedDepartmentId.isBlank() || actor.isSystemAdmin || matchedDept.id == authorizedDepartmentId)
                if (!isAuthorized) {
                    errors.add("لا يُسمح باستيراد طلاب لقسم غير مصرح لك بإدارته (${matchedDept.nameAr})")
                }
            }

            val matchedMajor = if (matchedDept != null) {
                AcademicLookupHelper.resolveMajor(rawMajor, matchedDept.id, majors)
            } else null
            if (matchedDept != null && matchedMajor == null) {
                errors.add("التخصص «${rawMajor.ifBlank { "-" }}» لا يتبع قسم ${matchedDept.nameAr}")
            }

            val matchedGroup = if (matchedDept != null) {
                AcademicLookupHelper.resolveStudyGroup(rawGroup, matchedDept.id, matchedMajor?.id.orEmpty(), groups)
            } else null
            if (matchedDept != null && matchedGroup == null) {
                errors.add("المجموعة «${rawGroup.ifBlank { "-" }}» غير موجودة ضمن مجموعات القسم")
            }

            val parsedYear = AcademicLookupHelper.parseAcademicYear(rawYear)
            if (parsedYear == null || parsedYear == AcademicYear.ALL) {
                errors.add("السنة الدراسية «${rawYear.ifBlank { "-" }}» غير صالحة (يجب تحديد سنة من 1 إلى 5)")
            }

            if (rawEmail.isNotBlank() && !EMAIL_REGEX.matches(rawEmail)) {
                errors.add("صيغة البريد الجامعي غير صالحة ($rawEmail)")
            }

            val firstSeenRow = if (normStudentNo.isNotBlank()) seenInFile[normStudentNo] else null
            if (firstSeenRow != null) {
                analyzed.add(
                    AnalyzedStudentImportRow(
                        rowNumber = row.rowNumber,
                        rawStudentNumber = normStudentNo,
                        rawFullName = rawName,
                        rawDepartment = rawDept,
                        rawMajor = rawMajor,
                        rawGroup = rawGroup,
                        rawAcademicYear = rawYear,
                        rawEmail = rawEmail,
                        status = StudentImportRowStatus.DUPLICATE_IN_FILE,
                        errors = listOf("رقم جامعي مكرر داخل الملف (سبق ظهوره في الصف $firstSeenRow)") + errors
                    )
                )
                return@forEach
            }
            if (normStudentNo.isNotBlank()) {
                seenInFile[normStudentNo] = row.rowNumber
            }

            if (errors.isNotEmpty() || matchedDept == null || matchedMajor == null || matchedGroup == null || parsedYear == null) {
                analyzed.add(
                    AnalyzedStudentImportRow(
                        rowNumber = row.rowNumber,
                        rawStudentNumber = normStudentNo.ifBlank { rawStudentNo },
                        rawFullName = rawName,
                        rawDepartment = rawDept,
                        rawMajor = rawMajor,
                        rawGroup = rawGroup,
                        rawAcademicYear = rawYear,
                        rawEmail = rawEmail,
                        status = StudentImportRowStatus.ERROR,
                        errors = errors
                    )
                )
                return@forEach
            }

            val existing = existingByNumber[normStudentNo]
            val effectiveCode = when {
                rawCode.isNotBlank() -> rawCode
                existing != null && existing.activationCodeSha256.isNotBlank() -> ""
                else -> generateDeterministicFallbackCode(normStudentNo)
            }
            val codeHash = if (effectiveCode.isNotBlank()) {
                ImportSecurityHasher.buildActivationTicketKey(normStudentNo, effectiveCode)
            } else {
                existing?.activationCodeSha256.orEmpty()
            }

            val entry = StudentRosterEntry(
                studentNumber = normStudentNo,
                fullName = rawName,
                collegeId = matchedDept.collegeId,
                departmentId = matchedDept.id,
                majorId = matchedMajor.id,
                groupId = matchedGroup.id,
                academicYear = parsedYear,
                universityEmail = rawEmail,
                activationCodeSha256 = codeHash,
                boundUid = existing?.boundUid.orEmpty(),
                verificationMethod = existing?.verificationMethod ?: StudentVerificationMethod.NONE,
                importBatchId = "",
                active = true,
                updatedAtMillis = System.currentTimeMillis()
            )

            if (existing == null) {
                analyzed.add(
                    AnalyzedStudentImportRow(
                        rowNumber = row.rowNumber,
                        rawStudentNumber = normStudentNo,
                        rawFullName = rawName,
                        rawDepartment = matchedDept.nameAr,
                        rawMajor = matchedMajor.nameAr,
                        rawGroup = matchedGroup.nameAr,
                        rawAcademicYear = parsedYear.arabicLabel,
                        rawEmail = rawEmail,
                        resolvedEntry = entry,
                        plainActivationCode = effectiveCode,
                        status = StudentImportRowStatus.NEW,
                        diffSummary = "سيُضاف سجل جديد للطالب في ${matchedDept.nameAr} / ${matchedGroup.nameAr}"
                    )
                )
            } else {
                val changes = buildList {
                    if (existing.fullName != entry.fullName) add("الاسم: ${existing.fullName} -> ${entry.fullName}")
                    if (existing.departmentId != entry.departmentId) add("القسم: ${existing.departmentId} -> ${entry.departmentId}")
                    if (existing.majorId != entry.majorId) add("التخصص: ${existing.majorId} -> ${entry.majorId}")
                    if (existing.groupId != entry.groupId) add("المجموعة: ${existing.groupId} -> ${entry.groupId}")
                    if (existing.academicYear != entry.academicYear) add("السنة: ${existing.academicYear.arabicLabel} -> ${entry.academicYear.arabicLabel}")
                    if (existing.universityEmail != entry.universityEmail && entry.universityEmail.isNotBlank()) {
                        add("البريد: ${existing.universityEmail.ifBlank { "-" }} -> ${entry.universityEmail}")
                    }
                    if (rawCode.isNotBlank() && existing.activationCodeSha256 != codeHash) {
                        add("تحديث رمز التفعيل")
                    }
                }

                when {
                    changes.isEmpty() -> analyzed.add(
                        AnalyzedStudentImportRow(
                            rowNumber = row.rowNumber,
                            rawStudentNumber = normStudentNo,
                            rawFullName = rawName,
                            rawDepartment = matchedDept.nameAr,
                            rawMajor = matchedMajor.nameAr,
                            rawGroup = matchedGroup.nameAr,
                            rawAcademicYear = parsedYear.arabicLabel,
                            rawEmail = rawEmail,
                            resolvedEntry = entry,
                            status = StudentImportRowStatus.UNCHANGED,
                            diffSummary = "السجل مطابق تمامًا للبيانات المحفوظة"
                        )
                    )
                    existing.boundUid.isNotBlank() -> analyzed.add(
                        AnalyzedStudentImportRow(
                            rowNumber = row.rowNumber,
                            rawStudentNumber = normStudentNo,
                            rawFullName = rawName,
                            rawDepartment = matchedDept.nameAr,
                            rawMajor = matchedMajor.nameAr,
                            rawGroup = matchedGroup.nameAr,
                            rawAcademicYear = parsedYear.arabicLabel,
                            rawEmail = rawEmail,
                            resolvedEntry = existing,
                            existingEntry = existing,
                            status = StudentImportRowStatus.CONFLICT_BOUND,
                            errors = listOf("الطالب مرتبط بالفعل بحساب موثق؛ يتطلب تغيير انتمائه مراجعة أو طلب تغيير: ${changes.joinToString("، ")}"),
                            diffSummary = changes.joinToString(" | ")
                        )
                    )
                    else -> analyzed.add(
                        AnalyzedStudentImportRow(
                            rowNumber = row.rowNumber,
                            rawStudentNumber = normStudentNo,
                            rawFullName = rawName,
                            rawDepartment = matchedDept.nameAr,
                            rawMajor = matchedMajor.nameAr,
                            rawGroup = matchedGroup.nameAr,
                            rawAcademicYear = parsedYear.arabicLabel,
                            rawEmail = rawEmail,
                            resolvedEntry = entry,
                            existingEntry = existing,
                            plainActivationCode = effectiveCode,
                            status = StudentImportRowStatus.UPDATE_PROPOSED,
                            diffSummary = changes.joinToString(" | ")
                        )
                    )
                }
            }
        }

        return StudentRosterImportAnalysis(
            fileName = spreadsheet.fileName,
            formatLabel = spreadsheet.formatLabel,
            sheetName = spreadsheet.sheetName,
            targetDepartmentId = authorizedDepartmentId,
            rows = analyzed
        )
    }

    private fun generateDeterministicFallbackCode(studentNumber: String): String {
        val hex = ImportSecurityHasher.sha256Hex("ACT:$studentNumber").take(6).uppercase(Locale.ROOT)
        return "U-$hex"
    }

    private fun mapHeaders(headers: List<String>): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        headers.forEachIndexed { idx, raw ->
            val key = AcademicLookupHelper.normalizeHeaderToken(raw)
            when (key) {
                "الرقم الجامعي", "رقم الطالب", "الرقم الاكاديمي", "student_number", "studentnumber", "student_id", "studentid", "id" ->
                    result.putIfAbsent("studentNumber", idx)
                "اسم الطالب", "الاسم الكامل", "الاسم", "student_name", "studentname", "full_name", "fullname", "name" ->
                    result.putIfAbsent("fullName", idx)
                "القسم", "القسم العلمي", "department", "department_id", "department_code", "dept" ->
                    result.putIfAbsent("department", idx)
                "التخصص", "البرنامج", "البرنامج الاكاديمي", "major", "major_id", "specialization", "program" ->
                    result.putIfAbsent("major", idx)
                "المجموعة", "الشعبة", "المجموعه", "group", "group_id", "study_group", "section" ->
                    result.putIfAbsent("group", idx)
                "السنة الدراسية", "السنة", "المستوى", "المستوى الدراسي", "academic_year", "academicyear", "year", "level" ->
                    result.putIfAbsent("academicYear", idx)
                "البريد الجامعي", "البريد الالكتروني", "البريد", "الايميل", "email", "university_email", "universityemail" ->
                    result.putIfAbsent("universityEmail", idx)
                "رمز التفعيل", "كود التفعيل", "activation_code", "activationcode", "otp", "code" ->
                    result.putIfAbsent("activationCode", idx)
            }
        }
        return result
    }
}
