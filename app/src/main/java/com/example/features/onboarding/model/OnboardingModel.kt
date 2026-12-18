package com.example.features.onboarding.model

import com.example.core.catalog.CatalogModel
import com.example.core.config.BootstrapConstants
import com.example.core.identity.UserProfileModel
import com.example.core.model.AcademicYear
import com.example.core.model.AuthUserSession
import com.example.core.model.College
import com.example.core.model.Department
import com.example.core.model.Major
import com.example.core.model.RosterClaimOutcome
import com.example.core.model.StudyGroup
import com.example.core.model.UserProfile
import com.example.core.roster.RosterModel
import com.example.core.spreadsheet.ImportSecurityHasher
import com.example.features.auth.model.AuthModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class EnrollmentCatalogData(
    val profile: UserProfile?,
    val colleges: List<College>,
    val departments: List<Department>,
    val majors: List<Major>,
    val studyGroups: List<StudyGroup> = emptyList()
)

class OnboardingModel(
    private val authModel: AuthModel? = null,
    private val userProfileModel: UserProfileModel,
    private val catalogModel: CatalogModel? = null,
    private val rosterModel: RosterModel? = null,
    private val onBootstrapAdminData: suspend (AuthUserSession) -> Unit = {}
) {
    fun observeEnrollmentGate(uid: String): Flow<EnrollmentCatalogData> {
        val catalog = requireNotNull(catalogModel) { "CatalogModel is required to observe enrollment gate." }
        return combine(
            userProfileModel.observeUserProfile(uid),
            catalog.observeColleges(includeInactive = false),
            catalog.observeDepartments(includeInactive = false),
            catalog.observeMajors(includeInactive = false),
            catalog.observeStudyGroups(includeInactive = false)
        ) { profile, colleges, departments, majors, studyGroups ->
            EnrollmentCatalogData(
                profile = profile,
                colleges = colleges,
                departments = departments,
                majors = majors,
                studyGroups = studyGroups
            )
        }
    }

    suspend fun submitEnrollment(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        collegeId: String,
        departmentId: String,
        majorId: String,
        groupId: String = "",
        academicYear: AcademicYear
    ): Result<Unit> {
        val trimmedName = displayName.trim()
        val trimmedStudentNo = studentNumber.trim()
        if (trimmedName.length < 2 || trimmedName.length > 100) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الاسم الكامل (حرفان على الأقل)."))
        }
        if (collegeId.isBlank() || departmentId.isBlank() || majorId.isBlank()) {
            return Result.failure(IllegalArgumentException("يرجى اختيار الكلية والقسم والتخصص من القوائم المعتمدة."))
        }
        if (academicYear == AcademicYear.ALL) {
            return Result.failure(IllegalArgumentException("يرجى تحديد السنة الدراسية."))
        }
        if (trimmedStudentNo.length < 3 || trimmedStudentNo.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال الرقم الجامعي بشكل صحيح."))
        }
        return userProfileModel.upsertOwnEnrollment(
            session = session,
            displayName = trimmedName,
            studentNumber = trimmedStudentNo,
            collegeId = collegeId,
            departmentId = departmentId,
            majorId = majorId,
            groupId = groupId.trim(),
            academicYear = academicYear
        )
    }

    suspend fun claimStudentRoster(
        session: AuthUserSession,
        displayName: String,
        studentNumber: String,
        activationCode: String?
    ): Result<RosterClaimOutcome> {
        val roster = requireNotNull(rosterModel) { "RosterModel is required to claim roster." }
        val cleanNo = ImportSecurityHasher.normalizeDigits(studentNumber).trim()
        if (cleanNo.length < 3 || cleanNo.length > 30) {
            return Result.failure(IllegalArgumentException("يرجى إدخال رقم جامعي صحيح (3 أحرف على الأقل)."))
        }
        return roster.attemptRosterSelfBind(
            session = session,
            displayName = displayName.trim(),
            studentNumber = cleanNo,
            activationCode = activationCode?.trim()
        )
    }

    suspend fun bootstrapAcademicDataIfEligible(session: AuthUserSession) {
        if (session.email.equals(BootstrapConstants.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)) {
            userProfileModel.ensureBootstrappedAdminProfile(session)
            catalogModel?.seedInitialCatalogIfEmpty()
            onBootstrapAdminData(session)
        }
    }

    suspend fun signOut(): Result<Unit> =
        authModel?.signOut() ?: Result.success(Unit)
}
