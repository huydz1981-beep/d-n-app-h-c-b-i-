package com.example.data

import com.example.model.AnomalyLog
import com.example.model.QuizLog
import com.example.model.StudyDeck
import com.example.model.UserProfile
import java.security.MessageDigest

object MySqlExportGenerator {

    fun generateSqlDump(
        profile: UserProfile?,
        decks: List<StudyDeck>,
        logs: List<QuizLog>,
        anomalyLogs: List<AnomalyLog> = emptyList()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("-- =========================================================")
        sb.appendLine("-- StreakStudy - MySQL 8.0 / HeidiSQL Export Script")
        sb.appendLine("-- Chay truc tiep file nay trong HeidiSQL (F9)")
        sb.appendLine("-- =========================================================")
        sb.appendLine()
        sb.appendLine("CREATE DATABASE IF NOT EXISTS `streakstudy_db`")
        sb.appendLine("  CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;")
        sb.appendLine("USE `streakstudy_db`;")
        sb.appendLine()
        sb.appendLine("CREATE TABLE IF NOT EXISTS `users` (")
        sb.appendLine("  `user_id` VARCHAR(128) NOT NULL PRIMARY KEY,")
        sb.appendLine("  `display_name` VARCHAR(60) NOT NULL,")
        sb.appendLine("  `current_streak` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  `longest_streak` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  `total_xp` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  `freeze_count` INT NOT NULL DEFAULT 1,")
        sb.appendLine("  `last_completed_date` VARCHAR(20) NOT NULL DEFAULT '',")
        sb.appendLine("  `questions_answered_count` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  `daily_lives` INT NOT NULL DEFAULT 10,")
        sb.appendLine("  `lives_reset_date` VARCHAR(20) NOT NULL DEFAULT '',")
        sb.appendLine("  `updated_at` TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP")
        sb.appendLine(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;")
        sb.appendLine()
        sb.appendLine("CREATE TABLE IF NOT EXISTS `study_decks` (")
        sb.appendLine("  `deck_id` VARCHAR(128) NOT NULL PRIMARY KEY,")
        sb.appendLine("  `user_id` VARCHAR(128) NOT NULL,")
        sb.appendLine("  `title` VARCHAR(120) NOT NULL,")
        sb.appendLine("  `subject` VARCHAR(50) NOT NULL,")
        sb.appendLine("  `extraction_mode` VARCHAR(32) NOT NULL,")
        sb.appendLine("  `source_type` VARCHAR(24) NOT NULL,")
        sb.appendLine("  `difficulty` VARCHAR(24) NOT NULL,")
        sb.appendLine("  `total_questions` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  `best_score` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  `times_played` INT NOT NULL DEFAULT 0,")
        sb.appendLine("  CONSTRAINT `fk_decks_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`user_id`) ON DELETE CASCADE")
        sb.appendLine(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;")
        sb.appendLine()
        sb.appendLine("CREATE TABLE IF NOT EXISTS `study_modules` (")
        sb.appendLine("  `module_id` VARCHAR(128) NOT NULL PRIMARY KEY,")
        sb.appendLine("  `deck_id` VARCHAR(128) NOT NULL,")
        sb.appendLine("  `module_order` INT NOT NULL,")
        sb.appendLine("  `module_title` VARCHAR(120) NOT NULL,")
        sb.appendLine("  `summary` VARCHAR(255) NOT NULL DEFAULT '',")
        sb.appendLine("  CONSTRAINT `fk_modules_deck` FOREIGN KEY (`deck_id`) REFERENCES `study_decks`(`deck_id`) ON DELETE CASCADE")
        sb.appendLine(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;")
        sb.appendLine()
        sb.appendLine("CREATE TABLE IF NOT EXISTS `quiz_questions` (")
        sb.appendLine("  `question_id` VARCHAR(128) NOT NULL PRIMARY KEY,")
        sb.appendLine("  `module_id` VARCHAR(128) NOT NULL,")
        sb.appendLine("  `question_order` INT NOT NULL,")
        sb.appendLine("  `prompt` TEXT NOT NULL,")
        sb.appendLine("  `hint_or_phonetic` VARCHAR(255) NOT NULL DEFAULT '',")
        sb.appendLine("  `correct_answer` VARCHAR(255) NOT NULL,")
        sb.appendLine("  `distractor_1` VARCHAR(255) NOT NULL,")
        sb.appendLine("  `distractor_2` VARCHAR(255) NOT NULL,")
        sb.appendLine("  `distractor_3` VARCHAR(255) NOT NULL,")
        sb.appendLine("  `explanation` TEXT NOT NULL,")
        sb.appendLine("  `speech_text` VARCHAR(255) NOT NULL DEFAULT '',")
        sb.appendLine("  CONSTRAINT `fk_questions_module` FOREIGN KEY (`module_id`) REFERENCES `study_modules`(`module_id`) ON DELETE CASCADE")
        sb.appendLine(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;")
        sb.appendLine()
        sb.appendLine("CREATE TABLE IF NOT EXISTS `quiz_logs` (")
        sb.appendLine("  `log_id` VARCHAR(128) NOT NULL PRIMARY KEY,")
        sb.appendLine("  `user_id` VARCHAR(128) NOT NULL,")
        sb.appendLine("  `deck_id` VARCHAR(128) NOT NULL,")
        sb.appendLine("  `deck_title` VARCHAR(120) NOT NULL,")
        sb.appendLine("  `module_title` VARCHAR(120) NOT NULL,")
        sb.appendLine("  `subject` VARCHAR(50) NOT NULL,")
        sb.appendLine("  `correct_count` INT NOT NULL,")
        sb.appendLine("  `total_count` INT NOT NULL,")
        sb.appendLine("  `xp_earned` INT NOT NULL,")
        sb.appendLine("  `max_combo` INT NOT NULL,")
        sb.appendLine("  `completed_date` VARCHAR(20) NOT NULL,")
        sb.appendLine("  CONSTRAINT `fk_logs_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`user_id`) ON DELETE CASCADE")
        sb.appendLine(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;")
        sb.appendLine()
        sb.appendLine("CREATE TABLE IF NOT EXISTS `anomaly_logs` (")
        sb.appendLine("  `anomaly_id` VARCHAR(128) NOT NULL PRIMARY KEY,")
        sb.appendLine("  `user_id` VARCHAR(128) NOT NULL,")
        sb.appendLine("  `event_type` VARCHAR(48) NOT NULL,")
        sb.appendLine("  `severity` VARCHAR(16) NOT NULL,")
        sb.appendLine("  `description` VARCHAR(255) NOT NULL,")
        sb.appendLine("  `detected_date` VARCHAR(20) NOT NULL,")
        sb.appendLine("  CONSTRAINT `fk_anomaly_user` FOREIGN KEY (`user_id`) REFERENCES `users`(`user_id`) ON DELETE CASCADE")
        sb.appendLine(") ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;")
        sb.appendLine()

        if (profile != null && profile.userId.isNotBlank()) {
            val effectiveLives = profile.effectiveDailyLives()
            val resetDate = profile.livesResetDate.ifBlank { com.example.model.DateUtils.todayString() }
            sb.appendLine("-- 1. User Profile & Streak Data")
            sb.appendLine(
                "INSERT INTO `users` (`user_id`, `display_name`, `current_streak`, `longest_streak`, `total_xp`, `freeze_count`, `last_completed_date`, `questions_answered_count`, `daily_lives`, `lives_reset_date`) VALUES (" +
                    "${sqlStr(profile.userId)}, ${sqlStr(profile.displayName)}, ${profile.currentStreak}, ${profile.longestStreak}, ${profile.totalXp}, ${profile.freezeCount}, ${sqlStr(profile.lastCompletedDate)}, ${profile.questionsAnsweredCount}, $effectiveLives, ${sqlStr(resetDate)}" +
                    ") ON DUPLICATE KEY UPDATE " +
                    "`display_name`=VALUES(`display_name`), `current_streak`=VALUES(`current_streak`), `longest_streak`=VALUES(`longest_streak`), `total_xp`=VALUES(`total_xp`), `freeze_count`=VALUES(`freeze_count`), `last_completed_date`=VALUES(`last_completed_date`), `questions_answered_count`=VALUES(`questions_answered_count`), `daily_lives`=VALUES(`daily_lives`), `lives_reset_date`=VALUES(`lives_reset_date`);"
            )
            sb.appendLine()

            if (decks.isNotEmpty()) {
                sb.appendLine("-- 2. Study Decks, Modules & Questions")
                decks.forEach { deck ->
                    val deckId = deck.id.ifBlank { stableHash(deck.title) }
                    sb.appendLine(
                        "INSERT INTO `study_decks` (`deck_id`, `user_id`, `title`, `subject`, `extraction_mode`, `source_type`, `difficulty`, `total_questions`, `best_score`, `times_played`) VALUES (" +
                            "${sqlStr(deckId)}, ${sqlStr(profile.userId)}, ${sqlStr(deck.title)}, ${sqlStr(deck.subject)}, ${sqlStr(deck.extractionMode)}, ${sqlStr(deck.sourceType)}, ${sqlStr(deck.difficulty)}, ${deck.totalQuestions}, ${deck.bestScore}, ${deck.timesPlayed}" +
                            ") ON DUPLICATE KEY UPDATE " +
                            "`title`=VALUES(`title`), `subject`=VALUES(`subject`), `total_questions`=VALUES(`total_questions`), `best_score`=VALUES(`best_score`), `times_played`=VALUES(`times_played`);"
                    )
                    deck.modules.forEachIndexed { mIdx, module ->
                        val moduleId = "${deckId}_m${mIdx + 1}".take(128)
                        sb.appendLine(
                            "INSERT INTO `study_modules` (`module_id`, `deck_id`, `module_order`, `module_title`, `summary`) VALUES (" +
                                "${sqlStr(moduleId)}, ${sqlStr(deckId)}, ${mIdx + 1}, ${sqlStr(module.moduleTitle)}, ${sqlStr(module.summary)}" +
                                ") ON DUPLICATE KEY UPDATE `module_title`=VALUES(`module_title`), `summary`=VALUES(`summary`);"
                        )
                        module.questions.forEachIndexed { qIdx, q ->
                            val qId = "${moduleId}_q${qIdx + 1}".take(128)
                            val d1 = q.distractors.getOrElse(0) { "" }
                            val d2 = q.distractors.getOrElse(1) { "" }
                            val d3 = q.distractors.getOrElse(2) { "" }
                            sb.appendLine(
                                "INSERT INTO `quiz_questions` (`question_id`, `module_id`, `question_order`, `prompt`, `hint_or_phonetic`, `correct_answer`, `distractor_1`, `distractor_2`, `distractor_3`, `explanation`, `speech_text`) VALUES (" +
                                    "${sqlStr(qId)}, ${sqlStr(moduleId)}, ${qIdx + 1}, ${sqlStr(q.prompt)}, ${sqlStr(q.hintOrPhonetic)}, ${sqlStr(q.correctAnswer)}, ${sqlStr(d1)}, ${sqlStr(d2)}, ${sqlStr(d3)}, ${sqlStr(q.explanation)}, ${sqlStr(q.speechText)}" +
                                    ") ON DUPLICATE KEY UPDATE `prompt`=VALUES(`prompt`), `correct_answer`=VALUES(`correct_answer`), `explanation`=VALUES(`explanation`);"
                            )
                        }
                    }
                }
                sb.appendLine()
            }

            if (logs.isNotEmpty()) {
                sb.appendLine("-- 3. Quiz Session Logs")
                logs.forEach { log ->
                    val logId = log.id.ifBlank { stableHash("${log.deckId}_${log.completedDate}_${log.xpEarned}") }
                    sb.appendLine(
                        "INSERT INTO `quiz_logs` (`log_id`, `user_id`, `deck_id`, `deck_title`, `module_title`, `subject`, `correct_count`, `total_count`, `xp_earned`, `max_combo`, `completed_date`) VALUES (" +
                            "${sqlStr(logId)}, ${sqlStr(profile.userId)}, ${sqlStr(log.deckId)}, ${sqlStr(log.deckTitle)}, ${sqlStr(log.moduleTitle)}, ${sqlStr(log.subject)}, ${log.correctCount}, ${log.totalCount}, ${log.xpEarned}, ${log.maxCombo}, ${sqlStr(log.completedDate)}" +
                            ") ON DUPLICATE KEY UPDATE `xp_earned`=VALUES(`xp_earned`);"
                    )
                }
                sb.appendLine()
            }

            if (anomalyLogs.isNotEmpty()) {
                sb.appendLine("-- 4. Server Unusual Activity Logs")
                anomalyLogs.forEach { anomaly ->
                    val anomId = anomaly.id.ifBlank { stableHash("${anomaly.eventType}_${anomaly.detectedDate}_${anomaly.description}") }
                    sb.appendLine(
                        "INSERT INTO `anomaly_logs` (`anomaly_id`, `user_id`, `event_type`, `severity`, `description`, `detected_date`) VALUES (" +
                            "${sqlStr(anomId)}, ${sqlStr(profile.userId)}, ${sqlStr(anomaly.eventType)}, ${sqlStr(anomaly.severity)}, ${sqlStr(anomaly.description)}, ${sqlStr(anomaly.detectedDate)}" +
                            ") ON DUPLICATE KEY UPDATE `description`=VALUES(`description`);"
                    )
                }
            }
        }
        return sb.toString()
    }

    private fun sqlStr(value: String): String {
        val escaped = value
            .replace("\\", "\\\\")
            .replace("'", "\\'")
            .replace("\n", "\\n")
            .replace("\r", "\\r")
            .replace("\u0000", "")
        return "'$escaped'"
    }

    private fun stableHash(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }
}
