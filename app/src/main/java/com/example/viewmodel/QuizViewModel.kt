package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudyProgressGateway
import com.example.model.AnomalySeverity
import com.example.model.AnomalyType
import com.example.model.QuizQuestion
import com.example.model.StreakUpdateSummary
import com.example.model.StudyDeck
import com.example.model.UserProfile
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

const val QUESTION_TIME_MILLIS = 15_000L

enum class QuizPhase {
    MAIN_ROUND,
    RETRY_TRANSITION,
    RETRY_WRONG
}

data class QuizPlayItem(
    val question: QuizQuestion,
    val shuffledOptions: List<String>
)

data class QuizReviewEntry(
    val prompt: String,
    val correctAnswer: String,
    val chosenAnswer: String?,
    val isCorrect: Boolean,
    val explanation: String,
    val speechText: String,
    val isRetry: Boolean = false
)

data class QuizSessionUiState(
    val deck: StudyDeck,
    val moduleTitle: String,
    val phase: QuizPhase = QuizPhase.MAIN_ROUND,
    val items: List<QuizPlayItem>,
    val mainRoundCount: Int = items.size,
    val currentIndex: Int = 0,
    val remainingMillis: Long = QUESTION_TIME_MILLIS,
    val selectedOption: String? = null,
    val hasTimedOut: Boolean = false,
    val comboCount: Int = 0,
    val maxCombo: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val mainCorrectCount: Int = 0,
    val mainWrongQuestions: List<QuizQuestion> = emptyList(),
    val retryCorrectCount: Int = 0,
    val retryTotalCount: Int = 0,
    val totalXpEarned: Int = 0,
    val reviewEntries: List<QuizReviewEntry> = emptyList(),
    val isFinished: Boolean = false,
    val isSubmittingResult: Boolean = false,
    val streakSummary: StreakUpdateSummary? = null,
    val submitError: String? = null
) {
    val currentItem: QuizPlayItem?
        get() = items.getOrNull(currentIndex)

    val isCurrentAnswered: Boolean
        get() = selectedOption != null || hasTimedOut

    val isCurrentCorrect: Boolean
        get() = selectedOption != null && selectedOption == currentItem?.question?.correctAnswer

    val totalAttemptsCount: Int
        get() = (correctCount + wrongCount).coerceAtLeast(0)

    val wrongRatePercent: Int
        get() {
            val total = totalAttemptsCount
            return if (total > 0) (wrongCount * 100) / total else 0
        }

    val correctRatePercent: Int
        get() = if (totalAttemptsCount > 0) 100 - wrongRatePercent else 0
}

