package com.example.features.schedule.model

import com.example.core.model.AcademicYear
import com.example.core.model.WeekdayArabic

enum class ScheduleChangeType(val arabicLabel: String) {
    MAKEUP_LECTURE("محاضرة تعويضية"),
    TIME_CHANGE("تغيير وقت مؤقت"),
    ROOM_CHANGE("تغيير قاعة مؤقت"),
    CANCELLATION("إلغاء / تأجيل حصة");

    companion object {
        fun fromRaw(raw: String?): ScheduleChangeType =
            entries.firstOrNull { it.name == raw } ?: MAKEUP_LECTURE
    }
}

enum class ScheduleChangeStatus(val arabicLabel: String) {
    DRAFT("مسودة"),
    PUBLISHED("منشورة"),
    CANCELLED("ملغاة"),
    COMPLETED("منتهية");

    companion object {
        fun fromRaw(raw: String?): ScheduleChangeStatus =
            entries.firstOrNull { it.name == raw } ?: PUBLISHED
    }
}

enum class ScheduleDeliveryMode(val arabicLabel: String) {
    IN_PERSON("حضوري في قاعة"),
    ONLINE("عن بُعد (رابط)");

    companion object {
        fun fromRaw(raw: String?): ScheduleDeliveryMode =
            entries.firstOrNull { it.name == raw } ?: IN_PERSON
    }
}

enum class MakeupRelationType(val arabicLabel: String) {
    ADDITIONAL("إضافة لمحاضرة أخرى"),
    REPLACEMENT("بديل عن محاضرة أُلغيت");

    companion object {
        fun fromRaw(raw: String?): MakeupRelationType =
            entries.firstOrNull { it.name == raw } ?: ADDITIONAL
    }
}

data class ScheduleException(
    val id: String = "",
    val collegeId: String,
    val departmentId: String,
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: AcademicYear = AcademicYear.ALL,
    val audienceKey: String,
    val linkedScheduleId: String = "",
    val courseCode: String,
    val courseName: String,
    val instructorName: String = "",
    val changeType: ScheduleChangeType,
    val status: ScheduleChangeStatus = ScheduleChangeStatus.PUBLISHED,
    val deliveryMode: ScheduleDeliveryMode = ScheduleDeliveryMode.IN_PERSON,
    val onlineMeetingUrl: String = "",
    val makeupRelation: MakeupRelationType = MakeupRelationType.ADDITIONAL,
    val eventDateMillis: Long,
    val eventDateLabel: String,
    val dayOfWeek: WeekdayArabic,
    val originalTimeRange: String = "",
    val originalRoom: String = "",
    val newStartTime: String = "",
    val newEndTime: String = "",
    val newRoom: String = "",
    val sessionType: SessionType = SessionType.LECTURE,
    val reason: String = "",
    val notifyAudience: Boolean = true,
    val createdByUid: String = "",
    val createdByName: String = "",
    val updatedByUid: String = "",
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L
)
