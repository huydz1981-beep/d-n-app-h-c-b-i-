package com.example.ui.studio

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.DifficultyLevel
import com.example.model.ExtractionMode
import com.example.model.StudyDeck
import com.example.ui.components.TactileGameButton
import com.example.ui.theme.AiIndigo
import com.example.ui.theme.AiIndigoContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OnAiIndigoContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.viewmodel.AiStudioStatus
import com.example.viewmodel.AiStudioViewModel

private val QUICK_SUBJECTS = listOf("Tiếng Anh", "Toán học", "Sinh học", "Vật lý", "Lịch sử", "Công nghệ")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiStudioScreen(
    viewModel: AiStudioViewModel,
    onDeckSavedAndPlay: (StudyDeck) -> Unit,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(3)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.addImagesFromUris(context, uris)
        }
    }

    val documentPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.addDocumentFromUri(context, uri)
        }
    }

    when (val status = uiState.status) {
        is AiStudioStatus.Preview -> {
            BackHandler { viewModel.resetToEditing() }
            AiPreviewReviewScreen(
                preview = status,
                onBackToEdit = viewModel::resetToEditing,
                onTitleChange = viewModel::updatePreviewDeckTitle,
                onSubjectChange = viewModel::updatePreviewSubject,
                onToggleQuestion = viewModel::toggleQuestionSelection,
                onSaveAndPlay = {
                    viewModel.saveReviewedDeck(onSaved = onDeckSavedAndPlay)
                },
                modifier = modifier
            )
            return
        }

        is AiStudioStatus.Saving -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Đang lưu các phần bài học vào bộ nhớ thiết bị...",
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            return
        }

        else -> Unit
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = AiIndigoContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_scanner),
                        contentDescription = "Minh họa AI chuyển đổi ảnh và tài liệu thành bài trắc nghiệm",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                    )
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = AiIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "AI Quét Ảnh & File Câu Hỏi",
                                style = MaterialTheme.typography.headlineSmall,
                                color = OnAiIndigoContainer
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Tải ảnh chụp đề, file PDF hoặc dán tài liệu mọi môn học. AI tự lọc nhiễu, tách câu hỏi và lưu trực tiếp trên thiết bị để giảm tải máy chủ.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnAiIndigoContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        if (uiState.status is AiStudioStatus.Processing) {
            val proc = uiState.status as AiStudioStatus.Processing
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, AiIndigo.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            color = AiIndigo,
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 3.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(
                                text = "AI đang xử lý tài liệu...",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = proc.progressText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        if (uiState.status is AiStudioStatus.Error) {
            val err = uiState.status as AiStudioStatus.Error
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = err.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = viewModel::resetToEditing,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Đã hiểu")
                        }
                    }
                }
            }
        }

        // Mode switcher
        item {
            Text(
                text = "1. Chọn chế độ AI xử lý",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ModeOptionCard(
                    title = "Lọc ảnh / File câu hỏi",
                    subtitle = "Tách câu từ đề thi, đề cương & bỏ phần nhiễu",
                    selected = uiState.mode == ExtractionMode.EXTRACT_QUESTIONS,
                    onClick = { viewModel.setMode(ExtractionMode.EXTRACT_QUESTIONS) },
                    testTag = "mode_extract_questions",
                    modifier = Modifier.weight(1f)
                )
                ModeOptionCard(
                    title = "Soạn từ tài liệu",
                    subtitle = "Đọc sách/vở ghi để biên soạn câu hỏi mới",
                    selected = uiState.mode == ExtractionMode.GENERATE_FROM_MATERIAL,
                    onClick = { viewModel.setMode(ExtractionMode.GENERATE_FROM_MATERIAL) },
                    testTag = "mode_generate_material",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Pickers
        item {
            Text(
                text = "2. Cung cấp ảnh, file câu hỏi hoặc văn bản",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("pick_images_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chọn ảnh (tối đa 3)")
                }

                OutlinedButton(
                    onClick = {
                        documentPickerLauncher.launch(arrayOf("application/pdf", "text/plain"))
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("pick_document_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chọn PDF / TXT")
                }
            }

            if (uiState.attachments.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    uiState.attachments.forEachIndexed { index, file ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (file.mimeType.startsWith("image/")) {
                                    val bmp = remember(file.bytes) {
                                        BitmapFactory.decodeByteArray(file.bytes, 0, file.bytes.size)
                                    }
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = file.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(AiIndigoContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = AiIndigo
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = file.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${(file.bytes.size / 1024).coerceAtLeast(1)} KB • ${file.mimeType}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.removeAttachment(index) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Gỡ tệp ${file.displayName}"
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = uiState.rawText,
                onValueChange = viewModel::setRawText,
                label = { Text("Dán nội dung tài liệu, danh sách câu hỏi hoặc chủ đề (tùy chọn)") },
                placeholder = { Text("Ví dụ: Dán đoạn đề thi, ghi chú sinh học, hoặc nhập 'Từ vựng IELTS chủ đề Môi trường'...") },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_material_text_input")
            )
        }

        // Subject & Difficulty
        item {
            Text(
                text = "3. Môn học & Độ khó",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = uiState.subjectHint,
                onValueChange = viewModel::setSubjectHint,
                label = { Text("Môn học (để trống để AI tự nhận diện)") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_subject_input")
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                QUICK_SUBJECTS.forEach { subj ->
                    FilterChip(
                        selected = uiState.subjectHint.equals(subj, ignoreCase = true),
                        onClick = { viewModel.setSubjectHint(subj) },
                        label = { Text(subj) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DifficultyLevel.entries.forEach { level ->
                    FilterChip(
                        selected = uiState.difficulty == level,
                        onClick = { viewModel.setDifficulty(level) },
                        label = { Text(level.labelVi) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldContainer,
                            selectedLabelColor = OnEmeraldContainer
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    )
                }
            }
        }

        item {
            val isProcessing = uiState.status is AiStudioStatus.Processing
            TactileGameButton(
                text = if (isProcessing) "Đang đọc & lọc câu hỏi..." else "Phân tích & Dựng phần bài học",
                onClick = viewModel::analyzeAndBuildModules,
                enabled = !isProcessing,
                containerColor = AiIndigo,
                contentColor = Color.White,
                icon = Icons.Rounded.FilterAlt,
                testTag = "ai_analyze_button",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ModeOptionCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) AiIndigoContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) AiIndigo else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) OnAiIndigoContainer else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (selected) OnAiIndigoContainer.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AiPreviewReviewScreen(
    preview: AiStudioStatus.Preview,
    onBackToEdit: () -> Unit,
    onTitleChange: (String) -> Unit,
    onSubjectChange: (String) -> Unit,
    onToggleQuestion: (Int, Int) -> Unit,
    onSaveAndPlay: () -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedCount = preview.selectedKeys.size

    Column(modifier = modifier.fillMaxSize()) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBackToEdit,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Quay lại chỉnh tài liệu"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Xem trước phần bài học AI đã lọc",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "Đã chọn $selectedCount câu trong ${preview.deck.modules.size} phần",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (preview.filteredNoiseNote.isNotBlank()) {
                item {
                    Surface(
                        color = EmeraldContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = EmeraldPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Kết quả lọc AI: ${preview.filteredNoiseNote}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = OnEmeraldContainer
                            )
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = preview.deck.title,
                    onValueChange = onTitleChange,
                    label = { Text("Tên bộ bài học") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = preview.deck.subject,
                    onValueChange = onSubjectChange,
                    label = { Text("Môn học") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            itemsIndexed(preview.deck.modules) { mIdx, module ->
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = module.moduleTitle,
                            style = MaterialTheme.typography.titleLarge,
                            color = AiIndigo
                        )
                        if (module.summary.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = module.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))

                        module.questions.forEachIndexed { qIdx, q ->
                            val isSelected = "$mIdx:$qIdx" in preview.selectedKeys
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onToggleQuestion(mIdx, qIdx) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { onToggleQuestion(mIdx, qIdx) }
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${qIdx + 1}. ${q.prompt}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Đáp án đúng: ${q.correctAnswer}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = EmeraldPrimary
                                        )
                                        if (q.explanation.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = q.explanation,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = onSaveAndPlay,
                enabled = selectedCount > 0,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .height(54.dp)
                    .testTag("save_ai_deck_button")
            ) {
                Icon(imageVector = Icons.Rounded.Save, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Lưu ($selectedCount câu) & Bắt đầu học",
                    style = MaterialTheme.typography.titleMedium
                )
            }
        }
    }
}
