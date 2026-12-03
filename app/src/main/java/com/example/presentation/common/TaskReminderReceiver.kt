package com.example.presentation.common

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val taskId = intent.getStringExtra(AcademicNotificationHelper.EXTRA_TASK_ID).orEmpty()
        val taskTitle = intent.getStringExtra(AcademicNotificationHelper.EXTRA_TASK_TITLE).orEmpty()
        val courseName = intent.getStringExtra(AcademicNotificationHelper.EXTRA_COURSE_NAME).orEmpty()
        val dueAtMillis = intent.getLongExtra(AcademicNotificationHelper.EXTRA_TASK_DUE_AT_MILLIS, 0L)

        if (taskId.isBlank() || taskTitle.isBlank()) return
        if (!AcademicNotificationHelper.isTaskRemindersEnabled(context)) return

        AcademicNotificationHelper.showTask24HourNotification(
            context = context,
            taskId = taskId,
            title = taskTitle,
            courseName = courseName,
            dueAtMillis = dueAtMillis
        )
    }
}
