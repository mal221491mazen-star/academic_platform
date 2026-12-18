package com.example.core.audit

import com.example.core.config.OperationType
import com.example.core.config.handleFirestoreError
import com.example.core.config.unwrapFirestoreError
import com.example.core.model.AuditLogEntry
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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface AuditModel {
    fun observeAuditLogs(departmentId: String?): Flow<List<AuditLogEntry>>
    suspend fun recordLog(
        action: String,
        actorUid: String,
        actorName: String,
        departmentId: String,
        targetType: String,
        targetId: String,
        summary: String,
        outcome: String = "SUCCESS",
        scope: String = ""
    ): Result<Unit>
}

class FirestoreAuditModel(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AuditModel {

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
