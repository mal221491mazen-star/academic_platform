package com.example.core.notifications

import com.example.core.model.AcademicPostScope
import com.example.core.model.AcademicYear
import com.example.core.model.NotificationDispatchLog
import com.example.core.model.PostCategory

interface NotificationDispatcher {
    suspend fun createTargetedNotification(
        postId: String,
        title: String,
        body: String,
        category: PostCategory,
        departmentId: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        createdByUid: String,
        scope: AcademicPostScope = AcademicPostScope.DEPARTMENT
    ): Result<String>

    suspend fun recordNotificationDispatchLog(log: NotificationDispatchLog): Result<Unit>
}
