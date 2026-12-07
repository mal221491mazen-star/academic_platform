package com.example.domain.importer

import com.example.domain.model.AcademicYear
import com.example.domain.model.CourseScheduleEntry
import com.example.domain.model.Department
import com.example.domain.model.Major
import com.example.domain.model.SessionType
import com.example.domain.model.StudyGroup
import com.example.domain.model.UserProfile
import com.example.domain.model.WeekdayArabic
import java.util.Locale

enum class ScheduleImportRowStatus(val arabicLabel: String) {
    NEW("حصة جديدة"),
    UPDATE_PROPOSED("تحديث حصة قائمة"),
    UNCHANGED("مطابقة بدون تغيير"),
    CONFLICT("تعارض زمني / قاعة / مدرس"),
    DUPLICATE_IN_FILE("مكرر داخل الملف"),
    ERROR("خطأ في البيانات")
}

data class ScheduleConflictWarning(
    val typeLabel: String, // "تعارض قاعة" | "تعارض مدرس" | "تعارض مجموعة"
    val message: String
)

data class AnalyzedScheduleImportRow(
    val rowNumber: Int,
    val rawCourseCode: String,
    val rawCourseName: String,
    val rawDepartment: String,
    val rawMajor: String,
    val rawGroup: String,
    val rawAcademicYear: String,
    val rawDay: String,
    val rawStartTime: String,
    val rawEndTime: String,
    val rawInstructor: String,
    val rawRoom: String,
    val rawSessionType: String,
    val rawTerm: String,
    val resolvedEntry: CourseScheduleEntry? = null,
    val matchedExistingId: String? = null,
    val status: ScheduleImportRowStatus,
    val errors: List<String> = emptyList(),
    val conflicts: List<ScheduleConflictWarning> = emptyList(),
    val diffSummary: String = ""
) {
    val isPublishable: Boolean
        get() = resolvedEntry != null &&
            (status == ScheduleImportRowStatus.NEW || status == ScheduleImportRowStatus.UPDATE_PROPOSED)
}

data class ScheduleImportAnalysis(
    val fileName: String,
    val formatLabel: String,
    val sheetName: String,
    val targetDepartmentId: String,
    val rows: List<AnalyzedScheduleImportRow>,
    val missingRequiredColumns: List<String> = emptyList()
) {
    val totalRows: Int get() = rows.size
    val newCount: Int get() = rows.count { it.status == ScheduleImportRowStatus.NEW }
    val updateCount: Int get() = rows.count { it.status == ScheduleImportRowStatus.UPDATE_PROPOSED }
    val unchangedCount: Int get() = rows.count { it.status == ScheduleImportRowStatus.UNCHANGED }
    val conflictCount: Int get() = rows.count { it.status == ScheduleImportRowStatus.CONFLICT }
    val duplicateCount: Int get() = rows.count { it.status == ScheduleImportRowStatus.DUPLICATE_IN_FILE }
    val errorCount: Int get() = rows.count { it.status == ScheduleImportRowStatus.ERROR }
    val publishableEntries: List<AnalyzedScheduleImportRow> get() = rows.filter { it.isPublishable }
}

object ScheduleImportAnalyzer {

