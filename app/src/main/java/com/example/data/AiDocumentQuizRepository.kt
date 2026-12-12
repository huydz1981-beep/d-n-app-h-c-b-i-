package com.example.data

import android.graphics.BitmapFactory
import android.util.Log
import com.example.model.DifficultyLevel
import com.example.model.ExtractionMode
import com.example.model.QuizQuestion
import com.example.model.SourceType
import com.example.model.StudyDeck
import com.example.model.StudyModule
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiDocumentQuizRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_TOTAL_BYTES = 18 * 1024 * 1024 // Keep safely under 20MB inline limit

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class MaterialAttachment(
    val displayName: String,
    val mimeType: String,
    val bytes: ByteArray
)

class AiDocumentQuizRepository {

    private val questionSchema = Schema.obj(
        properties = mapOf(
            "prompt" to Schema.string(description = "Clear multiple-choice question text in Vietnamese or the subject's language"),
            "hintOrPhonetic" to Schema.string(description = "Short IPA phonetic, formula hint, or brief context clue (empty string if none)"),
            "correctAnswer" to Schema.string(description = "The single correct answer option (concise)"),
            "distractors" to Schema.array(
                items = Schema.string(),
                description = "Exactly 3 plausible but incorrect distractor options"
            ),
            "explanation" to Schema.string(description = "Concise explanation of why the answer is right based on the material"),
            "speechText" to Schema.string(description = "English word or short phrase to pronounce aloud if this is a language question; otherwise empty string")
        )
    )

    private val moduleSchema = Schema.obj(
        properties = mapOf(
            "moduleTitle" to Schema.string(description = "Lesson/module title such as 'Phần 1: Khái niệm nền tảng'"),
            "summary" to Schema.string(description = "1-sentence summary of what this study module covers"),
            "questions" to Schema.array(
                items = questionSchema,
                description = "List of extracted or generated questions in this module (3 to 8 questions per module)"
            )
        )
    )

