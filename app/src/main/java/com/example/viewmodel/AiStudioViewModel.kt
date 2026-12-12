package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiDocumentQuizRepository
import com.example.data.MaterialAttachment
import com.example.data.StudyProgressGateway
import com.example.model.AnomalySeverity
import com.example.model.AnomalyType
import com.example.model.DifficultyLevel
import com.example.model.ExtractionMode
import com.example.model.StudyDeck
import com.example.model.StudyModule
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

private const val TAG = "AiStudioVM"
private const val MAX_SINGLE_FILE_BYTES = 15 * 1024 * 1024

sealed interface AiStudioStatus {
    data object Editing : AiStudioStatus
    data class Processing(val progressText: String) : AiStudioStatus
    data class Preview(
        val deck: StudyDeck,
        val filteredNoiseNote: String,
        val selectedKeys: Set<String>
    ) : AiStudioStatus
    data object Saving : AiStudioStatus
    data class Error(val message: String) : AiStudioStatus
}

data class AiStudioUiState(
    val mode: ExtractionMode = ExtractionMode.EXTRACT_QUESTIONS,
    val subjectHint: String = "",
    val difficulty: DifficultyLevel = DifficultyLevel.INTERMEDIATE,
    val rawText: String = "",
    val attachments: List<MaterialAttachment> = emptyList(),
    val status: AiStudioStatus = AiStudioStatus.Editing
)

