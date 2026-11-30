package com.example.data.firebase

import android.util.Log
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

/**
 * Repository wrapping FirebaseAuth to handle Google Sign-In credential exchange,
 * sign-out, and reactive user authentication state via Kotlin Flow.
 */
class AuthRepository(
    private val auth: FirebaseAuth = Firebase.auth
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    /**
     * Emits the current [FirebaseUser] immediately upon collection and whenever
     * Firebase Auth session state changes.
     */
    fun observeCurrentUser(): Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<FirebaseUser> {
        return try {
            require(idToken.isNotBlank()) { "Google ID token must not be blank." }
            val credential = GoogleAuthProvider.getCredential(idToken, null)
            val authResult = auth.signInWithCredential(credential).await()
            val user = authResult.user
                ?: return Result.failure(IllegalStateException("Authentication succeeded without a user record."))
            Result.success(user)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase Google Sign-In failed", e)
            Result.failure(e)
        }
    }

    suspend fun signOut(clearCredentialState: suspend () -> Unit = {}): Result<Unit> {
        return withContext(NonCancellable) {
            try {
                clearCredentialState()
                auth.signOut()
                Result.success(Unit)
            } catch (e: CancellationException) {
                auth.signOut()
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Credential state clear failed during sign-out: ${e.message}")
                auth.signOut()
                Result.failure(e)
            }
        }
    }

    private companion object {
        const val TAG = "AuthRepository"
    }
}
