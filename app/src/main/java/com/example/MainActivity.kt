package com.example

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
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
import com.example.core.config.configureAppCheck
import com.example.core.model.AuthUserSession
import com.example.core.mvc.UiState
import com.example.core.mvc.rememberMvcController
import com.example.core.notifications.AcademicNotificationHelper
import com.example.core.preferences.ThemePreference
import com.example.core.preferences.UserPreferencesState
import com.example.core.ui.EmptyAcademicState
import com.example.core.ui.PortalTab
import com.example.core.ui.theme.AcademicPlatformTheme
import com.example.features.auth.controller.AuthController
import com.example.features.auth.view.AuthScreen
import com.example.features.onboarding.controller.OnboardingController
import com.example.features.onboarding.view.EnrollmentOnboardingScreen
import com.example.features.onboarding.view.VerificationPendingScreen
import com.example.features.portal.view.MainPortalHost
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
            val preferences by remember(appContainer) {
                appContainer.userPreferencesStore.observePreferences()
            }.collectAsStateWithLifecycle(initialValue = UserPreferencesState())
            val systemDark = isSystemInDarkTheme()
            val isDarkTheme = when (preferences.themePreference) {
                ThemePreference.SYSTEM -> systemDark
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }
            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }
            AcademicPlatformTheme(
                themePreference = preferences.themePreference,
                darkTheme = isDarkTheme
            ) {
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
            appContainer.authModel.currentSession()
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
        appContainer.authModel.observeAuthSession()
    }.collectAsStateWithLifecycle(initialValue = initialSession)

    val activeSession = authSession
    if (activeSession == null) {
        val authController = rememberMvcController("auth_ctrl") {
            AuthController(
                authModel = appContainer.authModel,
                credentialManager = appContainer.credentialManager
            )
        }
        AuthScreen(controller = authController)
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
    val onboardingController = rememberMvcController("onboarding_${session.uid}") {
        OnboardingController(
            session = session,
            model = appContainer.onboardingModel
        )
    }

    val gateState by onboardingController.gateState.collectAsStateWithLifecycle()
    val formState by onboardingController.formState.collectAsStateWithLifecycle()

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
                        controller = onboardingController,
                        showCancelButton = profile != null,
                        onCancel = { onboardingController.cancelEditingAffiliation() }
                    )
                }
                !profile.isApproved -> {
                    VerificationPendingScreen(
                        profile = profile,
                        catalogData = state.data,
                        onEditAffiliation = { onboardingController.startEditingAffiliation() },
                        onSignOut = { onboardingController.signOut() }
                    )
                }
                else -> {
                    MainPortalHost(
                        session = session,
                        initialProfile = profile,
                        appContainer = appContainer,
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
