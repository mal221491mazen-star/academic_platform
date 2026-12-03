package com.example.data.repository

import com.example.data.remote.dto.UserProfileDto
import com.example.data.util.OperationType
import com.example.data.util.handleFirestoreError
import com.example.data.util.unwrapFirestoreError
import com.example.domain.model.AcademicYear
import com.example.domain.model.UserProfile
import com.example.domain.model.UserRole
import com.example.domain.model.VerificationStatus
import com.example.domain.repository.AuthUserSession
import com.example.domain.repository.UserProfileRepository
import com.example.domain.usecase.SubmitEnrollmentUseCase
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

class FirestoreUserProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : UserProfileRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        UserProfileDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.toDomain()
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.GET, path)
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeDepartmentUsers(departmentId: String): Flow<List<UserProfile>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank() || departmentId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users")
                .whereEqualTo("departmentId", departmentId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfileDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "users")
                    }
                    throw unwrapped
                }
        )
    }

    override fun observeAllUsers(): Flow<List<UserProfile>> = flow {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            db.collection("users")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        UserProfileDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val unwrapped = unwrapFirestoreError(error)
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(unwrapped, OperationType.LIST, "users")
                    }
                    throw unwrapped
                }
        )
    }

    override suspend fun upsertOwnEnrollment(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        collegeId: String,
        departmentId: String,
        majorId: String,
        academicYear: AcademicYear,
        isBootstrappedAdmin: Boolean
    ): Result<Unit> {
        val docPath = "users/${session.uid}"
        return try {
            val uid = requireUserId()
            check(uid == session.uid) { "Signed-in user changed; refusing cross-user write." }
            val userRef = db.collection("users").document(uid)
            val existingSnap = userRef.get().await()

            if (!existingSnap.exists()) {
                val initialRole = if (isBootstrappedAdmin) UserRole.SYSTEM_ADMIN.name else UserRole.STUDENT.name
                val initialStatus = if (isBootstrappedAdmin) VerificationStatus.APPROVED.name else VerificationStatus.PENDING.name
                val initialAssigned = if (isBootstrappedAdmin) listOf(departmentId) else emptyList()
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName,
                        "studentNumber" to studentNumber,
                        "role" to initialRole,
                        "verificationStatus" to initialStatus,
                        "collegeId" to collegeId,
                        "departmentId" to departmentId,
                        "majorId" to majorId,
                        "academicYear" to academicYear.name,
                        "assignedDepartmentIds" to initialAssigned,
                        "notificationsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val current = existingSnap.toObject(UserProfileDto::class.java)?.toDomain()
                val affiliationChanged = current != null && (
                    current.collegeId != collegeId ||
                        current.departmentId != departmentId ||
                        current.majorId != majorId ||
                        current.academicYear != academicYear
                    )
                val targetStatus = if (affiliationChanged && !isBootstrappedAdmin) {
                    VerificationStatus.PENDING.name
                } else {
                    current?.verificationStatus?.name ?: VerificationStatus.PENDING.name
                }
                userRef.update(
                    mapOf(
                        "displayName" to displayName,
                        "studentNumber" to studentNumber,
                        "collegeId" to collegeId,
                        "departmentId" to departmentId,
                        "majorId" to majorId,
                        "academicYear" to academicYear.name,
                        "verificationStatus" to targetStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Store private PII email in owner-isolated subcollection
            if (session.email.isNotBlank()) {
                userRef.collection("private").document("contact").set(
                    mapOf(
                        "email" to session.email,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun ensureBootstrappedAdminProfile(session: AuthUserSession): Result<Unit> {
        if (!session.email.equals(SubmitEnrollmentUseCase.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            return Result.success(Unit)
        }
        val docPath = "users/${session.uid}"
        return try {
            val uid = requireUserId()
            check(uid == session.uid)
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            if (!snap.exists()) {
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to session.displayName.ifBlank { "مشرف النظام" },
                        "studentNumber" to "",
                        "role" to UserRole.SYSTEM_ADMIN.name,
                        "verificationStatus" to VerificationStatus.APPROVED.name,
                        "collegeId" to "col_eng",
                        "departmentId" to "dept_cs",
                        "majorId" to "major_ai",
                        "academicYear" to AcademicYear.ALL.name,
                        "assignedDepartmentIds" to listOf("dept_cs", "dept_is", "dept_ce", "dept_ba"),
                        "notificationsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                userRef.collection("private").document("contact").set(
                    mapOf(
                        "email" to session.email,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateVerificationStatus(
        targetUid: String,
        newStatus: VerificationStatus
    ): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            requireUserId()
            require(targetUid.isNotBlank())
            db.collection("users").document(targetUid).update(
                mapOf(
                    "verificationStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun assignRoleAndDepartments(
        targetUid: String,
        role: UserRole,
        verificationStatus: VerificationStatus,
        assignedDepartmentIds: List<String>
    ): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            requireUserId()
            require(targetUid.isNotBlank())
            db.collection("users").document(targetUid).update(
                mapOf(
                    "role" to role.name,
                    "verificationStatus" to verificationStatus.name,
                    "assignedDepartmentIds" to assignedDepartmentIds,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateNotificationsEnabled(uid: String, enabled: Boolean): Result<Unit> {
        val docPath = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            db.collection("users").document(uid).update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }
}
