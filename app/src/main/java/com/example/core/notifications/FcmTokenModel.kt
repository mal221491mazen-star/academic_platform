package com.example.core.notifications

import android.content.Context
import android.util.Log
import com.example.core.model.PostCategory
import com.example.core.model.TargetedNotification
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.security.MessageDigest

/**
 * Pure-Kotlin helper for FCM token validation, deterministic document IDs,
 * and mapping between FCM data payloads and [TargetedNotification] deep links.
 * Safe to unit-test in plain local JVM tests without Android framework stubs.
 */
object FcmPayloadHelper {
    const val MIN_TOKEN_LENGTH = 20
    const val MAX_TOKEN_LENGTH = 512
    const val PLATFORM_ANDROID = "ANDROID"

    const val KEY_CATEGORY = "category"
    const val KEY_DEPARTMENT_ID = "departmentId"
    const val KEY_AUDIENCE_KEY = "audienceKey"
    const val KEY_TITLE = "title"
    const val KEY_BODY = "body"

    fun isValidToken(token: String?): Boolean {
        val clean = token?.trim().orEmpty()
        return clean.length in MIN_TOKEN_LENGTH..MAX_TOKEN_LENGTH &&
            !clean.any { it.isWhitespace() }
    }

    /**
     * Generates a stable Firestore document ID (lowercase SHA-256 hex, 64 chars)
     * matching Firestore valid ID regex `^[a-zA-Z0-9_-]{1,128}$`.
     */
    fun tokenDocumentId(token: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(token.trim().toByteArray(Charsets.UTF_8))
        return digest.joinToString(separator = "") { byte ->
            "%02x".format(byte)
        }
    }

    fun buildOpenTabForCategory(category: PostCategory): String? = when (category) {
        PostCategory.TASK -> AcademicNotificationHelper.TAB_TASKS
        PostCategory.SCHEDULE -> AcademicNotificationHelper.TAB_SCHEDULE
        PostCategory.REGULATION -> AcademicNotificationHelper.TAB_REGULATIONS
        else -> null
    }

    fun buildFcmDataPayload(notification: TargetedNotification): Map<String, String> {
        val map = linkedMapOf(
            AcademicNotificationHelper.EXTRA_NOTIFICATION_ID to notification.id,
            AcademicNotificationHelper.EXTRA_POST_ID to notification.postId,
            KEY_CATEGORY to notification.category.name,
            KEY_DEPARTMENT_ID to notification.departmentId,
            KEY_AUDIENCE_KEY to notification.audienceKey,
            KEY_TITLE to notification.title,
            KEY_BODY to notification.body
        )
        if (notification.category == PostCategory.TASK && notification.postId.isNotBlank()) {
            map[AcademicNotificationHelper.EXTRA_TASK_ID] = notification.postId
        }
        buildOpenTabForCategory(notification.category)?.let { tab ->
            map[AcademicNotificationHelper.EXTRA_OPEN_TAB] = tab
        }
        return map
    }

    fun parseNotificationData(
        data: Map<String, String>,
        fallbackTitle: String? = null,
        fallbackBody: String? = null,
        fallbackId: String? = null
    ): TargetedNotification? {
        val notifId = data[AcademicNotificationHelper.EXTRA_NOTIFICATION_ID]
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: fallbackId?.trim()?.takeIf { it.isNotEmpty() }
            ?: return null

        val rawCategory = data[KEY_CATEGORY]?.trim()
        val category = PostCategory.fromRaw(rawCategory)
        val postId = data[AcademicNotificationHelper.EXTRA_POST_ID]?.trim().orEmpty()
            .ifBlank { data[AcademicNotificationHelper.EXTRA_TASK_ID]?.trim().orEmpty() }

        val title = data[KEY_TITLE]?.trim().orEmpty()
            .ifBlank { fallbackTitle?.trim().orEmpty() }
            .ifBlank { category.arabicLabel }
        val body = data[KEY_BODY]?.trim().orEmpty()
            .ifBlank { fallbackBody?.trim().orEmpty() }
            .ifBlank { title }

        return TargetedNotification(
            id = notifId,
            postId = postId,
            title = title,
            body = body,
            category = category,
            departmentId = data[KEY_DEPARTMENT_ID]?.trim().orEmpty(),
            audienceKey = data[KEY_AUDIENCE_KEY]?.trim().orEmpty(),
            createdByUid = "",
            createdAtMillis = System.currentTimeMillis(),
            isRead = false
        )
    }
}

interface FcmTokenModel {
    suspend fun syncCurrentDeviceToken(uid: String, notificationsEnabled: Boolean): Result<Unit>
    suspend fun registerToken(uid: String, token: String): Result<Unit>
    suspend fun unregisterCurrentDeviceToken(uid: String): Result<Unit>
}

class FirestoreFcmTokenModel(
    private val appContext: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val messagingProvider: () -> FirebaseMessaging = { FirebaseMessaging.getInstance() }
) : FcmTokenModel {

    override suspend fun syncCurrentDeviceToken(
        uid: String,
        notificationsEnabled: Boolean
    ): Result<Unit> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            return Result.success(Unit)
        }
        AcademicNotificationHelper.setUserNotificationsEnabled(appContext, uid, notificationsEnabled)
        return if (notificationsEnabled) {
            try {
                val token = messagingProvider().token.await()
                registerToken(uid, token)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Unable to fetch FCM token", e)
                Result.failure(e)
            }
        } else {
            unregisterCurrentDeviceToken(uid)
        }
    }

    override suspend fun registerToken(uid: String, token: String): Result<Unit> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            return Result.success(Unit)
        }
        val cleanToken = token.trim()
        if (!FcmPayloadHelper.isValidToken(cleanToken)) {
            return Result.failure(IllegalArgumentException("Invalid FCM registration token"))
        }
        val previousToken = AcademicNotificationHelper.getLastFcmToken(appContext, uid)
        return try {
            val tokenCollection = db.collection("users").document(uid).collection("fcm_tokens")
            val docId = FcmPayloadHelper.tokenDocumentId(cleanToken)
            tokenCollection.document(docId).set(
                mapOf(
                    "token" to cleanToken,
                    "platform" to FcmPayloadHelper.PLATFORM_ANDROID,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!previousToken.isNullOrBlank() && previousToken != cleanToken) {
                val oldDocId = FcmPayloadHelper.tokenDocumentId(previousToken)
                runCatching { tokenCollection.document(oldDocId).delete().await() }
            }
            AcademicNotificationHelper.saveLastFcmToken(appContext, uid, cleanToken)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to save FCM token to Firestore", e)
            Result.failure(e)
        }
    }

    override suspend fun unregisterCurrentDeviceToken(uid: String): Result<Unit> {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            return Result.success(Unit)
        }
        return try {
            val tokenToDelete = AcademicNotificationHelper.getLastFcmToken(appContext, uid)
                ?.takeIf { FcmPayloadHelper.isValidToken(it) }
                ?: runCatching { messagingProvider().token.await() }.getOrNull()
                    ?.takeIf { FcmPayloadHelper.isValidToken(it) }

            if (!tokenToDelete.isNullOrBlank()) {
                val docId = FcmPayloadHelper.tokenDocumentId(tokenToDelete)
                db.collection("users").document(uid)
                    .collection("fcm_tokens").document(docId)
                    .delete()
                    .await()
            }
            AcademicNotificationHelper.clearLastFcmToken(appContext, uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete FCM token from Firestore", e)
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "FcmTokenModel"
    }
}
