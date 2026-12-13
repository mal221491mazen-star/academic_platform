package com.example.data.repository

import com.example.data.remote.dto.AuditLogDto
import com.example.data.remote.dto.NotificationDispatchLogDto
import com.example.data.remote.dto.NotificationDto
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.example.data.util.unwrapFirestoreError
import com.example.domain.model.AuditLogEntry
import com.example.domain.model.NotificationDispatchLog
import com.example.domain.model.PostCategory
import com.example.domain.model.TargetedNotification
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuditLogRepository
import com.example.domain.repository.NotificationRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreNotificationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : NotificationRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeNotificationsForStudent(profile: UserProfile): Flow<List<TargetedNotification>> = flow {
        val uid = auth.currentUser?.uid
        val keys = profile.studentAudienceKeys()
        if (uid.isNullOrBlank() || !profile.isApproved || keys.isEmpty()) {
            emit(emptyList())
            return@flow
        }
        val notificationsFlow = db.collection("notifications")
            .whereIn("audienceKey", keys)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    NotificationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "notifications")
                }
                throw unwrapped
            }
        val readIdsFlow = observeReadNotificationIds(uid)
        emitAll(
            combine(notificationsFlow, readIdsFlow) { dtos, readIds ->
                dtos.map { it.toDomain(isRead = it.id in readIds) }
                    .sortedByDescending { it.createdAtMillis }
            }
        )
    }

    override fun observeDepartmentNotifications(departmentId: String): Flow<List<TargetedNotification>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val deptFlow = db.collection("notifications")
            .whereEqualTo("departmentId", departmentId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    NotificationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "notifications")
                }
                throw unwrapped
            }
        val universityFlow = db.collection("notifications")
            .whereEqualTo("audienceKey", com.example.domain.model.AcademicPost.UNIVERSITY_AUDIENCE_KEY)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    NotificationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (unwrapped is CancellationException) throw unwrapped
                emit(emptyList())
            }
        val readIdsFlow = observeReadNotificationIds(uid)
        emitAll(
            combine(deptFlow, universityFlow, readIdsFlow) { deptDtos, uniDtos, readIds ->
                (deptDtos + uniDtos)
                    .distinctBy { it.id }
                    .map { it.toDomain(isRead = it.id in readIds) }
                    .sortedByDescending { it.createdAtMillis }
            }
        )
    }

    override fun observeAllNotifications(): Flow<List<TargetedNotification>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val notificationsFlow = db.collection("notifications")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    NotificationDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (auth.currentUser?.uid == uid) {
                    handleFirestoreError(unwrapped, OperationType.LIST, "notifications")
                }
                throw unwrapped
            }
        val readIdsFlow = observeReadNotificationIds(uid)
        emitAll(
            combine(notificationsFlow, readIdsFlow) { dtos, readIds ->
                dtos.map { it.toDomain(isRead = it.id in readIds) }
                    .sortedByDescending { it.createdAtMillis }
            }
        )
    }

    override fun observeReadNotificationIds(uid: String): Flow<Set<String>> = flow {
        if (uid.isBlank()) {
            emit(emptySet())
            return@flow
        }
        val path = "users/$uid/read_notifications"
        emitAll(
            db.collection("users").document(uid).collection("read_notifications")
                .snapshots()
                .map { snapshot -> snapshot.documents.map { it.id }.toSet() }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, path)
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeNotificationDispatches(departmentId: String?): Flow<List<NotificationDispatchLog>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (departmentId.isNullOrBlank()) {
            db.collection("notification_dispatches")
        } else {
            db.collection("notification_dispatches").whereEqualTo("departmentId", departmentId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NotificationDispatchLogDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }.sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "notification_dispatches")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun createTargetedNotification(
        postId: String,
        title: String,
        body: String,
        category: PostCategory,
        departmentId: String,
        groupId: String,
        audienceKey: String,
        createdByUid: String
    ): Result<String> = try {
        val uid = requireUserId()
        check(uid == createdByUid)
        val docRef = db.collection("notifications").document()
        docRef.set(
            mapOf(
                "postId" to postId,
                "title" to title.take(180),
                "body" to body.take(400),
                "category" to category.name,
                "departmentId" to departmentId,
                "groupId" to groupId,
                "audienceKey" to audienceKey,
                "createdByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(docRef.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications")
        Result.failure(e)
    }

    override suspend fun recordNotificationDispatchLog(log: NotificationDispatchLog): Result<Unit> = try {
        val uid = requireUserId()
        check(uid == log.dispatchedByUid)
        val docRef = if (log.id.isBlank()) {
            db.collection("notification_dispatches").document()
        } else {
            db.collection("notification_dispatches").document(log.id)
        }
        docRef.set(
            mapOf(
                "notificationId" to log.notificationId,
                "postId" to log.postId,
                "departmentId" to log.departmentId,
                "groupId" to log.groupId,
                "audienceKey" to log.audienceKey,
                "targetedCount" to log.targetedCount.toLong(),
                "successCount" to log.successCount.toLong(),
                "failureCount" to log.failureCount.toLong(),
                "summary" to log.summary.take(400),
                "dispatchedByUid" to uid,
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notification_dispatches")
        Result.failure(e)
    }

    override suspend fun markNotificationRead(uid: String, notificationId: String): Result<Unit> {
        val path = "users/$uid/read_notifications/$notificationId"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            db.collection("users").document(uid)
                .collection("read_notifications").document(notificationId)
                .set(mapOf("readAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}

class FirestoreAuditLogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AuditLogRepository {

    override fun observeAuditLogs(departmentId: String?): Flow<List<AuditLogEntry>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        val query = if (departmentId.isNullOrBlank()) {
            db.collection("audit_logs")
        } else {
            db.collection("audit_logs").whereEqualTo("departmentId", departmentId)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuditLogDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                        .sortedByDescending { it.createdAtMillis }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "audit_logs")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun recordLog(
        action: String,
        actorUid: String,
        actorName: String,
        departmentId: String,
        targetType: String,
        targetId: String,
        summary: String,
        outcome: String,
        scope: String
    ): Result<Unit> = try {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in before writing audit logs.")
        check(uid == actorUid)
        db.collection("audit_logs").document().set(
            mapOf(
                "action" to action.take(60),
                "actorUid" to uid,
                "actorName" to actorName.take(100),
                "departmentId" to departmentId.ifBlank { "SYSTEM" },
                "targetType" to targetType.take(40),
                "targetId" to targetId.take(128),
                "summary" to summary.take(400),
                "outcome" to outcome.take(40),
                "scope" to scope.take(160),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "audit_logs")
        Result.failure(e)
    }
}
