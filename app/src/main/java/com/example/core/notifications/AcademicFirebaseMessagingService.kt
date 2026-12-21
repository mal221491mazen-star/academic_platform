package com.example.core.notifications

import android.util.Log
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class AcademicFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (uid.isNullOrBlank()) return
        if (!AcademicNotificationHelper.isUserNotificationsEnabled(applicationContext, uid)) {
            Log.d(TAG, "Skipping FCM token sync because notifications are disabled for user")
            return
        }
        val databaseId = applicationContext.getString(R.string.firestore_database_id)
        val tokenModel = FirestoreFcmTokenModel(
            appContext = applicationContext,
            db = FirebaseFirestore.getInstance(databaseId)
        )
        serviceScope.launch {
            tokenModel.registerToken(uid, token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        if (!uid.isNullOrBlank() &&
            !AcademicNotificationHelper.isUserNotificationsEnabled(applicationContext, uid)
        ) {
            return
        }

        val notification = FcmPayloadHelper.parseNotificationData(
            data = remoteMessage.data,
            fallbackTitle = remoteMessage.notification?.title,
            fallbackBody = remoteMessage.notification?.body,
            fallbackId = remoteMessage.messageId
        ) ?: return

        if (!uid.isNullOrBlank()) {
            val alreadyDispatched = AcademicNotificationHelper.getDispatchedNotificationIds(
                applicationContext,
                uid
            )
            if (notification.id in alreadyDispatched) {
                return
            }
        }

        val displayed = AcademicNotificationHelper.showLocalAlertIfPermitted(
            context = applicationContext,
            notification = notification
        )
        if (displayed && !uid.isNullOrBlank()) {
            AcademicNotificationHelper.markNotificationsDispatched(
                applicationContext,
                uid,
                listOf(notification.id)
            )
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "AcademicFcmService"
    }
}
