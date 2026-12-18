package com.example.core.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restores scheduled 24-hour local task deadline reminders after device reboot
 * or app update without requiring a Firestore network round-trip.
 */
class BootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            AcademicNotificationHelper.reschedulePersistedTaskReminders(context.applicationContext)
        }
    }
}
