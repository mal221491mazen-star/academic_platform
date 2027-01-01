package com.example

import android.content.Context
import androidx.credentials.CredentialManager
import com.example.core.audit.AuditModel
import com.example.core.audit.FirestoreAuditModel
import com.example.core.catalog.CatalogModel
import com.example.core.catalog.FirestoreCatalogModel
import com.example.core.config.AcademicFunctionsClient
import com.example.core.config.FirebaseAcademicFunctionsClient
import com.example.core.identity.FirestoreUserProfileModel
import com.example.core.identity.UserProfileModel
import com.example.core.notifications.FcmTokenModel
import com.example.core.notifications.FirestoreFcmTokenModel
import com.example.core.roster.FirestoreRosterModel
import com.example.core.roster.RosterModel
import com.example.core.storage.CloudStorageModel
import com.example.core.storage.FirebaseCloudStorageModel
import com.example.features.announcements.model.AnnouncementsModel
import com.example.features.announcements.model.FirestoreAnnouncementsModel
import com.example.features.auth.model.AuthModel
import com.example.features.auth.model.FirebaseAuthModel
import com.example.features.governance.model.FirestoreGovernanceModel
import com.example.features.governance.model.GovernanceModel
import com.example.features.notifications.model.FirestoreNotificationsModel
import com.example.features.notifications.model.NotificationsModel
import com.example.features.onboarding.model.OnboardingModel
import com.example.features.portal.model.DefaultPortalModel
import com.example.features.portal.model.PortalModel
import com.example.features.profile.model.FirestoreProfileModel
import com.example.features.profile.model.ProfileModel
import com.example.features.regulations.model.FirestoreRegulationsModel
import com.example.features.regulations.model.RegulationsModel
import com.example.features.schedule.model.FirestoreScheduleModel
import com.example.features.schedule.model.ScheduleModel
import com.example.features.tasks.model.FirestoreTasksModel
import com.example.features.tasks.model.TasksModel
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage

