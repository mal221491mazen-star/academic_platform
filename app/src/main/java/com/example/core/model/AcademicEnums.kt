package com.example.core.model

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

enum class UserRole(val arabicLabel: String) {
    STUDENT("طالب"),
    FACULTY_MEMBER("عضو هيئة تدريس"),
    DEPARTMENT_HEAD("رئيس قسم"),
    DEAN("عميد"),
    SYSTEM_ADMIN("مشرف نظام");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STUDENT
    }
}

enum class StudentVerificationMethod(val arabicLabel: String) {
    NONE("مراجعة إدارية"),
    EMAIL_MATCH("تطابق البريد الجامعي"),
    ACTIVATION_CODE("رمز تفعيل لمرة واحدة"),
    ADMIN_MANUAL("اعتماد إداري مباشر");

    companion object {
        fun fromRaw(raw: String?): StudentVerificationMethod =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class AffiliationRequestStatus(val arabicLabel: String) {
    PENDING("قيد المراجعة"),
    APPROVED("معتمد"),
    REJECTED("مرفوض");

    companion object {
        fun fromRaw(raw: String?): AffiliationRequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class VerificationStatus(val arabicLabel: String) {
    PENDING("قيد المراجعة"),
    APPROVED("معتمد"),
    REJECTED("مرفوض"),
    SUSPENDED("موقوف");

    companion object {
        fun fromRaw(raw: String?): VerificationStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PostCategory(val arabicLabel: String) {
    ANNOUNCEMENT("إعلان"),
    SCHEDULE("جدول"),
    REGULATION("لائحة"),
    DOCUMENT("مستند"),
    TASK("مهمة");

    companion object {
        fun fromRaw(raw: String?): PostCategory =
            entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

enum class AcademicPostScope(val arabicLabel: String) {
    DEPARTMENT("نطاق القسم"),
    UNIVERSITY("نطاق الجامعة");

    companion object {
        fun fromRaw(raw: String?): AcademicPostScope =
            entries.firstOrNull { it.name == raw } ?: DEPARTMENT
    }
}

enum class RegulationScope(val arabicLabel: String) {
    UNIVERSITY("لائحة جامعة"),
    DEPARTMENT("لائحة قسم");

    companion object {
        fun fromRaw(raw: String?): RegulationScope =
            entries.firstOrNull { it.name == raw } ?: UNIVERSITY
    }
}

enum class AnnouncementType(val arabicLabel: String) {
    GENERAL_NEWS("خبر القسم"),
    ACADEMIC_UPDATE("تحديث أكاديمي"),
    URGENT("عاجل ومهم"),
    EXAM_NOTICE("تعميم اختبارات"),
    EVENT("فعالية ولقاء");

    companion object {
        fun fromRaw(raw: String?): AnnouncementType =
            entries.firstOrNull { it.name == raw } ?: GENERAL_NEWS
    }
}

enum class PostStatus(val arabicLabel: String) {
    DRAFT("مسودة"),
    PUBLISHED("منشور"),
    ARCHIVED("مؤرشف"),
    WITHDRAWN("مسحوب");

    companion object {
        fun fromRaw(raw: String?): PostStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class AcademicYear(val arabicLabel: String) {
    ALL("جميع السنوات"),
    YEAR_1("السنة الأولى"),
    YEAR_2("السنة الثانية"),
    YEAR_3("السنة الثالثة"),
    YEAR_4("السنة الرابعة"),
    YEAR_5("السنة الخامسة");

    companion object {
        val selectableStudentYears: List<AcademicYear> = listOf(YEAR_1, YEAR_2, YEAR_3, YEAR_4, YEAR_5)
        fun fromRaw(raw: String?): AcademicYear =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}
