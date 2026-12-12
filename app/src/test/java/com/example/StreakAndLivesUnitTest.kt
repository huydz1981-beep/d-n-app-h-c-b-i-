package com.example

import com.example.data.StreakCalculator
import com.example.model.DAILY_MAX_LIVES
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StreakAndLivesUnitTest {

    @Test
    fun wrongRateOverSeventyPercentDeductsOneDailyLife() {
        val today = "2026-12-12"
        val profile = UserProfile(
            userId = "u1",
            dailyLives = DAILY_MAX_LIVES,
            livesResetDate = today
        )

        // Example after retry: 18 total attempts, 5 right, 13 wrong (~72% wrong > 70%)
        val result = StreakCalculator.computeNextState(
            currentProfile = profile,
            correctCount = 5,
            totalCount = 18,
            xpEarned = 90,
            today = today
        )

        assertTrue(result.summary.lifeDeducted)
        assertEquals(9, result.dailyLives)
        assertEquals(9, result.summary.remainingDailyLives)
        assertEquals(72, result.summary.wrongRatePercent)
        assertEquals(28, result.summary.correctRatePercent)
    }

    @Test
    fun wrongRateAtOrBelowSeventyPercentPreservesDailyLives() {
        val today = "2026-12-12"
        val profile = UserProfile(
            userId = "u1",
            dailyLives = 8,
            livesResetDate = today
        )

        // Exact 70% wrong (3 right, 7 wrong out of 10): not strictly over 70% -> preserved
        val exactSeventy = StreakCalculator.computeNextState(
            currentProfile = profile,
            correctCount = 3,
            totalCount = 10,
            xpEarned = 60,
            today = today
        )
        assertFalse(exactSeventy.summary.lifeDeducted)
        assertEquals(8, exactSeventy.dailyLives)
        assertEquals(70, exactSeventy.summary.wrongRatePercent)

        // Retry saved user: 4 right in main + 5 right in retry = 9 right, 7 wrong out of 16 (43% wrong)
        val savedByRetry = StreakCalculator.computeNextState(
            currentProfile = profile,
            correctCount = 9,
            totalCount = 16,
            xpEarned = 140,
            today = today
        )
        assertFalse(savedByRetry.summary.lifeDeducted)
        assertEquals(8, savedByRetry.dailyLives)
    }

    @Test
    fun newDayResetsDailyLivesToTenBeforeEvaluation() {
        val yesterday = "2026-12-11"
        val today = "2026-12-12"
        val profile = UserProfile(
            userId = "u1",
            dailyLives = 0,
            livesResetDate = yesterday
        )

        assertEquals(DAILY_MAX_LIVES, profile.effectiveDailyLives(today))

        // 2 right, 16 wrong out of 18 (88% wrong > 70%) -> 10 - 1 = 9
        val result = StreakCalculator.computeNextState(
            currentProfile = profile,
            correctCount = 2,
            totalCount = 18,
            xpEarned = 40,
            today = today
        )

        assertTrue(result.summary.lifeDeducted)
        assertEquals(9, result.dailyLives)
        assertEquals(today, result.livesResetDate)
    }
}
