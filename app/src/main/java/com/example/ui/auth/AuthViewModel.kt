package com.example.ui.auth

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

sealed interface AuthUiState {
    data object CheckingSession : AuthUiState
    data object Unauthenticated : AuthUiState
    data object SigningIn : AuthUiState
    data class Authenticated(
        val uid: String,
        val displayName: String?,
        val email: String?
    ) : AuthUiState
}

sealed interface AuthUiEvent {
    data class ShowError(val message: String) : AuthUiEvent
    data object SignedOut : AuthUiEvent
}

/**
 * ViewModel managing Firebase Authentication state, Google Sign-In credential exchange,
 * and one-shot authentication UI events.
 */
class AuthViewModel(
    private val auth: FirebaseAuth = Firebase.auth
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthUiState>(
        auth.currentUser?.toAuthenticatedState() ?: AuthUiState.CheckingSession
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _uiEvents = MutableSharedFlow<AuthUiEvent>(extraBufferCapacity = 4)
    val uiEvents: SharedFlow<AuthUiEvent> = _uiEvents.asSharedFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _authState.value = user?.toAuthenticatedState() ?: AuthUiState.Unauthenticated
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    fun onSilentCheckFinishedWithoutSession() {
        if (auth.currentUser == null && _authState.value is AuthUiState.CheckingSession) {
            _authState.value = AuthUiState.Unauthenticated
        }
    }

    fun beginInteractiveSignIn() {
        if (auth.currentUser == null) {
            _authState.value = AuthUiState.SigningIn
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        if (auth.currentUser == null) {
            _authState.value = AuthUiState.SigningIn
        }
        viewModelScope.launch {
            try {
                val credential = GoogleAuthProvider.getCredential(idToken, null)
                val result = auth.signInWithCredential(credential).await()
                val user = result.user
                if (user != null) {
                    _authState.value = user.toAuthenticatedState()
                } else {
                    _authState.value = AuthUiState.Unauthenticated
                    _uiEvents.tryEmit(AuthUiEvent.ShowError("Authentication succeeded without a user record."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase Google credential sign-in failed", e)
                _authState.value = AuthUiState.Unauthenticated
                _uiEvents.tryEmit(AuthUiEvent.ShowError(e.localizedMessage ?: "Google Sign-In failed."))
            }
        }
    }

    fun onSignInCancelled() {
        if (auth.currentUser == null) {
            _authState.value = AuthUiState.Unauthenticated
        }
        _uiEvents.tryEmit(
            AuthUiEvent.ShowError("Sign-in was cancelled. Select an account to enter the realm.")
        )
    }

    fun onSignInError(message: String) {
        if (auth.currentUser == null) {
            _authState.value = AuthUiState.Unauthenticated
        }
        _uiEvents.tryEmit(AuthUiEvent.ShowError(message))
    }

    fun signOut(clearCredentialState: suspend () -> Unit) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                try {
                    clearCredentialState()
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    _authState.value = AuthUiState.Unauthenticated
                    _uiEvents.tryEmit(AuthUiEvent.SignedOut)
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        auth.removeAuthStateListener(authStateListener)
    }

    private fun FirebaseUser.toAuthenticatedState(): AuthUiState.Authenticated {
        return AuthUiState.Authenticated(
            uid = uid,
            displayName = displayName,
            email = email
        )
    }

    private companion object {
        const val TAG = "AuthViewModel"
    }
}
