package com.example.data.remote.dto

import androidx.annotation.Keep
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.PostCategory
import com.example.domain.model.TargetedNotification
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class NotificationDto(
    @DocumentId val id: String = "",
    val postId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = PostCategory.ANNOUNCEMENT.name,
    val departmentId: String = "",
    val audienceKey: String = "",
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(isRead: Boolean): TargetedNotification = TargetedNotification(
        id = id,
        postId = postId,
        title = title,
        body = body,
        category = PostCategory.fromRaw(category),
        departmentId = departmentId,
        audienceKey = audienceKey,
        createdByUid = createdByUid,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L,
        isRead = isRead
    )
}

@Keep
@IgnoreExtraProperties
data class AuditLogDto(
    @DocumentId val id: String = "",
    val action: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val departmentId: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): AuditLogEntry = AuditLogEntry(
        id = id,
        action = action,
        actorUid = actorUid,
        actorName = actorName,
        departmentId = departmentId,
        targetType = targetType,
        targetId = targetId,
        summary = summary,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L
    )
}