    private val studyDeckSchema = Schema.obj(
        properties = mapOf(
            "deckTitle" to Schema.string(description = "Descriptive title for the study deck"),
            "detectedSubject" to Schema.string(description = "Detected academic subject in Vietnamese (e.g., Tiếng Anh, Toán học, Sinh học, Lịch sử, Vật lý, Công nghệ)"),
            "filteredNoiseNote" to Schema.string(description = "Brief note summarizing what noise or irrelevant parts were filtered out, or key topics extracted"),
            "modules" to Schema.array(
                items = moduleSchema,
                description = "1 to 4 structured study modules rebuilt from the user's material"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = studyDeckSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateStudyDeck(
        userId: String,
        mode: ExtractionMode,
        subjectHint: String,
        difficulty: DifficultyLevel,
        rawText: String,
        attachments: List<MaterialAttachment>,
        onProgressText: (String) -> Unit = {}
    ): Pair<StudyDeck, String> {
        val totalBytes = attachments.sumOf { it.bytes.size }
        require(totalBytes <= MAX_TOTAL_BYTES) {
            "Tổng dung lượng tệp vượt quá giới hạn 18MB. Hãy chọn tệp nhẹ hơn hoặc tách nhỏ."
        }
        require(rawText.isNotBlank() || attachments.isNotEmpty()) {
            "Vui lòng chọn ảnh, tệp tài liệu hoặc nhập nội dung cần học."
        }

        val sourceType = when {
            attachments.any { it.mimeType.startsWith("image/") } -> SourceType.IMAGE
            attachments.isNotEmpty() -> SourceType.DOCUMENT
            else -> SourceType.TEXT
        }

        val promptContent = buildMultimodalContent(
            mode = mode,
            subjectHint = subjectHint,
            difficulty = difficulty,
            rawText = rawText,
            attachments = attachments
        )

        val jsonString = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgressText("AI đang phân tích & cấu trúc câu hỏi (${buffer.length} ký tự)...")
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI trả về nội dung trống. Vui lòng thử lại với tài liệu rõ nét hơn.")
        }

        return parseDeckJson(
            jsonString = jsonString,
            userId = userId,
            mode = mode,
            sourceType = sourceType,
            difficulty = difficulty,
            fallbackSubject = subjectHint.ifBlank { "Tổng hợp" }
        )
    }

    private fun buildMultimodalContent(
        mode: ExtractionMode,
        subjectHint: String,
        difficulty: DifficultyLevel,
        rawText: String,
        attachments: List<MaterialAttachment>
    ): Content {
        val modeInstruction = when (mode) {
            ExtractionMode.EXTRACT_QUESTIONS -> """
                NHIỆM VỤ CHÍNH (CHẾ ĐỘ LỌC & ĐỌC CÂU HỎI TỪ ẢNH/FILE ĐỀ):
                1. Quét toàn bộ ảnh chụp đề thi, bài tập, hoặc tệp tài liệu đính kèm.
                2. TỰ ĐỘNG LỌC BỎ NHIỄU: Bỏ qua tiêu đề trường lớp, số trang, mã đề, lời chào, ghi chú lề hoặc đoạn văn không phải câu hỏi ôn tập.
                3. ĐỌC TÁCH CHÍNH XÁC từng câu hỏi có trong tài liệu. Nếu câu hỏi gốc chưa có đủ 4 lựa chọn A/B/C/D (ví dụ câu tự luận, điền khuyết hoặc ảnh chỉ có đề), hãy chuyển đổi thành câu hỏi trắc nghiệm 4 đáp án hợp lý dựa đúng vào kiến thức của câu đó, xác định đáp án đúng và tạo 3 đáp án nhiễu logic.
                4. DỰNG LẠI THÀNH CÁC PHẦN BÀI HỌC (modules): Nhóm các câu hỏi đã lọc theo chủ đề hoặc mức độ (1 đến 4 phần bài học rõ ràng, tối đa 15 câu tổng cộng) để người dùng học dần.
            """.trimIndent()

            ExtractionMode.GENERATE_FROM_MATERIAL, ExtractionMode.CURATED -> """
                NHIỆM VỤ CHÍNH (CHẾ ĐỘ BIÊN SOẠN BÀI HỌC TỪ TÀI LIỆU / CHỦ ĐỀ):
                1. Đọc kỹ toàn bộ tài liệu (ảnh vở ghi, PDF bài giảng hoặc văn bản/chủ đề) người dùng cung cấp.
                2. Chắt lọc các khái niệm, công thức, từ vựng hoặc sự kiện trọng tâm nhất.
                3. Biên soạn thành 1 đến 3 phần bài học (modules) logic, mỗi phần gồm 4 đến 6 câu hỏi trắc nghiệm nhanh 4 lựa chọn sát nội dung tài liệu (tối đa 15 câu tổng cộng).
            """.trimIndent()
        }

        val instruction = """
            Bạn là trợ lý học tập thông minh cho ứng dụng game trắc nghiệm StreakStudy.
            $modeInstruction

            THÔNG TIN BỔ SUNG TỪ NGƯỜI HỌC:
            - Môn học gợi ý: ${subjectHint.ifBlank { "Tự nhận diện từ tài liệu" }}
            - Mức độ mong muốn: ${difficulty.labelVi} (${difficulty.wireValue})
            ${if (rawText.isNotBlank()) "- Ghi chú / Nội dung văn bản kèm theo:\n$rawText" else ""}

            QUY TẮC ĐẦU RA:
            - Trả về JSON đúng schema đã khai báo.
            - Đáp án đúng và 3 đáp án nhiễu (distractors) phải ngắn gọn, rõ ràng, không trùng lặp nhau, phù hợp để người chơi đọc nhanh trong 15 giây.
            - Giải thích (explanation) ngắn gọn 1-2 câu bằng tiếng Việt, nêu rõ căn cứ từ tài liệu.
            - Nếu câu hỏi kiểm tra từ vựng/câu tiếng Anh hoặc ngoại ngữ, điền từ/cụm từ tiếng Anh cần phát âm vào `speechText`, ngược lại để chuỗi rỗng "".
        """.trimIndent()

        return content {
            text(instruction)
            attachments.forEach { file ->
                if (file.mimeType.startsWith("image/")) {
                    val bitmap = BitmapFactory.decodeByteArray(file.bytes, 0, file.bytes.size)
                    if (bitmap != null) {
                        image(bitmap)
                    } else {
                        inlineData(file.bytes, file.mimeType)
                    }
                } else {
                    inlineData(file.bytes, file.mimeType)
                }
            }
        }
    }

    private fun parseDeckJson(
        jsonString: String,
        userId: String,
        mode: ExtractionMode,
        sourceType: SourceType,
        difficulty: DifficultyLevel,
        fallbackSubject: String
    ): Pair<StudyDeck, String> {
        val root = JSONObject(jsonString)
        val deckTitle = root.optString("deckTitle", "Bộ bài học AI")
            .trim().ifBlank { "Bộ bài học AI" }.take(120)
        val detectedSubject = root.optString("detectedSubject", fallbackSubject)
            .trim().ifBlank { fallbackSubject }.take(50)
        val filteredNote = root.optString("filteredNoiseNote", "").trim()

        val modulesArray = root.optJSONArray("modules")
            ?: throw IllegalStateException("AI chưa tạo được phần bài học từ tài liệu này.")

        val parsedModules = mutableListOf<StudyModule>()
        for (i in 0 until minOf(modulesArray.length(), 5)) {
            val modObj = modulesArray.optJSONObject(i) ?: continue
            val modTitle = modObj.optString("moduleTitle", "Phần ${i + 1}")
                .trim().ifBlank { "Phần ${i + 1}" }.take(120)
            val modSummary = modObj.optString("summary", "").trim().take(240)
            val qArray = modObj.optJSONArray("questions") ?: continue

            val parsedQuestions = mutableListOf<QuizQuestion>()
            for (j in 0 until minOf(qArray.length(), 15)) {
                val qObj = qArray.optJSONObject(j) ?: continue
                val prompt = qObj.optString("prompt", "").trim()
                val correct = qObj.optString("correctAnswer", "").trim()
                if (prompt.isBlank() || correct.isBlank()) continue

                val distArray = qObj.optJSONArray("distractors")
                val distractors = mutableListOf<String>()
                if (distArray != null) {
                    for (k in 0 until distArray.length()) {
                        val opt = distArray.optString(k, "").trim()
                        if (opt.isNotBlank() && opt != correct && opt !in distractors) {
                            distractors.add(opt)
                        }
                    }
                }
                while (distractors.size < 3) {
                    distractors.add("Phương án khác ${distractors.size + 1}")
                }

                parsedQuestions.add(
                    QuizQuestion(
                        prompt = prompt,
                        hintOrPhonetic = qObj.optString("hintOrPhonetic", "").trim(),
                        correctAnswer = correct,
                        distractors = distractors.take(3),
                        explanation = qObj.optString("explanation", "Đáp án đúng là: $correct").trim(),
                        speechText = qObj.optString("speechText", "").trim()
                    )
                )
            }

            if (parsedQuestions.isNotEmpty()) {
                parsedModules.add(
                    StudyModule(
                        moduleTitle = modTitle,
                        summary = modSummary,
                        questions = parsedQuestions
                    )
                )
            }
        }

        if (parsedModules.isEmpty()) {
            throw IllegalStateException("Không đọc được câu hỏi hợp lệ từ tài liệu. Hãy thử ảnh rõ chữ hơn.")
        }

        val totalQ = parsedModules.sumOf { it.questions.size }.coerceIn(1, 75)
        val deck = StudyDeck(
            userId = userId,
            title = deckTitle,
            subject = detectedSubject,
            extractionMode = mode.wireValue,
            sourceType = sourceType.wireValue,
            difficulty = difficulty.wireValue,
            modules = parsedModules,
            totalQuestions = totalQ,
            bestScore = 0,
            timesPlayed = 0
        )
        return deck to filteredNote
    }
}
