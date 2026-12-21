package com.example.core.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.model.PostCategory
import com.example.core.model.TargetedNotification
import com.example.core.ui.ArabicDateTimeFormatter

data class TaskReminderItem(
    val id: String,
    val title: String,
    val courseName: String,
    val dueAtMillis: Long,
    val active: Boolean,
    val completed: Boolean
)

/**
 * Pure-Kotlin snapshot codec for persisting scheduled 24-hour task reminders
 * without requiring org.json (which is unavailable in plain local JVM tests).
 */
object TaskReminderSnapshotCodec {
    private const val RECORD_SEP = "\u001E"
    private const val FIELD_SEP = "\u001F"
    private const val ESC = "\\"

    private fun escape(raw: String): String =
        raw.replace(ESC, "$ESC$ESC")
            .replace(RECORD_SEP, "${ESC}R")
            .replace(FIELD_SEP, "${ESC}F")

    private fun unescape(raw: String): String {
        val out = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (raw[i + 1]) {
                    '\\' -> out.append('\\')
                    'R' -> out.append(RECORD_SEP)
                    'F' -> out.append(FIELD_SEP)
                    else -> out.append(raw[i + 1])
                }
                i += 2
            } else {
                out.append(ch)
                i += 1
            }
        }
        return out.toString()
    }

    fun pruneActiveUpcoming(
        items: List<TaskReminderItem>,
        nowMillis: Long
    ): List<TaskReminderItem> = items
        .filter { it.id.isNotBlank() && it.active && !it.completed && it.dueAtMillis > nowMillis }
        .distinctBy { it.id }
        .sortedBy { it.dueAtMillis }
        .take(100)

    fun encode(items: List<TaskReminderItem>, nowMillis: Long): String {
        return pruneActiveUpcoming(items, nowMillis).joinToString(RECORD_SEP) { item ->
            listOf(
                escape(item.id),
                escape(item.title),
                escape(item.courseName),
                item.dueAtMillis.toString()
            ).joinToString(FIELD_SEP)
        }
    }

    fun decode(encoded: String?, nowMillis: Long): List<TaskReminderItem> {
        if (encoded.isNullOrBlank()) return emptyList()
        val parsed = encoded.split(RECORD_SEP).mapNotNull { record ->
            if (record.isBlank()) return@mapNotNull null
            val parts = record.split(FIELD_SEP)
            if (parts.size != 4) return@mapNotNull null
            val due = parts[3].toLongOrNull() ?: return@mapNotNull null
            val id = unescape(parts[0])
            if (id.isBlank()) return@mapNotNull null
            TaskReminderItem(
                id = id,
                title = unescape(parts[1]),
                courseName = unescape(parts[2]),
                dueAtMillis = due,
                active = true,
                completed = false
            )
        }
        return pruneActiveUpcoming(parsed, nowMillis)
    }
}

object AcademicNotificationHelper {
    const val CHANNEL_ID = "academic_department_alerts"
    const val TASK_DEADLINE_CHANNEL_ID = "academic_task_deadlines"

    const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
    const val EXTRA_POST_ID = "extra_post_id"
    const val EXTRA_OPEN_TAB = "extra_open_tab"
    const val TAB_TASKS = "TASKS"
    const val TAB_SCHEDULE = "SCHEDULE"
    const val TAB_REGULATIONS = "REGULATIONS"

    const val EXTRA_TASK_ID = "extra_task_id"
    const val EXTRA_TASK_TITLE = "extra_task_title"
    const val EXTRA_COURSE_NAME = "extra_course_name"
    const val EXTRA_TASK_DUE_AT_MILLIS = "extra_task_due_at_millis"

    private const val TASK_REMINDER_PREFS = "academic_task_24h_reminders"
    private const val PREF_TASK_REMINDERS_ENABLED = "task_24h_reminders_enabled"
    private const val PREF_TASK_REMINDER_SNAPSHOTS = "task_24h_reminder_snapshots"
    private const val DISPATCH_PREFS = "academic_dispatched_notifications"
    const val HOURS_24_MS = 24L * 3600L * 1000L

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            val alertsChannel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            manager.createNotificationChannel(alertsChannel)

