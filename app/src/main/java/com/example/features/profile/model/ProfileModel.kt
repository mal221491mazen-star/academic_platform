package com.example.features.profile.model

import com.example.core.audit.AuditModel
import com.example.core.identity.UserProfileModel
import com.example.core.model.AcademicYear
import com.example.core.model.AffiliationChangeRequest
import com.example.core.model.AffiliationRequestStatus
import com.example.core.model.UserProfile
import com.example.core.notifications.FcmTokenModel
import com.example.core.roster.RosterModel
import com.example.features.auth.model.AuthModel
import kotlinx.coroutines.flow.Flow

interface ProfileModel {
    fun observeMyAffiliationChangeRequests(uid: String): Flow<List<AffiliationChangeRequest>>
    suspend fun updateNotificationsEnabled(uid: String, enabled: Boolean): Result<Unit>
    suspend fun submitAffiliationChangeRequest(
        actor: UserProfile,
        requestedStudentNumber: String,
        requestedCollegeId: String,
        requestedDepartmentId: String,
        requestedMajorId: String,
        requestedGroupId: String,
        requestedAcademicYear: AcademicYear,
        reason: String
    ): Result<String>
    suspend fun signOut(uid: String = ""): Result<Unit>
}

class FirestoreProfileModel(
    private val authModel: AuthModel,
    private val userProfileModel: UserProfileModel,
    private val rosterModel: RosterModel,
    private val auditModel: AuditModel,
    private val fcmTokenModel: FcmTokenModel? = null
) : ProfileModel {

    override fun observeMyAffiliationChangeRequests(uid: String): Flow<List<AffiliationChangeRequest>> =
        rosterModel.observeMyAffiliationChangeRequests(uid)

    override suspend fun updateNotificationsEnabled(uid: String, enabled: Boolean): Result<Unit> {
        val res = userProfileModel.updateNotificationsEnabled(uid, enabled)
        if (res.isSuccess) {
            fcmTokenModel?.syncCurrentDeviceToken(uid, enabled)
        }
        return res
    }

    override suspend fun submitAffiliationChangeRequest(
        actor: UserProfile,
        requestedStudentNumber: String,
        requestedCollegeId: String,
        requestedDepartmentId: String,
        requestedMajorId: String,
        requestedGroupId: String,
        requestedAcademicYear: AcademicYear,
        reason: String
    ): Result<String> {
        val cleanNo = requestedStudentNumber.trim()
        val cleanReason = reason.trim()
        if (cleanNo.length < 3 || cleanNo.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم جامعي صحيح."))
        }
        if (requestedDepartmentId.isBlank() || requestedMajorId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار القسم والتخصص المطلوبين."))
        }
        if (cleanReason.length < 5) {
            return Result.failure(IllegalArgumentException("يرجى كتابة سبب الطلب (5 أحرف على الأقل)."))
        }
        val req = AffiliationChangeRequest(
            id = "",
            uid = actor.uid,
            studentName = actor.displayName,
            currentStudentNumber = actor.studentNumber,
            currentDepartmentId = actor.departmentId,
            requestedStudentNumber = cleanNo,
            requestedCollegeId = requestedCollegeId.ifBlank { actor.collegeId },
            requestedDepartmentId = requestedDepartmentId,
            requestedMajorId = requestedMajorId,
            requestedGroupId = requestedGroupId.trim(),
            requestedAcademicYear = requestedAcademicYear,
            reason = cleanReason,
            status = AffiliationRequestStatus.PENDING
        )
        val res = rosterModel.submitAffiliationChangeRequest(req)
        res.onSuccess { reqId ->
            auditModel.recordLog(
                action = "AFFILIATION_CHANGE_REQUESTED",
                actorUid = actor.uid,
                actorName = actor.displayName,
                departmentId = actor.departmentId,
                targetType = "AFFILIATION_REQUEST",
                targetId = reqId,
                summary = "طلب تعديل انتساب من ${actor.studentNumber} إلى $requestedDepartmentId / $requestedGroupId"
            )
        }
        return res
    }

    override suspend fun signOut(uid: String): Result<Unit> {
        if (uid.isNotBlank()) {
            runCatching { fcmTokenModel?.unregisterCurrentDeviceToken(uid) }
        }
        return authModel.signOut()
    }
}
