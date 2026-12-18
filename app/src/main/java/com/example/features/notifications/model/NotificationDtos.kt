package com.example.features.notifications.model

import androidx.annotation.Keep
import com.example.core.model.NotificationDispatchLog
import com.example.core.model.PostCategory
import com.example.core.model.TargetedNotification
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
    fun toDomain(): NotificationDispatchLog = NotificationDispatchLog(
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
