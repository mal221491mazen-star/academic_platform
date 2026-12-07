package com.example.domain.model

data class TargetedNotification(
    val id: String,
    val postId: String,
    val title: String,
    val body: String,
    val category: PostCategory,
    val departmentId: String,
    val groupId: String = "",
    val audienceKey: String,
    val createdByUid: String,
    val createdAtMillis: Long,
    val isRead: Boolean = false
)

data class AuditLogEntry(
    val id: String,
    val action: String,
    val actorUid: String,
    val actorName: String,
    val departmentId: String,
    val targetType: String,
    val targetId: String,
    val summary: String,
    val outcome: String = "SUCCESS",
    val scope: String = "",
    val createdAtMillis: Long
)
