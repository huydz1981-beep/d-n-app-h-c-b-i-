package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudyProgressGateway
import com.example.model.AnomalyLog
import com.example.model.AnomalySeverity
import com.example.model.AnomalyType
import com.example.model.QuizLog
import com.example.model.StudyDeck
import com.example.model.UiState
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MainDashboardViewModel(
    private val repository: StudyProgressGateway,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    private val _selectedSubject = MutableStateFlow("Tất cả")
    val selectedSubject: StateFlow<String> = _selectedSubject.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(root.message ?: "Không thể tải hồ sơ chuỗi ngày học."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val decksState: StateFlow<UiState<List<StudyDeck>>> =
        repository.observeStudyDecks(currentUserId)
            .map<List<StudyDeck>, UiState<List<StudyDeck>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing study decks", root)
                emit(UiState.Error(root.message ?: "Không thể tải danh sách bộ bài học."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val logsState: StateFlow<UiState<List<QuizLog>>> =
        repository.observeQuizLogs(currentUserId)
            .map<List<QuizLog>, UiState<List<QuizLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing quiz logs", root)
                emit(UiState.Error(root.message ?: "Không thể tải lịch sử luyện tập."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val anomalyLogsState: StateFlow<UiState<List<AnomalyLog>>> =
        repository.observeAnomalyLogs(currentUserId)
            .map<List<AnomalyLog>, UiState<List<AnomalyLog>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing anomaly logs", root)
                emit(UiState.Error(root.message ?: "Không thể tải nhật ký hành động bất thường."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    init {
        viewModelScope.launch {
            val result = repository.ensureUserProfileAndStarterDecks(displayName)
            result.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Không thể khởi tạo dữ liệu người dùng."
            }
        }
    }

    fun selectSubjectFilter(subject: String) {
        _selectedSubject.value = subject
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun reportZeroLivesBlocked(deckTitle: String) {
        viewModelScope.launch {
            repository.logAnomaly(
                type = AnomalyType.ZERO_LIVES_BLOCKED,
                severity = AnomalySeverity.MEDIUM,
                description = "Cố gắng mở bài \"$deckTitle\" khi đã hết 0/10 điểm mạng hôm nay."
            )
        }
    }

    fun deleteDeck(deckId: String) {
        viewModelScope.launch {
            val result = repository.deleteStudyDeck(deckId)
            result.onSuccess {
                _actionMessage.value = "Đã xóa bộ bài học khỏi thiết bị."
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Không thể xóa bộ bài học."
            }
        }
    }

    private companion object {
        const val TAG = "DashboardVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
