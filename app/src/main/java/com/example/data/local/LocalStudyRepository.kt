package com.example.data.local

import android.content.Context
import com.example.data.StarterDeckRepository
import com.example.model.QuizLog
import com.example.model.QuizQuestion
import com.example.model.StudyDeck
import com.example.model.StudyModule
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

class LocalStudyRepository(
    private val dao: LocalStudyDao
) {
    constructor(context: Context) : this(
        LocalStudyDatabase.getInstance(context).localStudyDao()
    )

    fun observeStudyDecks(userId: String): Flow<List<StudyDeck>> {
        return dao.observeDecks(userId).map { rows ->
            rows.map(::entityToDeck)
        }
    }

    fun observeQuizLogs(userId: String): Flow<List<QuizLog>> {
        return dao.observeQuizLogs(userId).map { rows ->
            rows.map(::entityToLog)
        }
    }

    suspend fun ensureStarterDecks(userId: String) {
        if (dao.countDecks(userId) == 0) {
            val now = System.currentTimeMillis()
            val starters = StarterDeckRepository.buildStarterDecks(userId).mapIndexed { idx, deck ->
                deckToEntity(
                    uid = userId,
                    deckId = "starter_${userId.take(12)}_${idx + 1}",
                    deck = deck,
                    createdAtMillis = now - (idx * 1000L),
                    updatedAtMillis = now - (idx * 1000L)
                )
            }
            dao.upsertDecks(starters)
        }
    }

    suspend fun saveStudyDeck(userId: String, deck: StudyDeck): String {
        val now = System.currentTimeMillis()
        val deckId = deck.id.ifBlank { "local_${UUID.randomUUID().toString().take(12)}" }
        val entity = deckToEntity(
            uid = userId,
            deckId = deckId,
            deck = deck,
            createdAtMillis = now,
            updatedAtMillis = now
        )
        dao.upsertDeck(entity)
        return deckId
    }

    suspend fun deleteStudyDeck(userId: String, deckId: String) {
        dao.deleteDeck(userId, deckId)
    }

    suspend fun recordQuizLogAndDeckStats(
        userId: String,
        deck: StudyDeck,
        moduleTitle: String,
        correctCount: Int,
        totalCount: Int,
        xpEarned: Int,
        maxCombo: Int,
        completedDate: String
    ) {
        val now = System.currentTimeMillis()
        val scorePercent = ((correctCount * 100f) / totalCount.coerceAtLeast(1)).toInt().coerceIn(0, 100)

        val logEntity = LocalQuizLogEntity(
            id = "log_${UUID.randomUUID().toString().take(12)}",
            userId = userId,
            deckId = deck.id.ifBlank { "quick_play" }.take(128),
            deckTitle = deck.title.trim().ifBlank { "Bộ bài học" }.take(120),
            moduleTitle = moduleTitle.trim().ifBlank { "Lượt chơi nhanh" }.take(120),
            subject = deck.subject.trim().ifBlank { "Tổng hợp" }.take(50),
            correctCount = correctCount,
            totalCount = totalCount,
            xpEarned = xpEarned,
            maxCombo = maxCombo,
            completedDate = completedDate,
            createdAtMillis = now
        )
        dao.insertQuizLog(logEntity)

        if (deck.id.isNotBlank()) {
            val existing = dao.getDeck(userId, deck.id)
            if (existing != null) {
                dao.upsertDeck(
                    existing.copy(
                        bestScore = maxOf(existing.bestScore, scorePercent).coerceIn(0, 100),
                        timesPlayed = (existing.timesPlayed + 1).coerceAtMost(100000),
                        updatedAtMillis = now
                    )
                )
            }
        }
    }

    private fun deckToEntity(
        uid: String,
        deckId: String,
        deck: StudyDeck,
        createdAtMillis: Long,
        updatedAtMillis: Long
    ): LocalStudyDeckEntity {
        return LocalStudyDeckEntity(
            id = deckId,
            userId = uid,
            title = deck.title,
            subject = deck.subject,
            extractionMode = deck.extractionMode,
            sourceType = deck.sourceType,
            difficulty = deck.difficulty,
            modulesJson = encodeModules(deck.modules),
            totalQuestions = deck.totalQuestions,
            bestScore = deck.bestScore,
            timesPlayed = deck.timesPlayed,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = updatedAtMillis
        )
    }

    private fun entityToDeck(entity: LocalStudyDeckEntity): StudyDeck {
        val modules = decodeModules(entity.modulesJson)
        return StudyDeck(
            id = entity.id,
            userId = entity.userId,
            title = entity.title,
            subject = entity.subject,
            extractionMode = entity.extractionMode,
            sourceType = entity.sourceType,
            difficulty = entity.difficulty,
            modules = modules,
            totalQuestions = entity.totalQuestions.takeIf { it > 0 } ?: modules.sumOf { it.questions.size },
            bestScore = entity.bestScore,
            timesPlayed = entity.timesPlayed,
            createdAt = Timestamp(Date(entity.createdAtMillis)),
            updatedAt = Timestamp(Date(entity.updatedAtMillis))
        )
    }

    private fun entityToLog(entity: LocalQuizLogEntity): QuizLog {
        return QuizLog(
            id = entity.id,
            userId = entity.userId,
            deckId = entity.deckId,
            deckTitle = entity.deckTitle,
            moduleTitle = entity.moduleTitle,
            subject = entity.subject,
            correctCount = entity.correctCount,
            totalCount = entity.totalCount,
            xpEarned = entity.xpEarned,
            maxCombo = entity.maxCombo,
            completedDate = entity.completedDate,
            createdAt = Timestamp(Date(entity.createdAtMillis))
        )
    }

    private fun encodeModules(modules: List<StudyModule>): String {
        val array = JSONArray()
        modules.forEach { mod ->
            val qArray = JSONArray()
            mod.questions.forEach { q ->
                qArray.put(
                    JSONObject().apply {
                        put("prompt", q.prompt)
                        put("hintOrPhonetic", q.hintOrPhonetic)
                        put("correctAnswer", q.correctAnswer)
                        put("distractors", JSONArray(q.distractors))
                        put("explanation", q.explanation)
                        put("speechText", q.speechText)
                    }
                )
            }
            array.put(
                JSONObject().apply {
                    put("moduleTitle", mod.moduleTitle)
                    put("summary", mod.summary)
                    put("questions", qArray)
                }
            )
        }
        return array.toString()
    }

    private fun decodeModules(rawJson: String): List<StudyModule> {
        return try {
            val array = JSONArray(rawJson)
            (0 until array.length()).mapNotNull { mIdx ->
                val mObj = array.optJSONObject(mIdx) ?: return@mapNotNull null
                val qArray = mObj.optJSONArray("questions") ?: JSONArray()
                val questions = (0 until qArray.length()).mapNotNull { qIdx ->
                    val qObj = qArray.optJSONObject(qIdx) ?: return@mapNotNull null
                    val dArray = qObj.optJSONArray("distractors") ?: JSONArray()
                    val distractors = (0 until dArray.length()).map { dArray.optString(it) }
                    QuizQuestion(
                        prompt = qObj.optString("prompt"),
                        hintOrPhonetic = qObj.optString("hintOrPhonetic"),
                        correctAnswer = qObj.optString("correctAnswer"),
                        distractors = distractors,
                        explanation = qObj.optString("explanation"),
                        speechText = qObj.optString("speechText")
                    )
                }
                StudyModule(
                    moduleTitle = mObj.optString("moduleTitle"),
                    summary = mObj.optString("summary"),
                    questions = questions
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
