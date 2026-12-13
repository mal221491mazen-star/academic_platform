package com.example.data.remote.dto

import androidx.annotation.Keep
import com.example.domain.model.AcademicPost
import com.example.domain.model.AcademicPostScope
import com.example.domain.model.AcademicYear
import com.example.domain.model.AnnouncementType
import com.example.domain.model.PostAttachment
import com.example.domain.model.PostCategory
import com.example.domain.model.PostStatus
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class AttachmentDto(
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val urlOrReference: String = ""
) {
    fun toDomain(): PostAttachment = PostAttachment(
        fileName = fileName,
        mimeType = mimeType,
        sizeBytes = sizeBytes,
        urlOrReference = urlOrReference
    )

    fun toMap(): Map<String, Any> = mapOf(
        "fileName" to fileName,
        "mimeType" to mimeType,
        "sizeBytes" to sizeBytes,
        "urlOrReference" to urlOrReference
    )
}

@Keep
@IgnoreExtraProperties
data class PostDto(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val category: String = PostCategory.ANNOUNCEMENT.name,
    val status: String = PostStatus.DRAFT.name,
    val collegeId: String = "",
    val departmentId: String = "",
    val majorId: String = "",
    val groupId: String = "",
    val academicYear: String = AcademicYear.ALL.name,
    val audienceKey: String = "",
    val scope: String = AcademicPostScope.DEPARTMENT.name,
    val courseCode: String = "",
    val sharedCourse: Boolean = false,
    val dueAtMillis: Long? = null,
    val courseName: String? = null,
    val taskInstructions: String? = null,
    val attachments: List<AttachmentDto> = emptyList(),
    val notifyAudience: Boolean = true,
    val pinned: Boolean = false,
    val announcementType: String = AnnouncementType.GENERAL_NEWS.name,
    val createdByUid: String = "",
    val createdByName: String = "",
    val updatedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val publishedAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toDomain(): AcademicPost = AcademicPost(
        id = id,
        title = title,
        content = content,
        category = PostCategory.fromRaw(category),
        status = PostStatus.fromRaw(status),
        collegeId = collegeId,
        departmentId = departmentId,
        majorId = majorId,
        groupId = groupId,
        academicYear = AcademicYear.fromRaw(academicYear),
        audienceKey = audienceKey,
        scope = AcademicPostScope.fromRaw(scope),
        courseCode = courseCode,
        isSharedCourse = sharedCourse,
        dueAtMillis = dueAtMillis,
        courseName = courseName,
        taskInstructions = taskInstructions,
        attachments = attachments.map { it.toDomain() },
        notifyAudience = notifyAudience,
        pinned = pinned,
        announcementType = AnnouncementType.fromRaw(announcementType),
        createdByUid = createdByUid,
        createdByName = createdByName,
        updatedByUid = updatedByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        publishedAtMillis = publishedAt?.toDate()?.time,
        updatedAtMillis = updatedAt?.toDate()?.time ?: 0L
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun toCreateMap(post: AcademicPost): Map<String, Any> = mapOf(
            "title" to post.title,
            "content" to post.content,
            "category" to post.category.name,
            "status" to post.status.name,
            "collegeId" to post.collegeId,
            "departmentId" to post.departmentId,
            "majorId" to post.majorId,
            "groupId" to post.groupId,
            "academicYear" to post.academicYear.name,
            "audienceKey" to post.audienceKey,
            "scope" to post.scope.name,
            "courseCode" to post.courseCode,
            "sharedCourse" to post.isSharedCourse,
            "dueAtMillis" to post.dueAtMillis,
            "courseName" to post.courseName,
            "taskInstructions" to post.taskInstructions,
            "attachments" to post.attachments.map {
                mapOf(
                    "fileName" to it.fileName,
                    "mimeType" to it.mimeType,
                    "sizeBytes" to it.sizeBytes,
                    "urlOrReference" to it.urlOrReference
                )
            },
            "notifyAudience" to post.notifyAudience,
            "pinned" to post.pinned,
            "announcementType" to post.announcementType.name,
            "createdByUid" to post.createdByUid,
            "createdByName" to post.createdByName,
            "updatedByUid" to post.updatedByUid,
            "createdAt" to FieldValue.serverTimestamp(),
            "publishedAt" to if (post.status == PostStatus.PUBLISHED) FieldValue.serverTimestamp() else null,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        @Suppress("UNCHECKED_CAST")
        fun toUpdateMap(post: AcademicPost): Map<String, Any> = mapOf(
            "title" to post.title,
            "content" to post.content,
            "category" to post.category.name,
            "status" to post.status.name,
            "majorId" to post.majorId,
            "groupId" to post.groupId,
            "academicYear" to post.academicYear.name,
            "audienceKey" to post.audienceKey,
            "courseCode" to post.courseCode,
            "sharedCourse" to post.isSharedCourse,
            "dueAtMillis" to post.dueAtMillis,
            "courseName" to post.courseName,
            "taskInstructions" to post.taskInstructions,
            "attachments" to post.attachments.map {
                mapOf(
                    "fileName" to it.fileName,
                    "mimeType" to it.mimeType,
                    "sizeBytes" to it.sizeBytes,
                    "urlOrReference" to it.urlOrReference
                )
            },
            "notifyAudience" to post.notifyAudience,
            "pinned" to post.pinned,
            "announcementType" to post.announcementType.name,
            "updatedByUid" to post.updatedByUid,
            "publishedAt" to if (post.status == PostStatus.PUBLISHED && post.publishedAtMillis == null) FieldValue.serverTimestamp() else null,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
    }
}
