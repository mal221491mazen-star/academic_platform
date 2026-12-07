package com.example.domain.model

import java.util.Calendar

enum class WeekdayArabic(val arabicLabel: String, val sortOrder: Int) {
    SATURDAY("السبت", 1),
    SUNDAY("الأحد", 2),
    MONDAY("الاثنين", 3),
    TUESDAY("الثلاثاء", 4),
    WEDNESDAY("الأربعاء", 5),
    THURSDAY("الخميس", 6);

    companion object {
        fun fromRaw(raw: String?): WeekdayArabic =
            entries.firstOrNull { it.name == raw } ?: SATURDAY

        fun todayOrSaturday(): WeekdayArabic = when (Calendar.getInstance().get(Calendar.DAY_OF_WEEK)) {
            Calendar.SATURDAY -> SATURDAY
            Calendar.SUNDAY -> SUNDAY
            Calendar.MONDAY -> MONDAY
            Calendar.TUESDAY -> TUESDAY
            Calendar.WEDNESDAY -> WEDNESDAY
            Calendar.THURSDAY -> THURSDAY
            else -> SATURDAY
        }
    }
}

enum class SessionType(val arabicLabel: String) {
    LECTURE("محاضرة"),
    LAB("معمل عملي"),
    TUTORIAL("تمارين");

    companion object {
        fun fromRaw(raw: String?): SessionType =
            entries.firstOrNull { it.name == raw } ?: LECTURE
    }
}

data class CourseScheduleEntry(
    val id: String,
    val collegeId: String,
    val departmentId: String,
    val majorId: String,
    val groupId: String = "",
    val academicYear: AcademicYear,
    val dayOfWeek: WeekdayArabic,
    val startTime: String,
    val endTime: String,
    val courseCode: String,
    val courseName: String,
    val instructorName: String,
    val room: String,
    val sessionType: SessionType,
    val academicTerm: String = "الفصل الحالي",
    val notes: String = "",
    val active: Boolean = true,
    val importBatchId: String = "",
    val createdByUid: String = "",
    val updatedByUid: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)