class QuizViewModel(
    private val progressRepository: StudyProgressGateway,
    private val initialProfile: UserProfile,
    deck: StudyDeck,
    moduleIndex: Int?
) : ViewModel() {

    private val chosenModuleTitle: String
    private val playItems: List<QuizPlayItem>

    init {
        val selectedQuestions: List<QuizQuestion>
        if (moduleIndex != null && moduleIndex in deck.modules.indices) {
            val mod = deck.modules[moduleIndex]
            chosenModuleTitle = mod.moduleTitle
            selectedQuestions = mod.questions.take(15)
        } else {
            chosenModuleTitle = if (deck.modules.size == 1) {
                deck.modules.first().moduleTitle
            } else {
                "Tổng hợp (${deck.modules.size} phần)"
            }
            selectedQuestions = deck.modules.flatMap { it.questions }.take(10)
        }

        playItems = selectedQuestions.map(::buildPlayItem)
    }

    private fun buildPlayItem(q: QuizQuestion): QuizPlayItem {
        val options = (listOf(q.correctAnswer) + q.distractors.take(3))
            .distinct()
            .shuffled()
        return QuizPlayItem(question = q, shuffledOptions = options)
    }

    private val _uiState = MutableStateFlow(
        QuizSessionUiState(
            deck = deck,
            moduleTitle = chosenModuleTitle,
            items = playItems,
            mainRoundCount = playItems.size
        )
    )
    val uiState: StateFlow<QuizSessionUiState> = _uiState.asStateFlow()

    private var timerJob: Job? = null
    private val sessionStartMillis: Long = System.currentTimeMillis()

    init {
        if (playItems.isNotEmpty()) {
            startQuestionTimer()
        }
    }

    private fun startQuestionTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            var remaining = QUESTION_TIME_MILLIS
            _uiState.update { it.copy(remainingMillis = remaining) }
            while (remaining > 0L) {
                delay(100L)
                remaining = (remaining - 100L).coerceAtLeast(0L)
                _uiState.update { it.copy(remainingMillis = remaining) }
            }
            onTimeExpired()
        }
    }

    fun selectAnswer(option: String) {
        val current = _uiState.value
        if (current.isCurrentAnswered || current.isFinished || current.phase == QuizPhase.RETRY_TRANSITION) return
        val item = current.currentItem ?: return
        timerJob?.cancel()

        val isRetryPhase = current.phase == QuizPhase.RETRY_WRONG
        val isRight = option == item.question.correctAnswer
        val newCombo = if (isRight) current.comboCount + 1 else 0
        val newMaxCombo = maxOf(current.maxCombo, newCombo)
        val newCorrect = if (isRight) current.correctCount + 1 else current.correctCount
        val newWrong = if (isRight) current.wrongCount else current.wrongCount + 1
        val newMainCorrect = if (!isRetryPhase && isRight) current.mainCorrectCount + 1 else current.mainCorrectCount
        val newRetryCorrect = if (isRetryPhase && isRight) current.retryCorrectCount + 1 else current.retryCorrectCount
        val newMainWrongList = if (!isRetryPhase && !isRight) {
            current.mainWrongQuestions + item.question
        } else {
            current.mainWrongQuestions
        }

        val speedBonus = if (isRight) ((current.remainingMillis * 10L) / QUESTION_TIME_MILLIS).toInt() else 0
        val comboBonus = if (isRight && newCombo >= 2) (newCombo - 1) * 3 else 0
        val gainedXp = when {
            isRight && isRetryPhase -> 10 + (speedBonus / 2)
            isRight -> 15 + speedBonus + comboBonus
            else -> 2
        }

        val reviewEntry = QuizReviewEntry(
            prompt = item.question.prompt,
            correctAnswer = item.question.correctAnswer,
            chosenAnswer = option,
            isCorrect = isRight,
            explanation = item.question.explanation,
            speechText = item.question.speechText,
            isRetry = isRetryPhase
        )

        _uiState.update {
            it.copy(
                selectedOption = option,
                hasTimedOut = false,
                comboCount = newCombo,
                maxCombo = newMaxCombo,
                correctCount = newCorrect,
                wrongCount = newWrong,
                mainCorrectCount = newMainCorrect,
                mainWrongQuestions = newMainWrongList,
                retryCorrectCount = newRetryCorrect,
                totalXpEarned = it.totalXpEarned + gainedXp,
                reviewEntries = it.reviewEntries + reviewEntry
            )
        }
    }

    private fun onTimeExpired() {
        val current = _uiState.value
        if (current.isCurrentAnswered || current.isFinished || current.phase == QuizPhase.RETRY_TRANSITION) return
        val item = current.currentItem ?: return
        val isRetryPhase = current.phase == QuizPhase.RETRY_WRONG

        val newMainWrongList = if (!isRetryPhase) {
            current.mainWrongQuestions + item.question
        } else {
            current.mainWrongQuestions
        }

        val reviewEntry = QuizReviewEntry(
            prompt = item.question.prompt,
            correctAnswer = item.question.correctAnswer,
            chosenAnswer = null,
            isCorrect = false,
            explanation = item.question.explanation,
            speechText = item.question.speechText,
            isRetry = isRetryPhase
        )

        _uiState.update {
            it.copy(
                selectedOption = null,
                hasTimedOut = true,
                comboCount = 0,
                wrongCount = it.wrongCount + 1,
                mainWrongQuestions = newMainWrongList,
                reviewEntries = it.reviewEntries + reviewEntry
            )
        }
    }

    fun advanceToNext() {
        val current = _uiState.value
        if (current.isFinished || current.phase == QuizPhase.RETRY_TRANSITION) return
        val nextIndex = current.currentIndex + 1
        if (nextIndex >= current.items.size) {
            if (current.phase == QuizPhase.MAIN_ROUND && current.mainWrongQuestions.isNotEmpty()) {
                timerJob?.cancel()
                _uiState.update {
                    it.copy(
                        phase = QuizPhase.RETRY_TRANSITION,
                        selectedOption = null,
                        hasTimedOut = false
                    )
                }
            } else {
                finishQuiz()
            }
        } else {
            _uiState.update {
                it.copy(
                    currentIndex = nextIndex,
                    selectedOption = null,
                    hasTimedOut = false,
                    remainingMillis = QUESTION_TIME_MILLIS
                )
            }
            startQuestionTimer()
        }
    }

    fun startRetryRound() {
        val current = _uiState.value
        if (current.phase != QuizPhase.RETRY_TRANSITION || current.mainWrongQuestions.isEmpty()) return
        val retryItems = current.mainWrongQuestions.map(::buildPlayItem)
        _uiState.update {
            it.copy(
                phase = QuizPhase.RETRY_WRONG,
                items = retryItems,
                currentIndex = 0,
                selectedOption = null,
                hasTimedOut = false,
                comboCount = 0,
                retryTotalCount = retryItems.size,
                remainingMillis = QUESTION_TIME_MILLIS
            )
        }
        startQuestionTimer()
    }

    fun retrySubmitResult() {
        val current = _uiState.value
        if (!current.isFinished || current.isSubmittingResult) return
        submitCompletion(current)
    }

    fun reportEarlyAbandon() {
        val current = _uiState.value
        if (current.isFinished) return
        if (current.reviewEntries.isEmpty() && current.phase == QuizPhase.MAIN_ROUND) return
        viewModelScope.launch {
            progressRepository.logAnomaly(
                type = AnomalyType.EARLY_QUIZ_ABANDON,
                severity = AnomalySeverity.LOW,
                description = "Thoát ngang bài \"${current.deck.title}\" sau ${current.reviewEntries.size} câu trả lời."
            )
        }
    }

    private fun finishQuiz() {
        timerJob?.cancel()
        val finishedState = _uiState.value.copy(
            isFinished = true,
            isSubmittingResult = true,
            submitError = null
        )
        _uiState.value = finishedState
        submitCompletion(finishedState)
    }

    private fun submitCompletion(state: QuizSessionUiState) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingResult = true, submitError = null) }
            val elapsedMs = (System.currentTimeMillis() - sessionStartMillis).coerceAtLeast(1L)
            val totalAttempts = state.totalAttemptsCount.coerceAtLeast(1)
            val avgMsPerAttempt = elapsedMs / totalAttempts

            val result = progressRepository.recordQuizCompletion(
                currentProfile = initialProfile,
                deck = state.deck,
                moduleTitle = state.moduleTitle,
                correctCount = state.correctCount,
                totalCount = totalAttempts,
                xpEarned = state.totalXpEarned,
                maxCombo = state.maxCombo
            )
            result.onSuccess { summary ->
                if (state.mainRoundCount >= 5 && avgMsPerAttempt < 1_500L) {
                    progressRepository.logAnomaly(
                        type = AnomalyType.SUSPICIOUS_FAST_QUIZ,
                        severity = AnomalySeverity.HIGH,
                        description = "Hoàn thành $totalAttempts lượt ở \"${state.deck.title}\" chỉ trong ${elapsedMs / 1000}s (~${avgMsPerAttempt}ms/câu)."
                    )
                }
                if (summary.lifeDeducted) {
                    progressRepository.logAnomaly(
                        type = AnomalyType.HIGH_WRONG_LIFE_DEDUCTED,
                        severity = if (summary.remainingDailyLives == 0) AnomalySeverity.HIGH else AnomalySeverity.MEDIUM,
                        description = "Tỉ lệ sai ${summary.wrongRatePercent}% (>70%) ở \"${state.deck.title}\". Còn ${summary.remainingDailyLives}/10 mạng."
                    )
                }
                _uiState.update {
                    it.copy(
                        isSubmittingResult = false,
                        streakSummary = summary,
                        submitError = null
                    )
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        isSubmittingResult = false,
                        submitError = err.localizedMessage ?: "Không thể đồng bộ kết quả lên máy chủ."
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }
}
