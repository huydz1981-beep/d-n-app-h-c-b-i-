package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiDocumentQuizRepository
import com.example.data.StudyProgressGateway
import com.example.data.UserProgressRepository
import com.example.firebase.configureAppCheck
import com.example.model.StudyDeck
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.auth.AuthScreen
import com.example.ui.home.HomeDashboardScreen
import com.example.ui.quiz.TimedQuizScreen
import com.example.ui.theme.StreakStudyTheme
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.MainDashboardViewModel
import com.example.viewmodel.QuizViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private data class ActiveQuizTarget(
    val profile: UserProfile,
    val deck: StudyDeck,
    val moduleIndex: Int?,
    val sessionId: Long
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            StreakStudyTheme {
                AppContent()
            }
        }
    }
}

@Composable
private fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName.orEmpty().ifBlank {
            user.email?.substringBefore("@") ?: "Bạn học mới"
        }
        val email = user.email.orEmpty()

        key("auth_$uid") {
            AuthenticatedFlow(
                currentUserId = uid,
                displayName = displayName,
                userEmail = email,
                onSignedOut = {
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedFlow(
    currentUserId: String,
    displayName: String,
    userEmail: String,
    onSignedOut: () -> Unit
) {
    val context = LocalContext.current
    val progressGateway: StudyProgressGateway = remember(currentUserId) {
        UserProgressRepository(context.applicationContext)
    }

    val dashboardViewModel: MainDashboardViewModel = viewModel(
        key = "dash_$currentUserId",
        factory = viewModelFactory {
            initializer {
                MainDashboardViewModel(
                    repository = progressGateway,
                    currentUserId = currentUserId,
                    displayName = displayName
                )
            }
        }
    )

    val aiStudioViewModel: AiStudioViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                AiStudioViewModel(
                    aiRepository = AiDocumentQuizRepository(),
                    progressRepository = progressGateway,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val latestProfileState by dashboardViewModel.profileState.collectAsStateWithLifecycle()
    val latestProfile = (latestProfileState as? UiState.Success)?.data

    var activeQuiz by remember { mutableStateOf<ActiveQuizTarget?>(null) }
    var sessionSeed by remember { mutableLongStateOf(1L) }

    val currentQuiz = activeQuiz
    if (currentQuiz != null) {
        val quizViewModel: QuizViewModel = viewModel(
            key = "quiz_${currentUserId}_${currentQuiz.sessionId}",
            factory = viewModelFactory {
                initializer {
                    checkNotNull(this[APPLICATION_KEY])
                    QuizViewModel(
                        progressRepository = progressGateway,
                        initialProfile = currentQuiz.profile,
                        deck = currentQuiz.deck,
                        moduleIndex = currentQuiz.moduleIndex
                    )
                }
            }
        )

        TimedQuizScreen(
            viewModel = quizViewModel,
            onExitToHome = { activeQuiz = null },
            onReplay = {
                val refreshedProfile = latestProfile ?: currentQuiz.profile
                if (refreshedProfile.effectiveDailyLives() > 0) {
                    sessionSeed += 1L
                    activeQuiz = currentQuiz.copy(
                        profile = refreshedProfile,
                        sessionId = sessionSeed
                    )
                } else {
                    activeQuiz = null
                }
            }
        )
    } else {
        HomeDashboardScreen(
            dashboardViewModel = dashboardViewModel,
            aiStudioViewModel = aiStudioViewModel,
            userEmail = userEmail,
            userDisplayName = displayName,
            onStartQuiz = { profile, deck, moduleIndex ->
                sessionSeed += 1L
                activeQuiz = ActiveQuizTarget(
                    profile = profile,
                    deck = deck,
                    moduleIndex = moduleIndex,
                    sessionId = sessionSeed
                )
            },
            onSignedOut = onSignedOut
        )
    }
}

