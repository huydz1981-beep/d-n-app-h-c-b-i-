package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

const val DAILY_MAX_LIVES = 10

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "Người học",
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalXp: Int = 0,
    val freezeCount: Int = 1,
    val lastCompletedDate: String = "",
    val weeklyActiveDates: List<String> = emptyList(),
    val questionsAnsweredCount: Int = 0,
    val dailyLives: Int = DAILY_MAX_LIVES,
    val livesResetDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun effectiveDailyLives(today: String = DateUtils.todayString()): Int {
        return if (livesResetDate == today) {
            dailyLives.coerceIn(0, DAILY_MAX_LIVES)
        } else {
            DAILY_MAX_LIVES
        }
    }
}

@Keep
@IgnoreExtraProperties
data class QuizQuestion(
    val prompt: String = "",
    val hintOrPhonetic: String = "",
    val correctAnswer: String = "",
    val distractors: List<String> = emptyList(),
    val explanation: String = "",
    val speechText: String = ""
)

@Keep
@IgnoreExtraProperties
data class StudyModule(
    val moduleTitle: String = "",
    val summary: String = "",
    val questions: List<QuizQuestion> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class StudyDeck(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val extractionMode: String = ExtractionMode.CURATED.wireValue,
    val sourceType: String = SourceType.CURATED.wireValue,
    val difficulty: String = DifficultyLevel.INTERMEDIATE.wireValue,
    val modules: List<StudyModule> = emptyList(),
    val totalQuestions: Int = 0,
    val bestScore: Int = 0,
    val timesPlayed: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deckId: String = "",
    val deckTitle: String = "",
    val moduleTitle: String = "",
    val subject: String = "",
    val correctCount: Int = 0,
    val totalCount: Int = 0,
    val xpEarned: Int = 0,
    val maxCombo: Int = 0,
    val completedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class AnomalyType(val wireValue: String, val labelVi: String) {
    SUSPICIOUS_FAST_QUIZ("suspicious_fast_quiz", "Hoàn thành quá nhanh bất thường"),
    HIGH_WRONG_LIFE_DEDUCTED("high_wrong_life_deducted", "Sai > 70% • Bị trừ 1 điểm mạng"),
    ZERO_LIVES_BLOCKED("zero_lives_blocked", "Chặn chơi khi đã hết 0/10 mạng"),
    RAPID_AI_SCAN_BURST("rapid_ai_scan_burst", "Quét AI ảnh/file dồn dập bất thường"),
    EARLY_QUIZ_ABANDON("early_quiz_abandon", "Thoát ngang ván chơi giữa chừng");

    companion object {
        fun fromWire(raw: String): AnomalyType =
            entries.firstOrNull { it.wireValue == raw } ?: EARLY_QUIZ_ABANDON
    }
}

enum class AnomalySeverity(val wireValue: String, val labelVi: String) {
    LOW("low", "Thấp"),
    MEDIUM("medium", "Trung bình"),
    HIGH("high", "Cao");

    companion object {
        fun fromWire(raw: String): AnomalySeverity =
            entries.firstOrNull { it.wireValue == raw } ?: MEDIUM
    }
}

@Keep
@IgnoreExtraProperties
data class AnomalyLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val eventType: String = AnomalyType.EARLY_QUIZ_ABANDON.wireValue,
    val severity: String = AnomalySeverity.MEDIUM.wireValue,
    val description: String = "",
    val detectedDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ExtractionMode(val wireValue: String, val labelVi: String) {
    EXTRACT_QUESTIONS("extract_questions", "Lọc đề & câu hỏi"),
    GENERATE_FROM_MATERIAL("generate_from_material", "Soạn từ tài liệu"),
    CURATED("curated", "Bộ mẫu");

    companion object {
        fun fromWire(raw: String): ExtractionMode =
            entries.firstOrNull { it.wireValue == raw } ?: CURATED
    }
}

enum class SourceType(val wireValue: String, val labelVi: String) {
    IMAGE("image", "Ảnh chụp"),
    DOCUMENT("document", "Tệp PDF/TXT"),
    TEXT("text", "Văn bản"),
    CURATED("curated", "Có sẵn");

    companion object {
        fun fromWire(raw: String): SourceType =
            entries.firstOrNull { it.wireValue == raw } ?: CURATED
    }
}

enum class DifficultyLevel(val wireValue: String, val labelVi: String) {
    BASIC("basic", "Cơ bản"),
    INTERMEDIATE("intermediate", "Trung cấp"),
    ADVANCED("advanced", "Nâng cao");

    companion object {
        fun fromWire(raw: String): DifficultyLevel =
            entries.firstOrNull { it.wireValue == raw } ?: INTERMEDIATE
    }
}

enum class StreakOutcome {
    STARTED_NEW,
    EXTENDED,
    SHIELD_SAVED,
    ALREADY_DONE_TODAY,
    RESET_TO_ONE
}

data class StreakUpdateSummary(
    val previousStreak: Int,
    val newStreak: Int,
    val outcome: StreakOutcome,
    val xpEarned: Int,
    val shieldEarned: Boolean,
    val lifeDeducted: Boolean = false,
    val remainingDailyLives: Int = DAILY_MAX_LIVES,
    val wrongRatePercent: Int = 0,
    val correctRatePercent: Int = 100
)

object DateUtils {
    private val dateFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayString(): String = dateFormat.format(Calendar.getInstance().time)

    fun daysBetween(olderDateStr: String, newerDateStr: String): Int {
        if (olderDateStr.isBlank() || newerDateStr.isBlank()) return Int.MAX_VALUE
        return try {
            val d1 = dateFormat.parse(olderDateStr) ?: return Int.MAX_VALUE
            val d2 = dateFormat.parse(newerDateStr) ?: return Int.MAX_VALUE
            val cal1 = Calendar.getInstance().apply {
                time = d1
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val cal2 = Calendar.getInstance().apply {
                time = d2
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val diffMillis = cal2.timeInMillis - cal1.timeInMillis
            (diffMillis / (24L * 60L * 60L * 1000L)).toInt()
        } catch (_: Exception) {
            Int.MAX_VALUE
        }
    }

    fun recentWeekDayLabels(): List<Pair<String, String>> {
        // Returns list of (yyyy-MM-dd, short Vietnamese day label) for the last 7 days ending today
        val dayLabels = mapOf(
            Calendar.MONDAY to "T2",
            Calendar.TUESDAY to "T3",
            Calendar.WEDNESDAY to "T4",
            Calendar.THURSDAY to "T5",
            Calendar.FRIDAY to "T6",
            Calendar.SATURDAY to "T7",
            Calendar.SUNDAY to "CN"
        )
        val result = mutableListOf<Pair<String, String>>()
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -6)
        repeat(7) {
            val dateStr = dateFormat.format(cal.time)
            val label = dayLabels[cal.get(Calendar.DAY_OF_WEEK)] ?: ""
            result.add(dateStr to label)
            cal.add(Calendar.DAY_OF_YEAR, 1)
        }
        return result
    }
}
