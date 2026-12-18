package com.example.features.schedule.model

import com.example.core.model.AcademicYear
import com.example.core.model.WeekdayArabic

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
