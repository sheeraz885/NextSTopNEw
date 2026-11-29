package com.yourteam.nextstop.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.yourteam.nextstop.R
import com.yourteam.nextstop.data.repository.AuthRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AuthViewModel(
    private val repository: AuthRepository
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthState>(AuthState.Initializing)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    init {
        restoreSession()
    }

    private fun restoreSession() {
        viewModelScope.launch {
            try {
                val user = repository.restoreSession()
                _authState.value = if (user != null) {
                    AuthState.Success(uid = user.uid, role = user.role)
                } else {
                    AuthState.Unauthenticated()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                repository.logout()
                _authState.value = AuthState.Unauthenticated(
                    errorMessage = e.message ?: "Failed to restore session"
                )
            }
        }
    }

    /**
     * Explicit Sign in / Create Account with Google via Jetpack Credential Manager.
     */
    fun signInWithGoogle(
        activityContext: Context,
        requestedRole: String = "student",
        preferredName: String? = null,
        preferredHomeStop: String? = null
    ) {
        viewModelScope.launch {
            _authState.value = AuthState.Unauthenticated(isSubmitting = true)
            try {
                val credentialManager = CredentialManager.create(activityContext)
                val webClientId = activityContext.getString(R.string.default_web_client_id)
                val googleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleOption)
                    .build()

                val result = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )
                handleCredentialResult(
                    credential = result.credential,
                    requestedRole = requestedRole,
                    preferredName = preferredName,
                    preferredHomeStop = preferredHomeStop
                )
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In cancelled or dismissed: ${e.message}", e)
                _authState.value = AuthState.Unauthenticated(isSubmitting = false)
            } catch (e: NoCredentialException) {
                Log.w("Auth", "No Google account available: ${e.message}", e)
                _authState.value = AuthState.Unauthenticated(
                    isSubmitting = false,
                    errorMessage = "No Google account available on this device. Add a Google account in device settings to continue."
                )
            } catch (e: GetCredentialException) {
                Log.e("Auth", "Google Sign-In failed: ${e.message}", e)
                _authState.value = AuthState.Unauthenticated(
                    isSubmitting = false,
                    errorMessage = e.message ?: "Google Sign-In could not complete."
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                Log.e("Auth", "Unexpected authentication failure", e)
                _authState.value = AuthState.Unauthenticated(
                    isSubmitting = false,
                    errorMessage = e.message ?: "Authentication failed"
                )
            }
        }
    }

    /**
     * Silent auto-sign-in attempt for returning users with a single GoogleIdOption.
     */
    fun attemptAutoSignIn(activityContext: Context) {
        val current = _authState.value as? AuthState.Unauthenticated ?: return
        if (current.isSubmitting) return
        viewModelScope.launch {
            try {
                val credentialManager = CredentialManager.create(activityContext)
                val webClientId = activityContext.getString(R.string.default_web_client_id)
                val googleIdOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(true)
                    .setServerClientId(webClientId)
                    .setAutoSelectEnabled(true)
                    .build()
                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(googleIdOption)
                    .build()

                val result = credentialManager.getCredential(
                    context = activityContext,
                    request = request
                )
                _authState.value = AuthState.Unauthenticated(isSubmitting = true)
                handleCredentialResult(result.credential, requestedRole = "student")
            } catch (_: GetCredentialException) {
                // Silent auto-sign-in is optional; keep user on Login/Sign-Up screen
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private suspend fun handleCredentialResult(
        credential: Credential,
        requestedRole: String,
        preferredName: String? = null,
        preferredHomeStop: String? = null
    ) {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val user = repository.signInWithGoogleIdToken(
                idToken = googleIdCredential.idToken,
                requestedRole = requestedRole,
                preferredName = preferredName,
                preferredHomeStop = preferredHomeStop
            )
            _authState.value = AuthState.Success(uid = user.uid, role = user.role)
        } else {
            _authState.value = AuthState.Unauthenticated(
                isSubmitting = false,
                errorMessage = "Unsupported credential type returned."
            )
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.logout()
            _authState.value = AuthState.Unauthenticated(isSubmitting = false)
        }
    }

    fun clearError() {
        val current = _authState.value as? AuthState.Unauthenticated ?: return
        if (current.errorMessage != null) {
            _authState.value = current.copy(errorMessage = null)
        }
    }

    class Factory(private val repository: AuthRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(repository) as T
        }
    }
}