    fun analyze(
        spreadsheet: ParsedSpreadsheet,
        actor: UserProfile,
        authorizedDepartmentId: String,
        departments: List<Department>,
        majors: List<Major>,
        groups: List<StudyGroup>,
        existingSchedules: List<CourseScheduleEntry>,
        defaultAcademicTerm: String = "الفصل الحالي"
    ): ScheduleImportAnalysis {
        val headerMap = mapHeaders(spreadsheet.headers)
        val missingCols = mutableListOf<String>()
        if (headerMap["courseCode"] == null) missingCols.add("رمز المقرر")
        if (headerMap["courseName"] == null) missingCols.add("اسم المقرر")
        if (headerMap["department"] == null) missingCols.add("القسم")
        if (headerMap["academicYear"] == null) missingCols.add("السنة الدراسية")
        if (headerMap["dayOfWeek"] == null) missingCols.add("اليوم")
        if (headerMap["startTime"] == null) missingCols.add("وقت البداية")
        if (headerMap["endTime"] == null) missingCols.add("وقت النهاية")
        if (headerMap["room"] == null) missingCols.add("القاعة أو المختبر")

        if (missingCols.isNotEmpty()) {
            return ScheduleImportAnalysis(
                fileName = spreadsheet.fileName,
                formatLabel = spreadsheet.formatLabel,
                sheetName = spreadsheet.sheetName,
                targetDepartmentId = authorizedDepartmentId,
                rows = emptyList(),
                missingRequiredColumns = missingCols
            )
        }

        val pendingEntries = mutableListOf<Pair<Int, CourseScheduleEntry>>()
        val seenSignatures = mutableMapOf<String, Int>()
        val draftRows = ArrayList<AnalyzedScheduleImportRow>(spreadsheet.rows.size)

        spreadsheet.rows.forEach { row ->
            fun cell(key: String): String {
                val idx = headerMap[key] ?: return ""
                return row.cells.getOrElse(idx) { "" }.trim()
            }

            val rawCode = cell("courseCode").uppercase(Locale.ROOT)
            val rawName = cell("courseName")
            val rawDept = cell("department")
            val rawMajor = cell("major")
            val rawGroup = cell("group")
            val rawYear = cell("academicYear")
            val rawDay = cell("dayOfWeek")
            val rawStart = cell("startTime")
            val rawEnd = cell("endTime")
            val rawInstructor = cell("instructorName")
            val rawRoom = cell("room")
            val rawSession = cell("sessionType")
            val rawTerm = cell("academicTerm").ifBlank { defaultAcademicTerm }
            val rawNotes = cell("notes")

            val errors = mutableListOf<String>()
            if (rawCode.isEmpty() || rawCode.length > 30) {
                errors.add("رمز المقرر مطلوب")
            }
            if (rawName.length < 2 || rawName.length > 150) {
                errors.add("اسم المقرر مطلوب (حرفان على الأقل)")
            }

            val matchedDept = StudentRosterImportAnalyzer.resolveDepartment(rawDept, departments)
            if (matchedDept == null) {
                errors.add("القسم «${rawDept.ifBlank { "-" }}» غير معرف")
            } else {
                val authorized = actor.canManageDepartment(matchedDept.id) &&
                    (authorizedDepartmentId.isBlank() || actor.isSystemAdmin || matchedDept.id == authorizedDepartmentId)
                if (!authorized) {
                    errors.add("لا يُسمح باستيراد جدول لقسم غير مصرح لك بإدارته (${matchedDept.nameAr})")
                }
            }

            val isSharedMajor = isSharedToken(rawMajor)
            val matchedMajor = if (matchedDept != null && !isSharedMajor) {
                StudentRosterImportAnalyzer.resolveMajor(rawMajor, matchedDept.id, majors)
            } else null
            if (matchedDept != null && !isSharedMajor && matchedMajor == null) {
                errors.add("التخصص «$rawMajor» لا يتبع قسم ${matchedDept.nameAr}")
            }

            val isSharedGroup = isSharedToken(rawGroup)
            val matchedGroup = if (matchedDept != null && !isSharedGroup) {
                StudentRosterImportAnalyzer.resolveStudyGroup(
                    raw = rawGroup,
                    departmentId = matchedDept.id,
                    majorId = matchedMajor?.id.orEmpty(),
                    groups = groups
                )
            } else null
            if (matchedDept != null && !isSharedGroup && matchedGroup == null) {
                errors.add("المجموعة «$rawGroup» لا تتبع قسم ${matchedDept.nameAr}")
            }

            val parsedYear = StudentRosterImportAnalyzer.parseAcademicYear(rawYear)
            if (parsedYear == null) {
                errors.add("السنة الدراسية «${rawYear.ifBlank { "-" }}» غير صالحة")
            }

            val parsedDay = parseWeekday(rawDay)
            if (parsedDay == null) {
                errors.add("اليوم «${rawDay.ifBlank { "-" }}» غير صالح")
            }

            val startPair = normalizeTime24(rawStart)
            val endPair = normalizeTime24(rawEnd)
            if (startPair == null) {
                errors.add("تنسيق وقت البداية «${rawStart.ifBlank { "-" }}» غير صالح (استخدم HH:mm مثل 08:30)")
            }
            if (endPair == null) {
                errors.add("تنسيق وقت النهاية «${rawEnd.ifBlank { "-" }}» غير صالح (استخدم HH:mm مثل 10:00)")
            }
            if (startPair != null && endPair != null && endPair.second <= startPair.second) {
                errors.add("وقت النهاية (${endPair.first}) يجب أن يكون بعد وقت البداية (${startPair.first})")
            }

            if (rawRoom.isBlank()) {
                errors.add("اسم القاعة أو المختبر مطلوب")
            }

            val parsedSession = parseSessionType(rawSession)
            if (parsedSession == null) {
                errors.add("نوع الجلسة «${rawSession.ifBlank { "-" }}» غير صالح (محاضرة / مختبر / تطبيق)")
            }

            if (errors.isNotEmpty() || matchedDept == null || parsedYear == null || parsedDay == null || startPair == null || endPair == null || parsedSession == null) {
                draftRows.add(
                    AnalyzedScheduleImportRow(
                        rowNumber = row.rowNumber,
                        rawCourseCode = rawCode,
                        rawCourseName = rawName,
                        rawDepartment = rawDept,
                        rawMajor = rawMajor,
                        rawGroup = rawGroup,
                        rawAcademicYear = rawYear,
                        rawDay = rawDay,
                        rawStartTime = rawStart,
                        rawEndTime = rawEnd,
                        rawInstructor = rawInstructor,
                        rawRoom = rawRoom,
                        rawSessionType = rawSession,
                        rawTerm = rawTerm,
                        status = ScheduleImportRowStatus.ERROR,
                        errors = errors
                    )
                )
                return@forEach
            }

            val resolvedGroupId = matchedGroup?.id.orEmpty()
            val resolvedMajorId = matchedMajor?.id.orEmpty()
            val sig = "${matchedDept.id}|$resolvedMajorId|$resolvedGroupId|${parsedYear.name}|${parsedDay.name}|${startPair.first}|${endPair.first}|$rawCode|${parsedSession.name}"
            val firstRow = seenSignatures[sig]
            if (firstRow != null) {
                draftRows.add(
                    AnalyzedScheduleImportRow(
                        rowNumber = row.rowNumber,
                        rawCourseCode = rawCode,
                        rawCourseName = rawName,
                        rawDepartment = matchedDept.nameAr,
                        rawMajor = matchedMajor?.nameAr ?: "مقرر مشترك",
                        rawGroup = matchedGroup?.nameAr ?: "جميع المجموعات",
                        rawAcademicYear = parsedYear.arabicLabel,
                        rawDay = parsedDay.arabicLabel,
                        rawStartTime = startPair.first,
                        rawEndTime = endPair.first,
                        rawInstructor = rawInstructor,
                        rawRoom = rawRoom,
                        rawSessionType = parsedSession.arabicLabel,
                        rawTerm = rawTerm,
                        status = ScheduleImportRowStatus.DUPLICATE_IN_FILE,
                        errors = listOf("صف مكرر داخل الملف (مطابق للصف $firstRow)")
                    )
                )
                return@forEach
            }
            seenSignatures[sig] = row.rowNumber

            val candidate = CourseScheduleEntry(
                id = "",
                collegeId = matchedDept.collegeId,
                departmentId = matchedDept.id,
                majorId = resolvedMajorId,
                groupId = resolvedGroupId,
                academicYear = parsedYear,
                dayOfWeek = parsedDay,
                startTime = startPair.first,
                endTime = endPair.first,
                courseCode = rawCode,
                courseName = rawName,
                instructorName = rawInstructor,
                room = rawRoom,
                sessionType = parsedSession,
                academicTerm = rawTerm,
                notes = rawNotes,
                active = true,
                createdByUid = actor.uid,
                updatedByUid = actor.uid,
                updatedAtMillis = System.currentTimeMillis()
            )
            pendingEntries.add(row.rowNumber to candidate)

            draftRows.add(
                AnalyzedScheduleImportRow(
                    rowNumber = row.rowNumber,
                    rawCourseCode = rawCode,
                    rawCourseName = rawName,
                    rawDepartment = matchedDept.nameAr,
                    rawMajor = matchedMajor?.nameAr ?: "مقرر مشترك",
                    rawGroup = matchedGroup?.nameAr ?: "جميع المجموعات",
                    rawAcademicYear = parsedYear.arabicLabel,
                    rawDay = parsedDay.arabicLabel,
                    rawStartTime = startPair.first,
                    rawEndTime = endPair.first,
                    rawInstructor = rawInstructor,
                    rawRoom = rawRoom,
                    rawSessionType = parsedSession.arabicLabel,
                    rawTerm = rawTerm,
                    resolvedEntry = candidate,
                    status = ScheduleImportRowStatus.NEW
                )
            )
        }

        // Second pass: conflict detection & diffing against existing department schedules
        val finalRows = draftRows.map { item ->
            val candidate = item.resolvedEntry ?: return@map item
            val existingMatch = existingSchedules.firstOrNull { ex ->
                ex.active &&
                    ex.departmentId == candidate.departmentId &&
                    ex.courseCode.equals(candidate.courseCode, ignoreCase = true) &&
                    ex.sessionType == candidate.sessionType &&
                    ex.academicYear == candidate.academicYear &&
                    ex.majorId == candidate.majorId &&
                    ex.groupId == candidate.groupId &&
                    ex.dayOfWeek == candidate.dayOfWeek
            }

            val conflicts = detectConflicts(
                rowNumber = item.rowNumber,
                candidate = candidate,
                ignoreExistingId = existingMatch?.id,
                existingSchedules = existingSchedules,
                pendingEntries = pendingEntries
            )

            if (conflicts.isNotEmpty()) {
                return@map item.copy(
                    matchedExistingId = existingMatch?.id,
                    status = ScheduleImportRowStatus.CONFLICT,
                    conflicts = conflicts,
                    resolvedEntry = existingMatch?.let { candidate.copy(id = it.id) } ?: candidate
                )
            }

            if (existingMatch == null) {
                item.copy(
                    status = ScheduleImportRowStatus.NEW,
                    diffSummary = "إضافة حصة جديدة (${candidate.dayOfWeek.arabicLabel} ${candidate.startTime}-${candidate.endTime})"
                )
            } else {
                val changes = buildList {
                    if (existingMatch.courseName != candidate.courseName) add("الاسم")
                    if (existingMatch.startTime != candidate.startTime || existingMatch.endTime != candidate.endTime) add("الوقت")
                    if (existingMatch.room != candidate.room) add("القاعة: ${existingMatch.room} -> ${candidate.room}")
                    if (existingMatch.instructorName != candidate.instructorName) add("المدرس")
                    if (existingMatch.academicTerm != candidate.academicTerm) add("الفصل")
                }
                if (changes.isEmpty()) {
                    item.copy(
                        matchedExistingId = existingMatch.id,
                        resolvedEntry = candidate.copy(id = existingMatch.id),
                        status = ScheduleImportRowStatus.UNCHANGED,
                        diffSummary = "مطابقة للجدول المنشور حاليًا"
                    )
                } else {
                    item.copy(
                        matchedExistingId = existingMatch.id,
                        resolvedEntry = candidate.copy(id = existingMatch.id),
                        status = ScheduleImportRowStatus.UPDATE_PROPOSED,
                        diffSummary = "تحديث: ${changes.joinToString("، ")}"
                    )
                }
            }
        }

        return ScheduleImportAnalysis(
            fileName = spreadsheet.fileName,
            formatLabel = spreadsheet.formatLabel,
            sheetName = spreadsheet.sheetName,
            targetDepartmentId = authorizedDepartmentId,
            rows = finalRows
        )
    }

