package com.example.core.audit

import androidx.annotation.Keep
import com.example.core.model.AuditLogEntry
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
