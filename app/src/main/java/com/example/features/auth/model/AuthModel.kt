package com.example.features.auth.model

import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import com.example.core.model.AuthUserSession
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

interface AuthModel {
    fun observeAuthSession(): Flow<AuthUserSession?>
    fun currentSession(): AuthUserSession?
    suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUserSession>
    suspend fun signOut(): Result<Unit>
}

class FirebaseAuthModel(
    private val auth: FirebaseAuth = Firebase.auth,
    private val credentialManager: CredentialManager
) : AuthModel {

    override fun observeAuthSession(): Flow<AuthUserSession?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser?.toSession())
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    override fun currentSession(): AuthUserSession? = auth.currentUser?.toSession()

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUserSession> =
        try {
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(credential).await()
            val user = result.user
                ?: return Result.failure(IllegalStateException("لم يتم العثور على بيانات المستخدم بعد المصادقة."))
            Result.success(user.toSession())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Firebase signInWithCredential failed", e)
            Result.failure(e)
        }

    override suspend fun signOut(): Result<Unit> =
        try {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    private fun FirebaseUser.toSession(): AuthUserSession = AuthUserSession(
        uid = uid,
        displayName = displayName?.takeIf { it.isNotBlank() } ?: "مستخدم أكاديمي",
        email = email.orEmpty()
    )
}