    private fun detectConflicts(
        rowNumber: Int,
        candidate: CourseScheduleEntry,
        ignoreExistingId: String?,
        existingSchedules: List<CourseScheduleEntry>,
        pendingEntries: List<Pair<Int, CourseScheduleEntry>>
    ): List<ScheduleConflictWarning> {
        val cStart = normalizeTime24(candidate.startTime)?.second ?: return emptyList()
        val cEnd = normalizeTime24(candidate.endTime)?.second ?: return emptyList()
        val warnings = mutableListOf<ScheduleConflictWarning>()

        fun checkAgainst(other: CourseScheduleEntry, sourceLabel: String) {
            if (other.dayOfWeek != candidate.dayOfWeek) return
            val oStart = normalizeTime24(other.startTime)?.second ?: return
            val oEnd = normalizeTime24(other.endTime)?.second ?: return
            val overlaps = cStart < oEnd && cEnd > oStart
            if (!overlaps) return

            // Room clash
            if (candidate.room.isNotBlank() && candidate.room.equals(other.room, ignoreCase = true)) {
                warnings.add(
                    ScheduleConflictWarning(
                        typeLabel = "تعارض قاعة",
                        message = "القاعة «${candidate.room}» مشغولة مع ${other.courseCode} (${other.startTime}-${other.endTime}) ($sourceLabel)"
                    )
                )
            }

            // Instructor clash
            if (candidate.instructorName.isNotBlank() &&
                other.instructorName.isNotBlank() &&
                candidate.instructorName.equals(other.instructorName, ignoreCase = true)
            ) {
                warnings.add(
                    ScheduleConflictWarning(
                        typeLabel = "تعارض مدرس",
                        message = "المدرس «${candidate.instructorName}» لديه ${other.courseCode} في نفس التوقيت ($sourceLabel)"
                    )
                )
            }

            // Study Group + Year clash within same department & compatible major
            val sameYear = candidate.academicYear == AcademicYear.ALL ||
                other.academicYear == AcademicYear.ALL ||
                candidate.academicYear == other.academicYear
            val sameMajor = candidate.majorId.isBlank() ||
                other.majorId.isBlank() ||
                candidate.majorId == other.majorId
            val sameGroup = candidate.groupId.isBlank() ||
                other.groupId.isBlank() ||
                candidate.groupId == other.groupId
            if (candidate.departmentId == other.departmentId && sameYear && sameMajor && sameGroup) {
                warnings.add(
                    ScheduleConflictWarning(
                        typeLabel = "تعارض مجموعة",
                        message = "المجموعة المستهدفة لديها حصة متزامنة (${other.courseCode} ${other.startTime}-${other.endTime}) ($sourceLabel)"
                    )
                )
            }
        }

        existingSchedules.filter { it.active && it.id != ignoreExistingId }.forEach { existing ->
            checkAgainst(existing, "الجدول الحالي")
        }
        pendingEntries.forEach { (otherRow, other) ->
            if (otherRow != rowNumber) {
                checkAgainst(other, "صف $otherRow في الملف")
            }
        }
        return warnings.distinctBy { it.typeLabel + it.message }
    }