class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val credentialManager: CredentialManager by lazy {
        CredentialManager.create(appContext)
    }

    // CRITICAL: Always pass R.string.firestore_database_id (never parameterless getInstance())
    val firestore: FirebaseFirestore by lazy {
        val databaseId = appContext.getString(R.string.firestore_database_id)
        FirebaseFirestore.getInstance(databaseId)
    }

    val firebaseStorage: FirebaseStorage by lazy {
        FirebaseStorage.getInstance()
    }

    val cloudStorageModel: CloudStorageModel by lazy {
        FirebaseCloudStorageModel(appContext = appContext, storage = firebaseStorage)
    }

    val auditModel: AuditModel by lazy {
        FirestoreAuditModel(db = firestore)
    }

    val catalogModel: CatalogModel by lazy {
        FirestoreCatalogModel(db = firestore)
    }

    val academicFunctionsClient: AcademicFunctionsClient by lazy {
        FirebaseAcademicFunctionsClient()
    }

    val userProfileModel: UserProfileModel by lazy {
        FirestoreUserProfileModel(
            db = firestore,
            functionsClient = academicFunctionsClient
        )
    }

    val rosterModel: RosterModel by lazy {
        FirestoreRosterModel(
            db = firestore,
            functionsClient = academicFunctionsClient
        )
    }

    val authModel: AuthModel by lazy {
        FirebaseAuthModel(credentialManager = credentialManager)
    }

    val notificationsModel: NotificationsModel by lazy {
        FirestoreNotificationsModel(db = firestore)
    }

    val announcementsModel: AnnouncementsModel by lazy {
        FirestoreAnnouncementsModel(
            db = firestore,
            auditModel = auditModel,
            notificationDispatcher = notificationsModel,
            cloudStorageModel = cloudStorageModel
        )
    }

    val tasksModel: TasksModel by lazy {
        FirestoreTasksModel(
            db = firestore,
            auditModel = auditModel,
            notificationDispatcher = notificationsModel,
            cloudStorageModel = cloudStorageModel
        )
    }

    val regulationsModel: RegulationsModel by lazy {
        FirestoreRegulationsModel(
            db = firestore,
            auditModel = auditModel,
            cloudStorageModel = cloudStorageModel
        )
    }

    val fcmTokenModel: FcmTokenModel by lazy {
        FirestoreFcmTokenModel(
            appContext = appContext,
            db = firestore
        )
    }

    val profileModel: ProfileModel by lazy {
        FirestoreProfileModel(
            authModel = authModel,
            userProfileModel = userProfileModel,
            rosterModel = rosterModel,
            auditModel = auditModel,
            fcmTokenModel = fcmTokenModel
        )
    }

    val scheduleModel: ScheduleModel by lazy {
        FirestoreScheduleModel(
            db = firestore,
            auditModel = auditModel,
            notificationDispatcher = notificationsModel,
            rosterModel = rosterModel,
            catalogModel = catalogModel,
            publishScheduleAnnouncement = { actor, post ->
                announcementsModel.savePostWithPolicy(
                    actor = actor,
                    existingPost = null,
                    title = post.title,
                    content = post.content,
                    category = post.category,
                    status = post.status,
                    collegeId = post.collegeId,
                    departmentId = post.departmentId,
                    majorId = post.majorId,
                    groupId = post.groupId,
                    academicYear = post.academicYear,
                    dueAtMillis = post.dueAtMillis,
                    courseName = post.courseName,
                    taskInstructions = post.taskInstructions,
                    attachments = post.attachments,
                    notifyAudience = post.notifyAudience,
                    pinned = post.pinned,
                    announcementType = post.announcementType,
                    scope = post.scope,
                    courseCode = post.courseCode,
                    isSharedCourse = post.isSharedCourse
                )
            }
        )
    }

    val onboardingModel: OnboardingModel by lazy {
        OnboardingModel(
            authModel = authModel,
            userProfileModel = userProfileModel,
            catalogModel = catalogModel,
            rosterModel = rosterModel
        )
    }

    suspend fun seedOptionalSamplePortalData(
        actor: com.example.core.model.UserProfile,
        scopedDepartmentId: String?
    ): Result<Unit> {
        val targetDept = if (actor.isSystemAdmin) scopedDepartmentId else actor.assignedDepartmentIds.firstOrNull()
        if (!actor.isSystemAdmin && (targetDept.isNullOrBlank() || !actor.canManageDepartment(targetDept))) {
            return Result.failure(IllegalAccessException("ليست لديك صلاحية تهيئة بيانات نموذجية لهذا القسم."))
        }
        val effectiveDept = if (actor.isSystemAdmin) null else targetDept
        val results = listOf(
            scheduleModel.seedInitialScheduleIfEmpty(actor.uid, effectiveDept),
            announcementsModel.seedInitialAnnouncementsIfEmpty(actor.uid, actor.displayName, effectiveDept),
            regulationsModel.seedInitialRegulationsIfEmpty(actor.uid, effectiveDept),
            tasksModel.seedInitialTasksIfEmpty(actor.uid, actor.displayName, effectiveDept)
        )
        val firstFailure = results.firstOrNull { it.isFailure }?.exceptionOrNull()
        return if (firstFailure != null) Result.failure(firstFailure) else Result.success(Unit)
    }

    val governanceModel: GovernanceModel by lazy {
        FirestoreGovernanceModel(
            userProfileModel = userProfileModel,
            catalogModel = catalogModel,
            rosterModel = rosterModel,
            auditModel = auditModel
        )
    }

    val portalModel: PortalModel by lazy {
        DefaultPortalModel(
            userProfileModel = userProfileModel,
            catalogModel = catalogModel
        )
    }

    val userPreferencesStore: com.example.core.preferences.UserPreferencesStore by lazy {
        com.example.core.preferences.UserPreferencesStore.create(appContext)
    }
}
