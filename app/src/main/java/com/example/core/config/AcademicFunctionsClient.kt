package com.example.core.config

import com.example.core.model.AcademicYear
import com.example.core.model.StudentVerificationMethod
import com.example.core.model.UserRole
import com.example.core.model.VerificationStatus
import com.google.firebase.Firebase
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.functions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

/**
 * Pure-Kotlin helper deciding when a callable Cloud Function error means the
 * function has not been deployed yet (safe to fall back to Firestore rules-enforced writes)
 * versus a real authorization/validation error returned by the deployed function.
 */
object FunctionsFallbackPolicy {
    fun isFunctionUnavailable(codeName: String?, message: String?): Boolean {
        val code = codeName?.trim()?.uppercase().orEmpty()
        val msg = message?.trim()?.uppercase().orEmpty()
        return when (code) {
            "UNIMPLEMENTED" -> true
            "NOT_FOUND" -> {
                // Real domain errors from claimStudentRosterEnrollment include descriptive messages
                val isRosterDomainNotFound = msg.contains("ROSTER") || msg.contains("STUDENT")
                !isRosterDomainNotFound
            }
            else -> false
        }
    }
}

data class ClaimRosterServerResult(
    val collegeId: String,
    val departmentId: String,
    val majorId: String,
    val groupId: String,
    val academicYear: AcademicYear,
    val verificationMethod: StudentVerificationMethod
)

sealed interface FunctionsCallResult<out T> {
    data class Success<T>(val value: T) : FunctionsCallResult<T>
    data object Unavailable : FunctionsCallResult<Nothing>
    data class Failure(val error: Throwable, val codeName: String? = null) : FunctionsCallResult<Nothing>
}

interface AcademicFunctionsClient {
    suspend fun bootstrapSystemAdmin(): FunctionsCallResult<Unit>

    suspend fun assignAcademicRole(
        targetUid: String,
        role: UserRole,
        verificationStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        assignedCourseCodes: List<String>,
        canManageDepartmentHeads: Boolean,
        canApproveStudents: Boolean,
        canManageContentAndSchedules: Boolean,
        delegationExpiresAtMillis: Long
    ): FunctionsCallResult<Unit>

    suspend fun claimStudentRosterEnrollment(
        studentNumber: String,
        activationCode: String,
        displayName: String
    ): FunctionsCallResult<ClaimRosterServerResult>
}

class FirebaseAcademicFunctionsClient(
    private val functionsProvider: () -> FirebaseFunctions = {
        Firebase.functions(DEFAULT_REGION)
    }
) : AcademicFunctionsClient {

    override suspend fun bootstrapSystemAdmin(): FunctionsCallResult<Unit> {
        return invokeCallable("bootstrapSystemAdmin", emptyMap<String, Any>()) { Unit }
    }

    override suspend fun assignAcademicRole(
        targetUid: String,
        role: UserRole,
        verificationStatus: VerificationStatus,
        assignedDepartmentIds: List<String>,
        assignedCourseCodes: List<String>,
        canManageDepartmentHeads: Boolean,
        canApproveStudents: Boolean,
        canManageContentAndSchedules: Boolean,
        delegationExpiresAtMillis: Long
    ): FunctionsCallResult<Unit> {
        val payload = hashMapOf<String, Any>(
            "targetUid" to targetUid,
            "role" to role.name,
            "verificationStatus" to verificationStatus.name,
            "assignedDepartmentIds" to assignedDepartmentIds,
            "assignedCourseCodes" to assignedCourseCodes,
            "canManageDepartmentHeads" to canManageDepartmentHeads,
            "canApproveStudents" to canApproveStudents,
            "canManageContentAndSchedules" to canManageContentAndSchedules,
            "delegationExpiresAtMillis" to delegationExpiresAtMillis
        )
        return invokeCallable("assignAcademicRole", payload) { Unit }
    }

    override suspend fun claimStudentRosterEnrollment(
        studentNumber: String,
        activationCode: String,
        displayName: String
    ): FunctionsCallResult<ClaimRosterServerResult> {
        val payload = hashMapOf<String, Any>(
            "studentNumber" to studentNumber,
            "activationCode" to activationCode,
            "displayName" to displayName
        )
        return invokeCallable("claimStudentRosterEnrollment", payload) { raw ->
            val map = raw as? Map<*, *>
                ?: throw IllegalStateException("Unexpected response from claimStudentRosterEnrollment")
            if (map["bound"] != true) {
                throw IllegalStateException("Student roster enrollment was not bound.")
            }
            val methodRaw = map["verificationMethod"] as? String
            val method = runCatching {
                if (methodRaw.isNullOrBlank()) StudentVerificationMethod.ACTIVATION_CODE
                else StudentVerificationMethod.valueOf(methodRaw)
            }.getOrDefault(StudentVerificationMethod.ACTIVATION_CODE)
            ClaimRosterServerResult(
                collegeId = (map["collegeId"] as? String).orEmpty(),
                departmentId = (map["departmentId"] as? String).orEmpty(),
                majorId = (map["majorId"] as? String).orEmpty(),
                groupId = (map["groupId"] as? String).orEmpty(),
                academicYear = AcademicYear.fromRaw(map["academicYear"] as? String),
                verificationMethod = method
            )
        }
    }

    private suspend fun <T> invokeCallable(
        name: String,
        payload: Map<String, Any>,
        mapper: (Any?) -> T
    ): FunctionsCallResult<T> {
        return try {
            val result = functionsProvider()
                .getHttpsCallable(name)
                .call(payload)
                .await()
            FunctionsCallResult.Success(mapper(result.data))
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFunctionsException) {
            if (FunctionsFallbackPolicy.isFunctionUnavailable(e.code.name, e.message)) {
                FunctionsCallResult.Unavailable
            } else {
                FunctionsCallResult.Failure(e, e.code.name)
            }
        } catch (e: Exception) {
            FunctionsCallResult.Failure(e)
        }
    }

    companion object {
        const val DEFAULT_REGION = "us-central1"
    }
}