            val tasksChannel = NotificationChannel(
                TASK_DEADLINE_CHANNEL_ID,
                context.getString(R.string.task_reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.task_reminder_channel_desc)
            }
            manager.createNotificationChannel(tasksChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun hasPromptedNotificationPermission(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return true
        return context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .getBoolean("prompted_perm_$uid", false)
    }

    fun markPromptedNotificationPermission(context: Context, uid: String) {
        if (uid.isBlank()) return
        context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("prompted_perm_$uid", true)
            .apply()
    }

    fun getDispatchedNotificationIds(context: Context, uid: String): Set<String> {
        if (uid.isBlank()) return emptySet()
        return context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .getStringSet("dispatched_ids_$uid", emptySet())
            .orEmpty()
            .toSet()
    }

    fun markNotificationsDispatched(context: Context, uid: String, ids: Collection<String>) {
        if (uid.isBlank() || ids.isEmpty()) return
        val prefs = context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
        val merged = linkedSetOf<String>()
        merged.addAll(prefs.getStringSet("dispatched_ids_$uid", emptySet()).orEmpty())
        merged.addAll(ids.filter { it.isNotBlank() })
        val bounded = if (merged.size > 250) merged.toList().takeLast(250).toSet() else merged
        prefs.edit().putStringSet("dispatched_ids_$uid", bounded).apply()
    }

    fun isUserNotificationsEnabled(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        return context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .getBoolean("notifications_enabled_$uid", true)
    }

    fun setUserNotificationsEnabled(context: Context, uid: String, enabled: Boolean) {
        if (uid.isBlank()) return
        context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean("notifications_enabled_$uid", enabled)
            .apply()
    }

    fun getLastFcmToken(context: Context, uid: String): String? {
        if (uid.isBlank()) return null
        return context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .getString("last_fcm_token_$uid", null)
    }

    fun saveLastFcmToken(context: Context, uid: String, token: String) {
        if (uid.isBlank() || token.isBlank()) return
        context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("last_fcm_token_$uid", token.trim())
            .apply()
    }

    fun clearLastFcmToken(context: Context, uid: String) {
        if (uid.isBlank()) return
        context.getSharedPreferences(DISPATCH_PREFS, Context.MODE_PRIVATE)
            .edit()
            .remove("last_fcm_token_$uid")
            .apply()
    }

    fun isTaskRemindersEnabled(context: Context): Boolean {
        return context.getSharedPreferences(TASK_REMINDER_PREFS, Context.MODE_PRIVATE)
            .getBoolean(PREF_TASK_REMINDERS_ENABLED, true)
    }

    fun setTaskRemindersEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(TASK_REMINDER_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(PREF_TASK_REMINDERS_ENABLED, enabled)
            .apply()
    }

    fun showLocalAlertIfPermitted(context: Context, notification: TargetedNotification): Boolean {
        if (!hasNotificationPermission(context)) return false

        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_NOTIFICATION_ID, notification.id)
            when (notification.category) {
                PostCategory.SCHEDULE -> {
                    putExtra(EXTRA_OPEN_TAB, TAB_SCHEDULE)
                    if (notification.postId.isNotBlank()) putExtra(EXTRA_POST_ID, notification.postId)
                }
                PostCategory.TASK -> {
                    putExtra(EXTRA_TASK_ID, notification.postId)
                    putExtra(EXTRA_POST_ID, notification.postId)
                }
                PostCategory.REGULATION -> {
                    putExtra(EXTRA_OPEN_TAB, TAB_REGULATIONS)
                    if (notification.postId.isNotBlank()) putExtra(EXTRA_POST_ID, notification.postId)
                }
                else -> {
                    putExtra(EXTRA_POST_ID, notification.postId)
                }
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notification.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val titleText = notification.title.ifBlank { notification.category.arabicLabel }
        val bodyText = notification.body.ifBlank { notification.title }

        val publicFallback = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_academic)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("تحديث أكاديمي جديد من القسم")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_academic)
            .setSubText(notification.category.arabicLabel)
            .setContentTitle(titleText)
            .setContentText(bodyText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bodyText))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicFallback)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)

        return runCatching {
            NotificationManagerCompat.from(context).notify(notification.id.hashCode(), builder.build())
            true
        }.getOrDefault(false)
    }

    fun showTask24HourNotification(
        context: Context,
        taskId: String,
        title: String,
        courseName: String,
        dueAtMillis: Long
    ) {
        if (!hasNotificationPermission(context)) return

        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_TASKS)
            putExtra(EXTRA_TASK_ID, taskId)
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            ("open_task_$taskId").hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val dueLabel = ArabicDateTimeFormatter.formatRelativeDue(dueAtMillis)
        val body = buildString {
            append(title)
            if (courseName.isNotBlank()) {
                append(" • ")
                append(courseName)
            }
            append(" (")
            append(dueLabel)
            append(")")
        }

        val publicFallback = NotificationCompat.Builder(context, TASK_DEADLINE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_academic)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("تذكير بموعد تسليم أكاديمي")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()

        val builder = NotificationCompat.Builder(context, TASK_DEADLINE_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification_academic)
            .setContentTitle("تذكير بموعد تسليم خلال 24 ساعة")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicFallback)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)

        runCatching {
            NotificationManagerCompat.from(context).notify(("task_24h_$taskId").hashCode(), builder.build())
        }
    }

    fun sync24HourTaskReminders(
        context: Context,
        tasks: List<TaskReminderItem>,
        enabled: Boolean
    ): Int {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val prefs = context.getSharedPreferences(TASK_REMINDER_PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        var trackedCount = 0

        tasks.forEach { task ->
            val alarmPendingIntent = buildTaskReminderPendingIntent(context, task)
            val shouldTrack = enabled && task.active && !task.completed && task.dueAtMillis > now

            if (!shouldTrack) {
                alarmManager?.cancel(alarmPendingIntent)
                return@forEach
            }

            val triggerAtMillis = task.dueAtMillis - HOURS_24_MS
            if (triggerAtMillis > now) {
                alarmManager?.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    alarmPendingIntent
                )
                trackedCount++
            } else {
                alarmManager?.cancel(alarmPendingIntent)
                trackedCount++
                val dedupeKey = "task_24h_reminded_${task.id}_${task.dueAtMillis}"
                if (hasNotificationPermission(context) && !prefs.getBoolean(dedupeKey, false)) {
                    showTask24HourNotification(
                        context = context,
                        taskId = task.id,
                        title = task.title,
                        courseName = task.courseName,
                        dueAtMillis = task.dueAtMillis
                    )
                    prefs.edit().putBoolean(dedupeKey, true).apply()
                }
            }
        }

        val activeSnapshots = if (enabled) {
            TaskReminderSnapshotCodec.pruneActiveUpcoming(tasks, now)
        } else {
            emptyList()
        }
        prefs.edit()
            .putString(PREF_TASK_REMINDER_SNAPSHOTS, TaskReminderSnapshotCodec.encode(activeSnapshots, now))
            .apply()

        return trackedCount
    }

    fun reschedulePersistedTaskReminders(context: Context): Int {
        if (!isTaskRemindersEnabled(context)) return 0
        val prefs = context.getSharedPreferences(TASK_REMINDER_PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(PREF_TASK_REMINDER_SNAPSHOTS, null)
        val now = System.currentTimeMillis()
        val snapshots = TaskReminderSnapshotCodec.decode(raw, now)
        if (snapshots.isEmpty()) {
            prefs.edit().remove(PREF_TASK_REMINDER_SNAPSHOTS).apply()
            return 0
        }
        return sync24HourTaskReminders(
            context = context,
            tasks = snapshots,
            enabled = true
        )
    }

    fun triggerImmediate24hDeadlineCheck(
        context: Context,
        tasks: List<TaskReminderItem>
    ): Int {
        if (!hasNotificationPermission(context)) return 0
        val now = System.currentTimeMillis()
        val within24h = tasks.filter { task ->
            task.active && !task.completed && task.dueAtMillis in (now + 1L)..(now + HOURS_24_MS)
        }
        within24h.forEach { task ->
            showTask24HourNotification(
                context = context,
                taskId = task.id,
                title = task.title,
                courseName = task.courseName,
                dueAtMillis = task.dueAtMillis
            )
        }
        return within24h.size
    }

    private fun buildTaskReminderPendingIntent(
        context: Context,
        task: TaskReminderItem
    ): PendingIntent {
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            putExtra(EXTRA_TASK_ID, task.id)
            putExtra(EXTRA_TASK_TITLE, task.title)
            putExtra(EXTRA_COURSE_NAME, task.courseName)
            putExtra(EXTRA_TASK_DUE_AT_MILLIS, task.dueAtMillis)
        }
        return PendingIntent.getBroadcast(
            context,
            ("alarm_24h_${task.id}").hashCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