class AiStudioViewModel(
    private val aiRepository: AiDocumentQuizRepository,
    private val progressRepository: StudyProgressGateway,
    private val currentUserId: String
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiStudioUiState())
    val uiState: StateFlow<AiStudioUiState> = _uiState.asStateFlow()

    private val recentScanTimestamps = mutableListOf<Long>()

    fun setMode(mode: ExtractionMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    fun setSubjectHint(subject: String) {
        _uiState.update { it.copy(subjectHint = subject.take(50)) }
    }

    fun setDifficulty(difficulty: DifficultyLevel) {
        _uiState.update { it.copy(difficulty = difficulty) }
    }

    fun setRawText(text: String) {
        _uiState.update { it.copy(rawText = text.take(12000)) }
    }

    fun removeAttachment(index: Int) {
        _uiState.update { state ->
            state.copy(
                attachments = state.attachments.filterIndexed { idx, _ -> idx != index }
            )
        }
    }

    fun resetToEditing() {
        _uiState.update { it.copy(status = AiStudioStatus.Editing) }
    }

    fun addImagesFromUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                uris.take(3).mapNotNull { uri ->
                    readAndCompressImage(context, uri)
                }
            }
            if (loaded.isEmpty()) {
                _uiState.update {
                    it.copy(status = AiStudioStatus.Error("Không đọc được ảnh đã chọn. Hãy thử ảnh khác."))
                }
            } else {
                _uiState.update { state ->
                    val merged = (state.attachments + loaded).take(3)
                    state.copy(attachments = merged, status = AiStudioStatus.Editing)
                }
            }
        }
    }

    fun addDocumentFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loadedResult = withContext(Dispatchers.IO) {
                readDocument(context, uri)
            }
            loadedResult.onSuccess { attachment ->
                _uiState.update { state ->
                    val merged = (state.attachments + attachment).take(3)
                    state.copy(attachments = merged, status = AiStudioStatus.Editing)
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(status = AiStudioStatus.Error(err.localizedMessage ?: "Không đọc được tệp tài liệu."))
                }
            }
        }
    }

    fun analyzeAndBuildModules() {
        val snapshot = _uiState.value
        if (snapshot.rawText.isBlank() && snapshot.attachments.isEmpty()) {
            _uiState.update {
                it.copy(status = AiStudioStatus.Error("Hãy chọn ảnh chụp đề, tệp PDF/TXT hoặc dán nội dung bài học."))
            }
            return
        }

        val nowMs = System.currentTimeMillis()
        recentScanTimestamps.removeAll { nowMs - it > 120_000L }
        recentScanTimestamps.add(nowMs)
        val scanBurstCount = recentScanTimestamps.size

        viewModelScope.launch {
            if (scanBurstCount >= 4) {
                progressRepository.logAnomaly(
                    type = AnomalyType.RAPID_AI_SCAN_BURST,
                    severity = AnomalySeverity.MEDIUM,
                    description = "Gửi $scanBurstCount lần yêu cầu AI xử lý ảnh/tài liệu liên tiếp trong 2 phút."
                )
            }
            _uiState.update {
                it.copy(status = AiStudioStatus.Processing("Đang gửi tài liệu tới AI để nhận diện & lọc câu hỏi..."))
            }
            try {
                val (deck, note) = aiRepository.generateStudyDeck(
                    userId = currentUserId,
                    mode = snapshot.mode,
                    subjectHint = snapshot.subjectHint,
                    difficulty = snapshot.difficulty,
                    rawText = snapshot.rawText,
                    attachments = snapshot.attachments,
                    onProgressText = { progress ->
                        _uiState.update { state ->
                            if (state.status is AiStudioStatus.Processing) {
                                state.copy(status = AiStudioStatus.Processing(progress))
                            } else state
                        }
                    }
                )
                val allKeys = buildSet {
                    deck.modules.forEachIndexed { mIdx, mod ->
                        mod.questions.forEachIndexed { qIdx, _ ->
                            add("$mIdx:$qIdx")
                        }
                    }
                }
                _uiState.update {
                    it.copy(
                        status = AiStudioStatus.Preview(
                            deck = deck,
                            filteredNoiseNote = note,
                            selectedKeys = allKeys
                        )
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out", e)
                _uiState.update {
                    it.copy(status = AiStudioStatus.Error("AI xử lý quá thời gian chờ. Hãy giảm số ảnh/trang hoặc thử lại."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI extraction failed", e)
                _uiState.update {
                    it.copy(
                        status = AiStudioStatus.Error(
                            e.localizedMessage ?: "Không thể phân tích tài liệu lúc này. Vui lòng thử lại."
                        )
                    )
                }
            }
        }
    }

    fun toggleQuestionSelection(moduleIndex: Int, questionIndex: Int) {
        _uiState.update { state ->
            val preview = state.status as? AiStudioStatus.Preview ?: return@update state
            val key = "$moduleIndex:$questionIndex"
            val updated = if (key in preview.selectedKeys) {
                preview.selectedKeys - key
            } else {
                preview.selectedKeys + key
            }
            state.copy(status = preview.copy(selectedKeys = updated))
        }
    }

    fun updatePreviewDeckTitle(title: String) {
        _uiState.update { state ->
            val preview = state.status as? AiStudioStatus.Preview ?: return@update state
            state.copy(status = preview.copy(deck = preview.deck.copy(title = title.take(120))))
        }
    }

    fun updatePreviewSubject(subject: String) {
        _uiState.update { state ->
            val preview = state.status as? AiStudioStatus.Preview ?: return@update state
            state.copy(status = preview.copy(deck = preview.deck.copy(subject = subject.take(50))))
        }
    }

    fun saveReviewedDeck(onSaved: (StudyDeck) -> Unit) {
        val preview = _uiState.value.status as? AiStudioStatus.Preview ?: return
        val filteredModules = preview.deck.modules.mapIndexedNotNull { mIdx, mod ->
            val keptQuestions = mod.questions.filterIndexed { qIdx, _ ->
                "$mIdx:$qIdx" in preview.selectedKeys
            }
            if (keptQuestions.isEmpty()) null else StudyModule(
                moduleTitle = mod.moduleTitle,
                summary = mod.summary,
                questions = keptQuestions
            )
        }

        if (filteredModules.isEmpty()) {
            _uiState.update {
                it.copy(status = AiStudioStatus.Error("Hãy giữ lại ít nhất 1 câu hỏi trước khi lưu."))
            }
            return
        }

        val finalDeck = preview.deck.copy(
            modules = filteredModules,
            totalQuestions = filteredModules.sumOf { it.questions.size }
        )

        viewModelScope.launch {
            _uiState.update { it.copy(status = AiStudioStatus.Saving) }
            val result = progressRepository.saveStudyDeck(finalDeck)
            result.onSuccess { docId ->
                val savedDeck = finalDeck.copy(id = docId)
                _uiState.value = AiStudioUiState()
                onSaved(savedDeck)
            }.onFailure { err ->
                _uiState.update {
                    it.copy(status = AiStudioStatus.Error(err.localizedMessage ?: "Không thể lưu bộ bài học vào bộ nhớ thiết bị."))
                }
            }
        }
    }

    private fun readAndCompressImage(context: Context, uri: Uri): MaterialAttachment? {
        return try {
            val resolver = context.contentResolver
            val name = queryDisplayName(context, uri) ?: "anh_tai_lieu.jpg"
            val rawBytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null

            val maxDim = 1600
            val scale = minOf(1f, maxDim.toFloat() / maxOf(decoded.width, decoded.height))
            val scaled = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).toInt().coerceAtLeast(1),
                    (decoded.height * scale).toInt().coerceAtLeast(1),
                    true
                )
            } else decoded

            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 85, out)
            if (scaled != decoded) scaled.recycle()
            decoded.recycle()
            MaterialAttachment(
                displayName = name,
                mimeType = "image/jpeg",
                bytes = out.toByteArray()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed reading image $uri", e)
            null
        }
    }

    private fun readDocument(context: Context, uri: Uri): Result<MaterialAttachment> {
        return try {
            val resolver = context.contentResolver
            val name = queryDisplayName(context, uri) ?: "tai_lieu.pdf"
            val mime = resolver.getType(uri) ?: if (name.endsWith(".txt", ignoreCase = true)) "text/plain" else "application/pdf"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Không mở được tệp đã chọn."))
            if (bytes.size > MAX_SINGLE_FILE_BYTES) {
                return Result.failure(IllegalArgumentException("Tệp vượt quá 15MB. Hãy chọn tệp nhẹ hơn."))
            }
            if (mime.startsWith("text/")) {
                // Keep text readable cleanly as text/plain
                Result.success(MaterialAttachment(displayName = name, mimeType = "text/plain", bytes = bytes))
            } else {
                Result.success(MaterialAttachment(displayName = name, mimeType = "application/pdf", bytes = bytes))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
