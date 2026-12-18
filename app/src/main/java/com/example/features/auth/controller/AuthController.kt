package com.example.features.auth.controller

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.mvc.MvcController
import com.example.features.auth.model.AuthModel
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val autoSignInAttempted: Boolean = false
)

class AuthController(
    private val authModel: AuthModel,
    private val credentialManager: CredentialManager
) : MvcController() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    fun attemptAutoSignIn(context: Context) {
        if (_uiState.value.autoSignInAttempted || authModel.currentSession() != null) return
        _uiState.update { it.copy(autoSignInAttempted = true) }

        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        controllerScope.launch {
            try {
                val credential = credentialManager.getCredential(context, request).credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    authModel.signInWithGoogleIdToken(token)
                }
            } catch (_: Exception) {
                // Silent auto sign-in fallback: keep interactive Google Sign-In button ready
            }
        }
    }

    fun onGoogleSignInClicked(context: Context) {
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "إعدادات Google Sign-In غير مكتملة (default_web_client_id)."
                )
            }
            return
        }

        val activity = context as? Activity
        if (activity == null) {
            _uiState.update { it.copy(isLoading = false, errorMessage = "تعذر بدء نافذة تسجيل الدخول.") }
            return
        }

        _uiState.update { it.copy(isLoading = true, errorMessage = null) }
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        controllerScope.launch {
            try {
                val credential = credentialManager.getCredential(activity, request).credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    val result = authModel.signInWithGoogleIdToken(token)
                    result.onFailure { err ->
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.localizedMessage ?: "تعذر تسجيل الدخول عبر Google."
                            )
                        }
                    }
                } else {
                    _uiState.update {
                        it.copy(isLoading = false, errorMessage = "نوع بيانات الاعتماد غير مدعوم.")
                    }
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                _uiState.update { it.copy(isLoading = false) }
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.localizedMessage ?: "حدث خطأ أثناء تسجيل الدخول."
                    )
                }
            }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }
}
