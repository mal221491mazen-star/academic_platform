package com.example.domain.model

enum class AcademicTaskType(val arabicLabel: String) {
    ASSIGNMENT("تكليف عملي"),
    PROJECT("مشروع مقرر"),
    QUIZ("اختبار قصير"),
    EXAM("اختبار فصلي"),
    LAB("تقرير معمل"),
    PRESENTATION("عرض تقديمي");

    companion object {
        fun fromRaw(raw: String?): AcademicTaskType =
            entries.firstOrNull { it.name == raw } ?: ASSIGNMENT
    }
}

enum class TaskPriority(val arabicLabel: String) {
    HIGH("أولوية عالية"),
    MEDIUM("أولوية متوسطة"),
    LOW("أولوية عادية");

    companion object {
        fun fromRaw(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

data class AcademicTask(
    val id: String,
    val title: String,
    val description: String,
    val courseCode: String,
    val courseName: String,
    val taskType: AcademicTaskType,
    val priority: TaskPriority,
    val collegeId: String,
    val departmentId: String,
    val majorId: String,
    val groupId: String = "",
    val academicYear: AcademicYear,
    val audienceKey: String,
    val dueAtMillis: Long,
    val points: Int,
    val instructorName: String,
    val submissionMethod: String,
    val active: Boolean = true,
    val createdByUid: String,
    val createdByName: String,
    val createdAtMillis: Long = 0L,
    val updatedAtMillis: Long = 0L,
    val completed: Boolean = false,
    val completedAtMillis: Long? = null
) {
    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean =
        !completed && dueAtMillis in 1 until nowMillis

    fun isUrgent(nowMillis: Long = System.currentTimeMillis()): Boolean =
        !completed && dueAtMillis in nowMillis..(nowMillis + 48L * 3600L * 1000L)
}
