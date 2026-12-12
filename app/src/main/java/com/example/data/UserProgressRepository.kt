package com.example.data

import android.content.Context
import com.example.R
import com.example.data.local.LocalStudyRepository
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AnomalyLog
import com.example.model.AnomalySeverity
import com.example.model.AnomalyType
import com.example.model.DAILY_MAX_LIVES
import com.example.model.DateUtils
import com.example.model.QuizLog
import com.example.model.StreakUpdateSummary
import com.example.model.StudyDeck
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Hybrid repository:
 * - Heavy AI-generated decks, starter decks, and quiz history are stored locally on the user's
 *   device via Room ([LocalStudyRepository]) to minimize cloud server storage/load.
 * - Cloud Firestore stores only lightweight user profile stats (streak, XP, daily lives) and
 *   unusual activity audit logs ([AnomalyLog]). Credentials/passwords are managed securely by Firebase Auth.
 */
class UserProgressRepository(
    private val db: FirebaseFirestore,
    private val localStudyRepository: LocalStudyRepository,
    private val auth: FirebaseAuth = Firebase.auth
) : StudyProgressGateway {

    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localStudyRepository = LocalStudyRepository(context.applicationContext)
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Người dùng cần đăng nhập Google trước khi truy cập dữ liệu.")
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID mismatch" }
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeStudyDecks(userId: String): Flow<List<StudyDeck>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID mismatch" }
        emitAll(localStudyRepository.observeStudyDecks(uid))
    }

    override fun observeQuizLogs(userId: String): Flow<List<QuizLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID mismatch" }
        emitAll(localStudyRepository.observeQuizLogs(uid))
    }

    override fun observeAnomalyLogs(userId: String): Flow<List<AnomalyLog>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "UID mismatch" }
        val path = "users/$uid/anomalyLogs"
        emitAll(
            db.collection("users").document(uid).collection("anomalyLogs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AnomalyLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val toLog = firestoreError ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureUserProfileAndStarterDecks(displayName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            val snapshot = userRef.get().await()
            if (!snapshot.exists()) {
                val safeName = displayName.trim().ifBlank { "Bạn học mới" }.take(60)
                val today = DateUtils.todayString()
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "currentStreak" to 0,
                    "longestStreak" to 0,
                    "totalXp" to 0,
                    "freezeCount" to 1,
                    "lastCompletedDate" to "",
                    "weeklyActiveDates" to emptyList<String>(),
                    "questionsAnsweredCount" to 0,
                    "dailyLives" to DAILY_MAX_LIVES,
                    "livesResetDate" to today,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(profilePayload).await()
            }

            // Seed starter decks locally on device (Room SQLite) instead of Cloud Firestore
            localStudyRepository.ensureStarterDecks(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveStudyDeck(deck: StudyDeck): Result<String> {
        return try {
            val uid = requireUserId()
            require(deck.modules.isNotEmpty()) { "Bộ bài phải có ít nhất 1 phần học." }
            val boundedModules = deck.modules.take(5).map { mod ->
                mod.copy(
                    moduleTitle = mod.moduleTitle.trim().ifBlank { "Phần bài học" }.take(120),
                    summary = mod.summary.trim().take(240),
                    questions = mod.questions.take(15).filter {
                        it.prompt.isNotBlank() && it.correctAnswer.isNotBlank()
                    }
                )
            }.filter { it.questions.isNotEmpty() }

            require(boundedModules.isNotEmpty()) { "Không có câu hỏi hợp lệ để lưu." }
            val totalQ = boundedModules.sumOf { it.questions.size }.coerceIn(1, 75)

            val normalizedDeck = deck.copy(
                userId = uid,
                title = deck.title.trim().ifBlank { "Bộ bài học mới" }.take(120),
                subject = deck.subject.trim().ifBlank { "Tổng hợp" }.take(50),
                modules = boundedModules,
                totalQuestions = totalQ
            )
            // Store AI-processed study content directly on user's device to avoid overloading server
            val savedId = localStudyRepository.saveStudyDeck(uid, normalizedDeck)
            Result.success(savedId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteStudyDeck(deckId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(deckId.isNotBlank()) { "Deck ID trống." }
            localStudyRepository.deleteStudyDeck(uid, deckId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun recordQuizCompletion(
        currentProfile: UserProfile,
        deck: StudyDeck,
        moduleTitle: String,
        correctCount: Int,
        totalCount: Int,
        xpEarned: Int,
        maxCombo: Int
    ): Result<StreakUpdateSummary> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}"
        return try {
            val uid = requireUserId()
            val today = DateUtils.todayString()
            val userRef = db.collection("users").document(uid)
            path = userRef.path

            val safeTotal = totalCount.coerceIn(1, 100)
            val safeCorrect = correctCount.coerceIn(0, safeTotal)
            val safeXp = xpEarned.coerceIn(0, 10000)
            val safeCombo = maxCombo.coerceIn(0, 100)

            // 1. Save detailed quiz log & deck stats locally on device (Room SQLite)
            localStudyRepository.recordQuizLogAndDeckStats(
                userId = uid,
                deck = deck,
                moduleTitle = moduleTitle,
                correctCount = safeCorrect,
                totalCount = safeTotal,
                xpEarned = safeXp,
                maxCombo = safeCombo,
                completedDate = today
            )

            // 2. Calculate Streak & Daily Lives transition from latest server profile
            val latestProfile = userRef.get().await()
                .takeIf { it.exists() }
                ?.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: currentProfile

            val computed = StreakCalculator.computeNextState(
                currentProfile = latestProfile,
                correctCount = safeCorrect,
                totalCount = safeTotal,
                xpEarned = safeXp,
                today = today
            )

            userRef.update(
                mapOf(
                    "currentStreak" to computed.currentStreak,
                    "longestStreak" to computed.longestStreak,
                    "totalXp" to computed.totalXp,
                    "freezeCount" to computed.freezeCount,
                    "lastCompletedDate" to computed.lastCompletedDate,
                    "weeklyActiveDates" to computed.weeklyActiveDates,
                    "questionsAnsweredCount" to computed.questionsAnsweredCount,
                    "dailyLives" to computed.dailyLives,
                    "livesResetDate" to computed.livesResetDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(computed.summary)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun logAnomaly(
        type: AnomalyType,
        severity: AnomalySeverity,
        description: String
    ): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauth"}/anomalyLogs"
        return try {
            val uid = requireUserId()
            val today = DateUtils.todayString()
            val safeDesc = description.trim().ifBlank { type.labelVi }.take(240)
            val docRef = db.collection("users").document(uid).collection("anomalyLogs").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "eventType" to type.wireValue,
                "severity" to severity.wireValue,
                "description" to safeDesc,
                "detectedDate" to today,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
