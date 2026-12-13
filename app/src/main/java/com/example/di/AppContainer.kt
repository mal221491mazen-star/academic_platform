package com.example.di

import android.content.Context
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.repository.FirebaseAuthRepository
import com.example.data.repository.FirebaseCloudStorageRepository
import com.example.data.repository.FirestoreAuditLogRepository
import com.example.data.repository.FirestoreCatalogRepository
import com.example.data.repository.FirestoreNotificationRepository
import com.example.data.repository.FirestorePostRepository
import com.example.data.repository.FirestoreRegulationRepository
import com.example.data.repository.FirestoreRosterAndImportRepository
import com.example.data.repository.FirestoreScheduleRepository
import com.example.data.repository.FirestoreTaskRepository
import com.example.data.repository.FirestoreUserProfileRepository
import com.example.domain.repository.AcademicCatalogRepository
import com.example.domain.repository.AuditLogRepository
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.CloudStorageRepository
import com.example.domain.repository.NotificationRepository
import com.example.domain.repository.PostRepository
import com.example.domain.repository.RegulationRepository
import com.example.domain.repository.RosterAndImportRepository
import com.example.domain.repository.ScheduleRepository
import com.example.domain.repository.TaskRepository
import com.example.domain.repository.UserProfileRepository
import com.example.domain.usecase.AssignDepartmentRoleUseCase
import com.example.domain.usecase.BootstrapAcademicDataUseCase
import com.example.domain.usecase.ChangePostStatusUseCase
import com.example.domain.usecase.ClaimStudentRosterUseCase
import com.example.domain.usecase.CommitScheduleImportWithNotificationUseCase
import com.example.domain.usecase.CommitStudentRosterImportUseCase
import com.example.domain.usecase.DeleteAcademicTaskUseCase
import com.example.domain.usecase.DeleteCourseScheduleUseCase
import com.example.domain.usecase.DeleteRegulationUseCase
import com.example.domain.usecase.RecordRegulationOpenedUseCase
import com.example.domain.usecase.ReviewAffiliationChangeRequestUseCase
import com.example.domain.usecase.ReviewStudentEnrollmentUseCase
import com.example.domain.usecase.SaveAcademicPostUseCase
import com.example.domain.usecase.SaveAcademicTaskUseCase
import com.example.domain.usecase.SaveCourseScheduleUseCase
import com.example.domain.usecase.SaveRegulationUseCase
import com.example.domain.usecase.SaveStudyGroupUseCase
import com.example.domain.usecase.SubmitAffiliationChangeRequestUseCase
import com.example.domain.usecase.SubmitEnrollmentUseCase
import com.example.domain.usecase.ToggleAnnouncementPinUseCase
import com.example.domain.usecase.ToggleTaskCompletionUseCase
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

    val cloudStorageRepository: CloudStorageRepository by lazy {
        FirebaseCloudStorageRepository(appContext = appContext, storage = firebaseStorage)
    }

    val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(credentialManager = credentialManager)
    }

    val catalogRepository: AcademicCatalogRepository by lazy {
        FirestoreCatalogRepository(db = firestore)
    }

    val userProfileRepository: UserProfileRepository by lazy {
        FirestoreUserProfileRepository(db = firestore)
    }

    val postRepository: PostRepository by lazy {
        FirestorePostRepository(db = firestore)
    }

    val notificationRepository: NotificationRepository by lazy {
        FirestoreNotificationRepository(db = firestore)
    }

    val auditLogRepository: AuditLogRepository by lazy {
        FirestoreAuditLogRepository(db = firestore)
    }

    val scheduleRepository: ScheduleRepository by lazy {
        FirestoreScheduleRepository(db = firestore)
    }

    val regulationRepository: RegulationRepository by lazy {
        FirestoreRegulationRepository(db = firestore)
    }

    val taskRepository: TaskRepository by lazy {
        FirestoreTaskRepository(db = firestore)
    }

    val rosterAndImportRepository: RosterAndImportRepository by lazy {
        FirestoreRosterAndImportRepository(db = firestore)
    }

    val submitEnrollmentUseCase: SubmitEnrollmentUseCase by lazy {
        SubmitEnrollmentUseCase(userProfileRepository)
    }

    val saveAcademicPostUseCase: SaveAcademicPostUseCase by lazy {
        SaveAcademicPostUseCase(postRepository, notificationRepository, auditLogRepository)
    }

    val changePostStatusUseCase: ChangePostStatusUseCase by lazy {
        ChangePostStatusUseCase(postRepository, notificationRepository, auditLogRepository)
    }

    val toggleAnnouncementPinUseCase: ToggleAnnouncementPinUseCase by lazy {
        ToggleAnnouncementPinUseCase(postRepository, auditLogRepository)
    }

    val reviewStudentEnrollmentUseCase: ReviewStudentEnrollmentUseCase by lazy {
        ReviewStudentEnrollmentUseCase(userProfileRepository, auditLogRepository)
    }

    val assignDepartmentRoleUseCase: AssignDepartmentRoleUseCase by lazy {
        AssignDepartmentRoleUseCase(userProfileRepository, auditLogRepository)
    }

    val saveCourseScheduleUseCase: SaveCourseScheduleUseCase by lazy {
        SaveCourseScheduleUseCase(scheduleRepository, auditLogRepository)
    }

    val deleteCourseScheduleUseCase: DeleteCourseScheduleUseCase by lazy {
        DeleteCourseScheduleUseCase(scheduleRepository, auditLogRepository)
    }

    val saveRegulationUseCase: SaveRegulationUseCase by lazy {
        SaveRegulationUseCase(regulationRepository, auditLogRepository)
    }

    val deleteRegulationUseCase: DeleteRegulationUseCase by lazy {
        DeleteRegulationUseCase(regulationRepository, auditLogRepository)
    }

    val recordRegulationOpenedUseCase: RecordRegulationOpenedUseCase by lazy {
        RecordRegulationOpenedUseCase(auditLogRepository)
    }

    val saveAcademicTaskUseCase: SaveAcademicTaskUseCase by lazy {
        SaveAcademicTaskUseCase(taskRepository, auditLogRepository, notificationRepository)
    }

    val deleteAcademicTaskUseCase: DeleteAcademicTaskUseCase by lazy {
        DeleteAcademicTaskUseCase(taskRepository, auditLogRepository)
    }

    val toggleTaskCompletionUseCase: ToggleTaskCompletionUseCase by lazy {
        ToggleTaskCompletionUseCase(taskRepository)
    }

    val saveStudyGroupUseCase: SaveStudyGroupUseCase by lazy {
        SaveStudyGroupUseCase(catalogRepository, auditLogRepository)
    }

    val claimStudentRosterUseCase: ClaimStudentRosterUseCase by lazy {
        ClaimStudentRosterUseCase(rosterAndImportRepository)
    }

    val commitStudentRosterImportUseCase: CommitStudentRosterImportUseCase by lazy {
        CommitStudentRosterImportUseCase(rosterAndImportRepository, auditLogRepository)
    }

    val commitScheduleImportWithNotificationUseCase: CommitScheduleImportWithNotificationUseCase by lazy {
        CommitScheduleImportWithNotificationUseCase(
            scheduleRepository = scheduleRepository,
            rosterRepository = rosterAndImportRepository,
            postRepository = postRepository,
            notificationRepository = notificationRepository,
            auditLogRepository = auditLogRepository
        )
    }

    val submitAffiliationChangeRequestUseCase: SubmitAffiliationChangeRequestUseCase by lazy {
        SubmitAffiliationChangeRequestUseCase(rosterAndImportRepository)
    }

    val reviewAffiliationChangeRequestUseCase: ReviewAffiliationChangeRequestUseCase by lazy {
        ReviewAffiliationChangeRequestUseCase(rosterAndImportRepository, auditLogRepository)
    }

    val bootstrapAcademicDataUseCase: BootstrapAcademicDataUseCase by lazy {
        BootstrapAcademicDataUseCase(
            userProfileRepository = userProfileRepository,
            academicCatalogRepository = catalogRepository,
            scheduleRepository = scheduleRepository,
            postRepository = postRepository,
            regulationRepository = regulationRepository,
            taskRepository = taskRepository
        )
    }
}
