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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private data class TrustedStaffRoleSnapshot(
    val role: UserRole? = null,
    val active: Boolean = false,
    val assignedDepartmentIds: List<String> = emptyList(),
    val canManageDepartmentHeads: Boolean = false
)

class FirestoreUserProfileRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : UserProfileRepository {

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private suspend fun fetchTrustedClaims(uid: String): Map<String, Any> {
        val currentUser = auth.currentUser ?: return emptyMap()
        if (currentUser.uid != uid) return emptyMap()
        return try {
            currentUser.getIdToken(false).await().claims
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun observeTrustedStaffRole(uid: String): Flow<TrustedStaffRoleSnapshot?> {
        if (auth.currentUser?.uid != uid) return flowOf(null)
        return db.collection("staff_roles").document(uid)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) return@map null
                val active = snap.getBoolean("active") == true
                val roleRaw = snap.getString("role")
                val depts = (snap.get("assignedDepartmentIds") as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val canManageHeads = snap.getBoolean("canManageDepartmentHeads") == true
                TrustedStaffRoleSnapshot(
                    role = UserRole.fromRaw(roleRaw),
                    active = active,
                    assignedDepartmentIds = depts,
                    canManageDepartmentHeads = canManageHeads
                )
            }
            .catch { error ->
                val unwrapped = unwrapFirestoreError(error)
                if (unwrapped is CancellationException) throw unwrapped
                emit(null)
            }
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        if (uid.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$uid"
        val userDocFlow = db.collection("users").document(uid)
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

        val claimsFlow = flow { emit(fetchTrustedClaims(uid)) }
        val staffRoleFlow = observeTrustedStaffRole(uid)

        emitAll(
            combine(userDocFlow, staffRoleFlow, claimsFlow) { baseProfile, staffRole, claims ->
                if (baseProfile == null) return@combine null
                val currentUser = auth.currentUser
                val isCurrentSession = currentUser?.uid == uid
                val hasAdminClaim = isCurrentSession && (
                    claims["admin"] == true ||
                        claims["role"] == UserRole.SYSTEM_ADMIN.name
                    )
                val isVerifiedBootstrapIdentity = isCurrentSession &&
                    currentUser?.isEmailVerified == true &&
                    currentUser.email.equals(SubmitEnrollmentUseCase.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

                val claimAssignedDepts = (claims["assignedDepartmentIds"] as? List<*>)
                    ?.filterIsInstance<String>()
                    ?.filter { it.isNotBlank() }
                    .orEmpty()
                val claimRole = UserRole.fromRaw(claims["role"] as? String)
                val claimCanManageHeads = claims["canManageDepartmentHeads"] == true

                val hasDeanClaim = isCurrentSession &&
                    claimRole == UserRole.DEAN &&
                    claimAssignedDepts.isNotEmpty()
                val hasDeptHeadClaim = isCurrentSession &&
                    claimRole == UserRole.DEPARTMENT_HEAD &&
                    claimAssignedDepts.isNotEmpty()

                when {
                    hasAdminClaim || isVerifiedBootstrapIdentity -> baseProfile.copy(
                        role = UserRole.SYSTEM_ADMIN,
                        verificationStatus = VerificationStatus.APPROVED,
                        canManageDepartmentHeads = true
                    )
                    hasDeanClaim -> baseProfile.copy(
                        role = UserRole.DEAN,
                        verificationStatus = VerificationStatus.APPROVED,
                        assignedDepartmentIds = claimAssignedDepts,
                        canManageDepartmentHeads = claimCanManageHeads
                    )
                    hasDeptHeadClaim -> baseProfile.copy(
                        role = UserRole.DEPARTMENT_HEAD,
                        verificationStatus = VerificationStatus.APPROVED,
                        assignedDepartmentIds = claimAssignedDepts,
                        canManageDepartmentHeads = false
                    )
                    staffRole != null &&
                        staffRole.active &&
                        staffRole.role == UserRole.DEAN &&
                        staffRole.assignedDepartmentIds.isNotEmpty() -> baseProfile.copy(
                        role = UserRole.DEAN,
                        verificationStatus = VerificationStatus.APPROVED,
                        assignedDepartmentIds = staffRole.assignedDepartmentIds,
                        canManageDepartmentHeads = staffRole.canManageDepartmentHeads
                    )
                    staffRole != null &&
                        staffRole.active &&
                        staffRole.role == UserRole.DEPARTMENT_HEAD &&
                        staffRole.assignedDepartmentIds.isNotEmpty() -> baseProfile.copy(
                        role = UserRole.DEPARTMENT_HEAD,
                        verificationStatus = VerificationStatus.APPROVED,
                        assignedDepartmentIds = staffRole.assignedDepartmentIds,
                        canManageDepartmentHeads = false
                    )
                    // Never trust a client-controlled profile field on /users/{uid} to grant admin or staff roles.
                    else -> baseProfile.copy(
                        role = UserRole.STUDENT,
                        assignedDepartmentIds = emptyList(),
                        canManageDepartmentHeads = false
                    )
                }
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
        groupId: String,
        academicYear: AcademicYear
    ): Result<Unit> {
        val docPath = "users/${session.uid}"
        return try {
            val uid = requireUserId()
            check(uid == session.uid) { "Signed-in user changed; refusing cross-user write." }
            val userRef = db.collection("users").document(uid)
            val existingSnap = userRef.get().await()

            if (!existingSnap.exists()) {
                // Client registration ALWAYS starts as STUDENT + PENDING with empty department assignments.
                userRef.set(
                    mapOf(
                        "uid" to uid,
                        "displayName" to displayName,
                        "studentNumber" to studentNumber,
                        "role" to UserRole.STUDENT.name,
                        "verificationStatus" to VerificationStatus.PENDING.name,
                        "collegeId" to collegeId,
                        "departmentId" to departmentId,
                        "majorId" to majorId,
                        "groupId" to groupId,
                        "academicYear" to academicYear.name,
                        "assignedDepartmentIds" to emptyList<String>(),
                        "canManageDepartmentHeads" to false,
                        "rosterBound" to false,
                        "notificationsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val current = existingSnap.toObject(UserProfileDto::class.java)?.toDomain()
                if (current != null && current.isIdentityLockedForStudentEdit()) {
                    return Result.failure(
                        IllegalStateException("بيانات الانتساب المعتمدة أو المرتبطة بكشف الكلية محمية؛ قدّم طلب تعديل إداري لتغييرها.")
                    )
                }
                userRef.update(
                    mapOf(
                        "displayName" to displayName,
                        "studentNumber" to studentNumber,
                        "collegeId" to collegeId,
                        "departmentId" to departmentId,
                        "majorId" to majorId,
                        "groupId" to groupId,
                        "academicYear" to academicYear.name,
                        "verificationStatus" to VerificationStatus.PENDING.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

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
                        "role" to UserRole.STUDENT.name,
                        "verificationStatus" to VerificationStatus.PENDING.name,
                        "collegeId" to "col_eng",
                        "departmentId" to "dept_cs",
                        "majorId" to "major_ai",
                        "groupId" to "",
                        "academicYear" to AcademicYear.ALL.name,
                        "assignedDepartmentIds" to emptyList<String>(),
                        "canManageDepartmentHeads" to false,
                        "rosterBound" to false,
                        "notificationsEnabled" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (session.email.isNotBlank()) {
                    userRef.collection("private").document("contact").set(
                        mapOf(
                            "email" to session.email,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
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

    override suspend fun updateAffiliationByStaff(
        targetUid: String,
        studentNumber: String,
        majorId: String,
        groupId: String,
        academicYear: AcademicYear,
        rosterBound: Boolean
    ): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            requireUserId()
            require(targetUid.isNotBlank())
            db.collection("users").document(targetUid).update(
                mapOf(
                    "verificationStatus" to VerificationStatus.APPROVED.name,
                    "studentNumber" to studentNumber,
                    "majorId" to majorId,
                    "groupId" to groupId,
                    "academicYear" to academicYear.name,
                    "rosterBound" to rosterBound,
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
        assignedDepartmentIds: List<String>,
        canManageDepartmentHeads: Boolean
    ): Result<Unit> {
        val docPath = "users/$targetUid"
        return try {
            val currentUid = requireUserId()
            require(targetUid.isNotBlank())
            require(role != UserRole.SYSTEM_ADMIN) {
                "SYSTEM_ADMIN promotion requires trusted server provisioning."
            }
            val cleanDeptIds = if (role == UserRole.STUDENT) emptyList() else assignedDepartmentIds.distinct()
            val effectiveCanManageHeads = role == UserRole.DEAN && canManageDepartmentHeads
            val batch = db.batch()
            val staffRoleRef = db.collection("staff_roles").document(targetUid)
            if (role == UserRole.DEPARTMENT_HEAD || role == UserRole.DEAN) {
                batch.set(
                    staffRoleRef,
                    mapOf(
                        "uid" to targetUid,
                        "role" to role.name,
                        "assignedDepartmentIds" to cleanDeptIds,
                        "canManageDepartmentHeads" to effectiveCanManageHeads,
                        "active" to true,
                        "assignedByUid" to currentUid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.delete(staffRoleRef)
            }
            batch.update(
                db.collection("users").document(targetUid),
                mapOf(
                    "role" to role.name,
                    "verificationStatus" to verificationStatus.name,
                    "assignedDepartmentIds" to cleanDeptIds,
                    "canManageDepartmentHeads" to effectiveCanManageHeads,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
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
