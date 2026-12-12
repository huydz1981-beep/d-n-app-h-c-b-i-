package com.example.data

import com.example.model.AnomalyLog
import com.example.model.AnomalySeverity
import com.example.model.AnomalyType
import com.example.model.DAILY_MAX_LIVES
import com.example.model.DateUtils
import com.example.model.QuizLog
import com.example.model.StreakOutcome
import com.example.model.StreakUpdateSummary
import com.example.model.StudyDeck
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface StudyProgressGateway {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeStudyDecks(userId: String): Flow<List<StudyDeck>>
    fun observeQuizLogs(userId: String): Flow<List<QuizLog>>
    fun observeAnomalyLogs(userId: String): Flow<List<AnomalyLog>>
    suspend fun ensureUserProfileAndStarterDecks(displayName: String): Result<Unit>
    suspend fun saveStudyDeck(deck: StudyDeck): Result<String>
    suspend fun deleteStudyDeck(deckId: String): Result<Unit>
    suspend fun recordQuizCompletion(
        currentProfile: UserProfile,
        deck: StudyDeck,
        moduleTitle: String,
        correctCount: Int,
        totalCount: Int,
        xpEarned: Int,
        maxCombo: Int
    ): Result<StreakUpdateSummary>

    suspend fun logAnomaly(
        type: AnomalyType,
        severity: AnomalySeverity,
        description: String
    ): Result<Unit>
}

data class ComputedStreakState(
    val currentStreak: Int,
    val longestStreak: Int,
    val totalXp: Int,
    val freezeCount: Int,
    val lastCompletedDate: String,
    val weeklyActiveDates: List<String>,
    val questionsAnsweredCount: Int,
    val dailyLives: Int,
    val livesResetDate: String,
    val summary: StreakUpdateSummary
)

object StreakCalculator {
    fun computeNextState(
        currentProfile: UserProfile,
        correctCount: Int,
        totalCount: Int,
        xpEarned: Int,
        today: String = DateUtils.todayString()
    ): ComputedStreakState {
        val lastDate = currentProfile.lastCompletedDate
        val prevStreak = currentProfile.currentStreak
        var newFreeze = currentProfile.freezeCount

        val (newStreak, outcome) = when {
            lastDate == today -> maxOf(1, prevStreak) to StreakOutcome.ALREADY_DONE_TODAY
            lastDate.isBlank() || prevStreak <= 0 -> 1 to StreakOutcome.STARTED_NEW
            else -> when (DateUtils.daysBetween(lastDate, today)) {
                1 -> (prevStreak + 1) to StreakOutcome.EXTENDED
                2 -> if (newFreeze > 0) {
                    newFreeze -= 1
                    (prevStreak + 1) to StreakOutcome.SHIELD_SAVED
                } else {
                    1 to StreakOutcome.RESET_TO_ONE
                }
                0 -> maxOf(1, prevStreak) to StreakOutcome.ALREADY_DONE_TODAY
                else -> 1 to StreakOutcome.RESET_TO_ONE
            }
        }

        val shieldEarned = newStreak > prevStreak && newStreak > 0 && newStreak % 7 == 0 && newFreeze < 5
        if (shieldEarned) {
            newFreeze = (newFreeze + 1).coerceAtMost(99)
        }

        val newLongest = maxOf(currentProfile.longestStreak, newStreak).coerceAtMost(36500)
        val newTotalXp = (currentProfile.totalXp + xpEarned).coerceAtMost(10000000)
        val newQuestionsCount = (currentProfile.questionsAnsweredCount + totalCount).coerceAtMost(10000000)
        val updatedWeekly = (currentProfile.weeklyActiveDates + today)
            .distinct()
            .sorted()
            .takeLast(7)

        // Daily lives rule: 10 points per day; if wrong rate exceeds 70% (> 70%), deduct 1 point
        val safeTotal = totalCount.coerceAtLeast(1)
        val safeCorrect = correctCount.coerceIn(0, safeTotal)
        val wrongCount = (safeTotal - safeCorrect).coerceAtLeast(0)
        val wrongRatePercent = (wrongCount * 100) / safeTotal
        val correctRatePercent = 100 - wrongRatePercent
        val currentLivesToday = currentProfile.effectiveDailyLives(today)
        val lifeDeducted = (wrongCount * 100) > (safeTotal * 70)
        val newDailyLives = if (lifeDeducted) {
            (currentLivesToday - 1).coerceIn(0, DAILY_MAX_LIVES)
        } else {
            currentLivesToday
        }

        return ComputedStreakState(
            currentStreak = newStreak,
            longestStreak = newLongest,
            totalXp = newTotalXp,
            freezeCount = newFreeze,
            lastCompletedDate = today,
            weeklyActiveDates = updatedWeekly,
            questionsAnsweredCount = newQuestionsCount,
            dailyLives = newDailyLives,
            livesResetDate = today,
            summary = StreakUpdateSummary(
                previousStreak = prevStreak,
                newStreak = newStreak,
                outcome = outcome,
                xpEarned = xpEarned,
                shieldEarned = shieldEarned,
                lifeDeducted = lifeDeducted,
                remainingDailyLives = newDailyLives,
                wrongRatePercent = wrongRatePercent,
                correctRatePercent = correctRatePercent
            )
        )
    }
}
