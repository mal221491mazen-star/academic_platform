package com.example.domain.model

data class PostAttachment(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val urlOrReference: String
) {
    val formattedSize: String
        get() = when {
            sizeBytes <= 0L -> "مرجع مرفق"
            sizeBytes < 1024L -> "$sizeBytes بايت"
            sizeBytes < 1024L * 1024L -> "${sizeBytes / 1024L} ك.ب"
            else -> String.format("%.1f م.ب", sizeBytes / (1024.0 * 1024.0))
        }
}

data class AcademicPost(
    val id: String,
    val title: String,
    val content: String,
    val category: PostCategory,
    val status: PostStatus,
    val collegeId: String,
    val departmentId: String,
    val majorId: String,
    val groupId: String = "",
    val academicYear: AcademicYear,
    val audienceKey: String,
    val scope: AcademicPostScope = AcademicPostScope.DEPARTMENT,
    val courseCode: String = "",
    val isSharedCourse: Boolean = false,
    val dueAtMillis: Long? = null,
    val courseName: String? = null,
    val taskInstructions: String? = null,
    val attachments: List<PostAttachment> = emptyList(),
    val notifyAudience: Boolean = true,
    val pinned: Boolean = false,
    val announcementType: AnnouncementType = AnnouncementType.GENERAL_NEWS,
    val createdByUid: String,
    val createdByName: String,
    val updatedByUid: String,
    val createdAtMillis: Long = 0L,
    val publishedAtMillis: Long? = null,
    val updatedAtMillis: Long = 0L
) {
    companion object {
        const val UNIVERSITY_AUDIENCE_KEY = "UNIVERSITY"
        const val MAX_ATTACHMENT_SIZE_BYTES = 10L * 1024L * 1024L // 10 MB
        const val MAX_ATTACHMENTS = 5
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

        fun buildAudienceKey(
            departmentId: String,
            majorId: String,
            academicYear: AcademicYear,
            groupId: String = "",
            scope: AcademicPostScope = AcademicPostScope.DEPARTMENT
        ): String {
            if (scope == AcademicPostScope.UNIVERSITY) {
                return UNIVERSITY_AUDIENCE_KEY
            }
            val sb = StringBuilder("dept:$departmentId")
            if (majorId.isNotBlank()) {
                sb.append("|major:$majorId")
            }
            if (groupId.isNotBlank()) {
                sb.append("|group:$groupId")
            }
            if (academicYear != AcademicYear.ALL) {
                sb.append("|year:${academicYear.name}")
            }
            return sb.toString()
        }
    }
}
