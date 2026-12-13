package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.res.ResourcesCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.di.AppContainer
import com.example.di.configureAppCheck
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.example.domain.repository.AuthUserSession
import com.example.presentation.auth.AuthScreen
import com.example.presentation.auth.AuthViewModel
import com.example.presentation.common.AcademicNotificationHelper
import com.example.presentation.common.EmptyAcademicState
import com.example.presentation.common.UiState
import com.example.presentation.main.MainPortalHost
import com.example.presentation.main.MainPortalViewModel
import com.example.presentation.main.PortalTab
import com.example.presentation.onboarding.EnrollmentOnboardingScreen
import com.example.presentation.onboarding.OnboardingViewModel
import com.example.presentation.onboarding.VerificationPendingScreen
import com.example.ui.theme.AcademicPlatformTheme

class MainActivity : ComponentActivity() {

    private lateinit var appContainer: AppContainer
    private var pendingPostId by mutableStateOf<String?>(null)
    private var pendingTaskId by mutableStateOf<String?>(null)
    private var pendingNotificationId by mutableStateOf<String?>(null)
    private var pendingTab by mutableStateOf<PortalTab?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )
        appContainer = AppContainer(applicationContext)
        AcademicNotificationHelper.ensureChannel(applicationContext)
        handleNotificationIntent(intent)

        setContent {
            AcademicPlatformTheme {
                AppNavigation(
                    appContainer = appContainer,
                    pendingPostId = pendingPostId,
                    onConsumedPendingPost = { pendingPostId = null },
                    pendingTaskId = pendingTaskId,
                    onConsumedPendingTask = { pendingTaskId = null },
                    pendingNotificationId = pendingNotificationId,
                    onConsumedPendingNotification = { pendingNotificationId = null },
                    pendingTab = pendingTab,
                    onConsumedPendingTab = { pendingTab = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val notificationId = intent?.getStringExtra(AcademicNotificationHelper.EXTRA_NOTIFICATION_ID)
        if (!notificationId.isNullOrBlank()) {
            pendingNotificationId = notificationId
        }
        val taskId = intent?.getStringExtra(AcademicNotificationHelper.EXTRA_TASK_ID)
        if (!taskId.isNullOrBlank()) {
            pendingTaskId = taskId
        }
        val postId = intent?.getStringExtra(AcademicNotificationHelper.EXTRA_POST_ID)
        if (!postId.isNullOrBlank()) {
            pendingPostId = postId
        }
        val tabExtra = intent?.getStringExtra(AcademicNotificationHelper.EXTRA_OPEN_TAB)
        when (tabExtra) {
            AcademicNotificationHelper.TAB_TASKS -> pendingTab = PortalTab.TASKS
            AcademicNotificationHelper.TAB_SCHEDULE -> pendingTab = PortalTab.SCHEDULE
            AcademicNotificationHelper.TAB_REGULATIONS -> pendingTab = PortalTab.REGULATIONS
        }
    }
}

@Composable
private fun AppNavigation(
    appContainer: AppContainer,
    pendingPostId: String?,
    onConsumedPendingPost: () -> Unit,
    pendingTaskId: String?,
    onConsumedPendingTask: () -> Unit,
    pendingNotificationId: String?,
    onConsumedPendingNotification: () -> Unit,
    pendingTab: PortalTab?,
    onConsumedPendingTab: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext
    var isAuthReady by remember { mutableStateOf(false) }
    var initialSession by remember { mutableStateOf<AuthUserSession?>(null) }

    LaunchedEffect(appContainer) {
        initialSession = withContext(Dispatchers.IO) {
            runCatching { ResourcesCompat.getFont(appContext, R.font.cairo) }
            appContainer.credentialManager
            appContainer.firestore
            appContainer.authRepository.currentSession()
        }
        isAuthReady = true
    }

    if (!isAuthReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    val authSession by remember(appContainer) {
        appContainer.authRepository.observeAuthSession()
    }.collectAsStateWithLifecycle(initialValue = initialSession)

    val activeSession = authSession
    if (activeSession == null) {
        val authViewModel: AuthViewModel = viewModel(
            key = "auth_vm",
            factory = viewModelFactory {
                initializer {
                    AuthViewModel(
                        authRepository = appContainer.authRepository,
                        credentialManager = appContainer.credentialManager
                    )
                }
            }
        )
        AuthScreen(viewModel = authViewModel)
    } else {
        key(activeSession.uid) {
            AuthenticatedPortalGate(
                session = activeSession,
                appContainer = appContainer,
                pendingPostId = pendingPostId,
                onConsumedPendingPost = onConsumedPendingPost,
                pendingTaskId = pendingTaskId,
                onConsumedPendingTask = onConsumedPendingTask,
                pendingNotificationId = pendingNotificationId,
                onConsumedPendingNotification = onConsumedPendingNotification,
                pendingTab = pendingTab,
                onConsumedPendingTab = onConsumedPendingTab
            )
        }
    }
}

@Composable
private fun AuthenticatedPortalGate(
    session: AuthUserSession,
    appContainer: AppContainer,
    pendingPostId: String?,
    onConsumedPendingPost: () -> Unit,
    pendingTaskId: String?,
    onConsumedPendingTask: () -> Unit,
    pendingNotificationId: String?,
    onConsumedPendingNotification: () -> Unit,
    pendingTab: PortalTab?,
    onConsumedPendingTab: () -> Unit
) {
    val onboardingViewModel: OnboardingViewModel = viewModel(
        key = "onboarding_${session.uid}",
        factory = viewModelFactory {
            initializer {
                OnboardingViewModel(
                    session = session,
                    authRepository = appContainer.authRepository,
                    userProfileRepository = appContainer.userProfileRepository,
                    catalogRepository = appContainer.catalogRepository,
                    submitEnrollmentUseCase = appContainer.submitEnrollmentUseCase,
                    claimStudentRosterUseCase = appContainer.claimStudentRosterUseCase,
                    bootstrapAcademicDataUseCase = appContainer.bootstrapAcademicDataUseCase
                )
            }
        }
    )

    val gateState by onboardingViewModel.gateState.collectAsStateWithLifecycle()
    val formState by onboardingViewModel.formState.collectAsStateWithLifecycle()

    when (val state = gateState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }
        is UiState.Error -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyAcademicState(
                    icon = Icons.Rounded.ErrorOutline,
                    title = "تعذر الاتصال بقاعدة البيانات",
                    subtitle = state.message
                )
            }
        }
        is UiState.Success -> {
            val profile = state.data.profile
            when {
                profile == null || formState.isEditingAffiliation -> {
                    EnrollmentOnboardingScreen(
                        data = state.data,
                        viewModel = onboardingViewModel,
                        showCancelButton = profile != null,
                        onCancel = { onboardingViewModel.cancelEditingAffiliation() }
                    )
                }
                !profile.isApproved -> {
                    VerificationPendingScreen(
                        profile = profile,
                        catalogData = state.data,
                        onEditAffiliation = { onboardingViewModel.startEditingAffiliation() },
                        onSignOut = { onboardingViewModel.signOut() }
                    )
                }
                else -> {
                    val mainViewModel: MainPortalViewModel = viewModel(
                        key = "portal_${profile.uid}_${profile.role.name}",
                        factory = viewModelFactory {
                            initializer {
                                MainPortalViewModel(
                                    initialProfile = profile,
                                    authRepository = appContainer.authRepository,
                                    catalogRepository = appContainer.catalogRepository,
                                    userProfileRepository = appContainer.userProfileRepository,
                                    postRepository = appContainer.postRepository,
                                    notificationRepository = appContainer.notificationRepository,
                                    auditLogRepository = appContainer.auditLogRepository,
                                    scheduleRepository = appContainer.scheduleRepository,
                                    regulationRepository = appContainer.regulationRepository,
                                    taskRepository = appContainer.taskRepository,
                                    rosterAndImportRepository = appContainer.rosterAndImportRepository,
                                    cloudStorageRepository = appContainer.cloudStorageRepository,
                                    saveAcademicPostUseCase = appContainer.saveAcademicPostUseCase,
                                    changePostStatusUseCase = appContainer.changePostStatusUseCase,
                                    toggleAnnouncementPinUseCase = appContainer.toggleAnnouncementPinUseCase,
                                    reviewStudentEnrollmentUseCase = appContainer.reviewStudentEnrollmentUseCase,
                                    assignDepartmentRoleUseCase = appContainer.assignDepartmentRoleUseCase,
                                    saveCourseScheduleUseCase = appContainer.saveCourseScheduleUseCase,
                                    deleteCourseScheduleUseCase = appContainer.deleteCourseScheduleUseCase,
                                    saveRegulationUseCase = appContainer.saveRegulationUseCase,
                                    deleteRegulationUseCase = appContainer.deleteRegulationUseCase,
                                    saveAcademicTaskUseCase = appContainer.saveAcademicTaskUseCase,
                                    deleteAcademicTaskUseCase = appContainer.deleteAcademicTaskUseCase,
                                    toggleTaskCompletionUseCase = appContainer.toggleTaskCompletionUseCase,
                                    saveStudyGroupUseCase = appContainer.saveStudyGroupUseCase,
                                    commitStudentRosterImportUseCase = appContainer.commitStudentRosterImportUseCase,
                                    commitScheduleImportWithNotificationUseCase = appContainer.commitScheduleImportWithNotificationUseCase,
                                    submitAffiliationChangeRequestUseCase = appContainer.submitAffiliationChangeRequestUseCase,
                                    reviewAffiliationChangeRequestUseCase = appContainer.reviewAffiliationChangeRequestUseCase,
                                    recordRegulationOpenedUseCase = appContainer.recordRegulationOpenedUseCase
                                )
                            }
                        }
                    )
                    MainPortalHost(
                        session = session,
                        viewModel = mainViewModel,
                        initialPostIdToOpen = pendingPostId,
                        onConsumedInitialPost = onConsumedPendingPost,
                        initialTaskIdToOpen = pendingTaskId,
                        onConsumedInitialTask = onConsumedPendingTask,
                        initialNotificationIdToMarkRead = pendingNotificationId,
                        onConsumedInitialNotification = onConsumedPendingNotification,
                        initialTabToOpen = pendingTab,
                        onConsumedInitialTab = onConsumedPendingTab
                    )
                }
            }
        }
    }
}
