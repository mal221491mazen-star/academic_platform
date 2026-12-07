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
    val groupId: String = "",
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
        groupId = groupId,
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
    val outcome: String = "SUCCESS",
    val scope: String = "",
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
        outcome = outcome,
        scope = scope,
        createdAtMillis = createdAt?.toDate()?.time ?: 0L
    )
}

@Keep
@IgnoreExtraProperties
data class NotificationDispatchLogDto(
    @DocumentId val id: String = "",
    val notificationId: String = "",
    val postId: String = "",
    val departmentId: String = "",
    val groupId: String = "",
    val audienceKey: String = "",
    val targetedCount: Long = 0L,
    val successCount: Long = 0L,
    val failureCount: Long = 0L,
    val summary: String = "",
    val dispatchedByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toDomain(): com.example.domain.model.NotificationDispatchLog =
        com.example.domain.model.NotificationDispatchLog(
            id = id,
            notificationId = notificationId,
            postId = postId,
            departmentId = departmentId,
            groupId = groupId,
            audienceKey = audienceKey,
            targetedCount = targetedCount.toInt(),
            successCount = successCount.toInt(),
            failureCount = failureCount.toInt(),
            summary = summary,
            dispatchedByUid = dispatchedByUid,
            createdAtMillis = createdAt?.toDate()?.time ?: 0L
        )
}