    private fun mapHeaders(headers: List<String>): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        headers.forEachIndexed { idx, raw ->
            val key = StudentRosterImportAnalyzer.normalizeHeaderToken(raw)
            when (key) {
                "رمز المقرر", "كود المقرر", "رمز_المقرر", "course_code", "coursecode", "code" ->
                    result.putIfAbsent("courseCode", idx)
                "اسم المقرر", "المقرر", "اسم المادة", "course_name", "coursename", "subject" ->
                    result.putIfAbsent("courseName", idx)
                "القسم", "القسم العلمي", "department", "department_id", "dept" ->
                    result.putIfAbsent("department", idx)
                "التخصص", "البرنامج", "التخصص / مشترك", "major", "major_id", "program" ->
                    result.putIfAbsent("major", idx)
                "المجموعة", "الشعبة", "group", "group_id", "study_group", "section" ->
                    result.putIfAbsent("group", idx)
                "السنة الدراسية", "السنة", "المستوى", "academic_year", "academicyear", "year", "level" ->
                    result.putIfAbsent("academicYear", idx)
                "اليوم", "يوم الاسبوع", "day", "day_of_week", "dayofweek", "weekday" ->
                    result.putIfAbsent("dayOfWeek", idx)
                "وقت البداية", "من", "البداية", "start_time", "starttime", "start" ->
                    result.putIfAbsent("startTime", idx)
                "وقت النهاية", "الى", "النهاية", "end_time", "endtime", "end" ->
                    result.putIfAbsent("endTime", idx)
                "اسم المدرس", "المدرس", "المحاضر", "استاذ المقرر", "instructor", "instructor_name", "lecturer" ->
                    result.putIfAbsent("instructorName", idx)
                "القاعة", "القاعة او المختبر", "المختبر", "المعمل", "room", "classroom", "lab" ->
                    result.putIfAbsent("room", idx)
                "نوع الجلسة", "نوع الحصة", "النوع", "session_type", "sessiontype", "type" ->
                    result.putIfAbsent("sessionType", idx)
                "الفصل الدراسي", "الفصل", "الفترة الاكاديمية", "academic_term", "term", "semester" ->
                    result.putIfAbsent("academicTerm", idx)
                "ملاحظات", "notes", "note" ->
                    result.putIfAbsent("notes", idx)
            }
        }
        return result
    }

    private fun isSharedToken(raw: String): Boolean {
        val clean = ImportSecurityHasher.normalizeDigits(raw)
            .trim()
            .lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
        return clean.isEmpty() || clean in setOf("مشترك", "عام", "الكل", "all", "shared", "common", "-")
    }

    internal fun parseWeekday(raw: String): WeekdayArabic? {
        val clean = raw.trim().lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("إ", "ا")
            .replace("آ", "ا")
        return when {
            clean in setOf("السبت", "سبت", "saturday", "sat") -> WeekdayArabic.SATURDAY
            clean in setOf("الاحد", "احد", "sunday", "sun") -> WeekdayArabic.SUNDAY
            clean in setOf("الاثنين", "اثنين", "monday", "mon") -> WeekdayArabic.MONDAY
            clean in setOf("الثلاثاء", "ثلاثاء", "tuesday", "tue") -> WeekdayArabic.TUESDAY
            clean in setOf("الاربعاء", "اربعاء", "wednesday", "wed") -> WeekdayArabic.WEDNESDAY
            clean in setOf("الخميس", "خميس", "thursday", "thu") -> WeekdayArabic.THURSDAY
            else -> null
        }
    }

    internal fun parseSessionType(raw: String): SessionType? {
        val clean = raw.trim().lowercase(Locale.ROOT)
            .replace("أ", "ا")
            .replace("ة", "ه")
        if (clean.isEmpty()) return SessionType.LECTURE
        return when {
            clean in setOf("محاضره", "نظري", "lecture", "lec") -> SessionType.LECTURE
            clean in setOf("مختبر", "معمل", "معمل عملي", "عملي", "lab", "laboratory") -> SessionType.LAB
            clean in setOf("تطبيق", "تمارين", "تطبيقات", "سكشن", "tutorial", "tut", "section") -> SessionType.TUTORIAL
            else -> null
        }
    }

    internal fun normalizeTime24(raw: String): Pair<String, Int>? {
        val norm = ImportSecurityHasher.normalizeDigits(raw).trim().lowercase(Locale.ROOT)
        if (norm.isEmpty()) return null
        val isPm = norm.contains("pm") || norm.contains("مساء") || norm.contains("م")
        val isAm = norm.contains("am") || norm.contains("صباح") || norm.contains("ص")
        val stripped = norm.replace(Regex("[^0-9:]"), "")
        val parts = stripped.split(":")
        val hourRaw: Int
        val minuteRaw: Int
        when (parts.size) {
            1 -> {
                hourRaw = parts[0].toIntOrNull() ?: return null
                minuteRaw = 0
            }
            2 -> {
                hourRaw = parts[0].toIntOrNull() ?: return null
                minuteRaw = parts[1].take(2).toIntOrNull() ?: return null
            }
            else -> return null
        }
        var hour = hourRaw
        if (isPm && hour in 1..11) hour += 12
        if (isAm && hour == 12) hour = 0
        if (hour !in 0..23 || minuteRaw !in 0..59) return null
        val formatted = String.format(Locale.US, "%02d:%02d", hour, minuteRaw)
        return formatted to (hour * 60 + minuteRaw)
    }
}
