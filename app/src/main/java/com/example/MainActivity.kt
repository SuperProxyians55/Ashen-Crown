package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.SoundManager
import com.example.data.firebase.AshenRepository
import com.example.data.firebase.AuthRepository
import com.example.data.firebase.ProgressionRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.AuthUiState
import com.example.ui.auth.AuthViewModel
import com.example.ui.screens.MainScaffold
import com.example.ui.theme.AshenCrownTheme
import com.example.ui.viewmodel.BossViewModel
import com.example.ui.viewmodel.GameViewModel
import com.example.ui.viewmodel.SkillTreeViewModel
import com.example.ui.viewmodel.StaminaViewModel
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AshenCrownTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(
    authViewModel: AuthViewModel = viewModel(
        factory = viewModelFactory {
            initializer { AuthViewModel(AuthRepository()) }
        }
    )
) {
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    when (val state = authState) {
        is AuthUiState.CheckingSession,
        is AuthUiState.Unauthenticated,
        is AuthUiState.SigningIn -> {
            AuthScreen(authViewModel = authViewModel)
        }
        is AuthUiState.Authenticated -> {
            val uid = state.uid
            val displayName = state.displayName
            key(uid) {
                val gameViewModel: GameViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            GameViewModel(
                                progressionRepository = ProgressionRepository(db),
                                coopRepository = AshenRepository(db),
                                currentUserId = uid,
                                defaultDisplayName = displayName
                            )
                        }
                    }
                )
                val staminaViewModel: StaminaViewModel = viewModel(key = "stamina_$uid")
                val bossViewModel: BossViewModel = viewModel(key = "boss_$uid")
                val skillTreeViewModel: SkillTreeViewModel = viewModel(key = "skills_$uid")
                val weatherState by gameViewModel.weatherManager.weatherState.collectAsStateWithLifecycle()
                val soundManager = remember(context) { SoundManager(context.applicationContext) }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner, soundManager) {
                    val observer = LifecycleEventObserver { _, event ->
                        when (event) {
                            Lifecycle.Event.ON_PAUSE -> soundManager.pauseAmbient()
                            Lifecycle.Event.ON_RESUME -> soundManager.resumeAmbient()
                            else -> Unit
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        soundManager.release()
                    }
                }
                AshenCrownTheme(weatherCondition = weatherState.condition) {
                    MainScaffold(
                        viewModel = gameViewModel,
                        staminaViewModel = staminaViewModel,
                        bossViewModel = bossViewModel,
                        skillTreeViewModel = skillTreeViewModel,
                        soundManager = soundManager,
                        onSignOut = {
                            soundManager.stopAmbient()
                            authViewModel.signOut {
                                credentialManager.clearCredentialState(ClearCredentialStateRequest())
                            }
                        }
                    )
                }
            }
        }
    }
}
