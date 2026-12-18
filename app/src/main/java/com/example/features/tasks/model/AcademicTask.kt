package com.example.features.tasks.model

import com.example.core.model.AcademicYear
import com.example.core.model.PostAttachment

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
    val attachments: List<PostAttachment> = emptyList(),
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

object TaskAttachmentPolicy {
    const val MAX_ATTACHMENTS = 5
    const val MAX_ATTACHMENT_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB

    val ALLOWED_MIME_TYPES = setOf(
        "application/pdf",
        "image/png",
        "image/jpeg",
        "image/webp",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "text/plain"
    )

    fun isAllowedMimeType(mimeType: String): Boolean {
        val clean = mimeType.trim().lowercase()
        return clean in ALLOWED_MIME_TYPES || clean.startsWith("image/")
    }

    fun validateAttachments(attachments: List<PostAttachment>): Result<Unit> {
        if (attachments.size > MAX_ATTACHMENTS) {
            return Result.failure(
                IllegalArgumentException("الحد الأقصى للمرفقات هو $MAX_ATTACHMENTS ملفات.")
            )
        }
        for (att in attachments) {
            if (att.fileName.isBlank() || att.fileName.length > 180) {
                return Result.failure(
                    IllegalArgumentException("اسم أحد الملفات المرفقة غير صالح.")
                )
            }
            if (att.sizeBytes > MAX_ATTACHMENT_SIZE_BYTES) {
                return Result.failure(
                    IllegalArgumentException("الملف ${att.fileName} يتجاوز الحد الأقصى المسموح (10 م.ب).")
                )
            }
            if (!isAllowedMimeType(att.mimeType)) {
                return Result.failure(
                    IllegalArgumentException("نوع الملف ${att.fileName} غير مسموح به.")
                )
            }
        }
        return Result.success(Unit)
    }
}
