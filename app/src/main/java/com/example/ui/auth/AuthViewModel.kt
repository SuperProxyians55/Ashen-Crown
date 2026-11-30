package com.example.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.AuthRepository
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
 * ViewModel managing authentication state via [AuthRepository]'s reactive Flow,
 * Google Sign-In credential exchange, and one-shot UI events.
 */
class AuthViewModel(
    private val authRepository: AuthRepository = AuthRepository()
) : ViewModel() {

    private val _authState = MutableStateFlow<AuthUiState>(
        authRepository.currentUser?.toAuthenticatedState() ?: AuthUiState.CheckingSession
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _uiEvents = MutableSharedFlow<AuthUiEvent>(extraBufferCapacity = 4)
    val uiEvents: SharedFlow<AuthUiEvent> = _uiEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            authRepository.observeCurrentUser().collect { user ->
                _authState.value = user?.toAuthenticatedState() ?: AuthUiState.Unauthenticated
            }
        }
    }

    fun onSilentCheckFinishedWithoutSession() {
        if (authRepository.currentUser == null && _authState.value is AuthUiState.CheckingSession) {
            _authState.value = AuthUiState.Unauthenticated
        }
    }

    fun beginInteractiveSignIn() {
        if (authRepository.currentUser == null) {
            _authState.value = AuthUiState.SigningIn
        }
    }

    fun signInWithGoogleIdToken(idToken: String) {
        if (authRepository.currentUser == null) {
            _authState.value = AuthUiState.SigningIn
        }
        viewModelScope.launch {
            authRepository.signInWithGoogleIdToken(idToken)
                .onSuccess { user ->
                    _authState.value = user.toAuthenticatedState()
                }
                .onFailure { err ->
                    _authState.value = AuthUiState.Unauthenticated
                    _uiEvents.tryEmit(
                        AuthUiEvent.ShowError(err.localizedMessage ?: "Google Sign-In failed.")
                    )
                }
        }
    }

    fun onSignInCancelled() {
        if (authRepository.currentUser == null) {
            _authState.value = AuthUiState.Unauthenticated
        }
        _uiEvents.tryEmit(
            AuthUiEvent.ShowError("Sign-in was cancelled. Select an account to enter the realm.")
        )
    }

    fun onSignInError(message: String) {
        if (authRepository.currentUser == null) {
            _authState.value = AuthUiState.Unauthenticated
        }
        _uiEvents.tryEmit(AuthUiEvent.ShowError(message))
    }

    fun signOut(clearCredentialState: suspend () -> Unit = {}) {
        viewModelScope.launch {
            authRepository.signOut(clearCredentialState)
            _authState.value = AuthUiState.Unauthenticated
            _uiEvents.tryEmit(AuthUiEvent.SignedOut)
        }
    }

    private fun FirebaseUser.toAuthenticatedState(): AuthUiState.Authenticated {
        return AuthUiState.Authenticated(
            uid = uid,
            displayName = displayName,
            email = email
        )
    }
}
