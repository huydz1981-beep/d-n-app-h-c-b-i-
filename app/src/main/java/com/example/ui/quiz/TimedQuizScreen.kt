package com.example.ui.quiz

import android.speech.tts.TextToSpeech
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.DAILY_MAX_LIVES
import com.example.model.StreakOutcome
import com.example.ui.components.TactileGameButton
import com.example.ui.theme.AiIndigo
import com.example.ui.theme.AiIndigoContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OnAiIndigoContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.OnWrongCoralContainer
import com.example.ui.theme.StreakFlame
import com.example.ui.theme.StreakFlameContainer
import com.example.ui.theme.WrongCoral
import com.example.ui.theme.WrongCoralContainer
import com.example.ui.theme.XpGold
import com.example.ui.theme.XpGoldContainer
import com.example.viewmodel.QUESTION_TIME_MILLIS
import com.example.viewmodel.QuizPhase
import com.example.viewmodel.QuizSessionUiState
import com.example.viewmodel.QuizViewModel
import java.util.Locale

@Composable
fun TimedQuizScreen(
    viewModel: QuizViewModel,
    onExitToHome: () -> Unit,
    onReplay: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var showExitConfirm by remember { mutableStateOf(false) }

    var ttsReady by remember { mutableStateOf(false) }
    val tts = remember(context) {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engine?.language = Locale.US
                ttsReady = true
            }
        }
        engine
    }
    DisposableEffect(tts) {
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    val speakText: (String) -> Unit = { text ->
        if (ttsReady && text.isNotBlank()) {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "streak_study_tts")
        }
    }

    BackHandler(enabled = !uiState.isFinished) {
        showExitConfirm = true
    }

    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("Thoát ván trắc nghiệm?") },
            text = { Text("Tiến độ của lượt chơi hiện tại sẽ không được tính vào chuỗi ngày học.") },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    viewModel.reportEarlyAbandon()
                    onExitToHome()
                }) {
                    Text("Thoát", color = WrongCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExitConfirm = false }) {
                    Text("Chơi tiếp")
                }
            }
        )
    }

    if (uiState.isFinished) {
        BackHandler { onExitToHome() }
        QuizResultScreen(
            uiState = uiState,
            onSpeak = speakText,
            onRetrySync = viewModel::retrySubmitResult,
            onReplay = onReplay,
            onExitToHome = onExitToHome
        )
        return
    }

    if (uiState.phase == QuizPhase.RETRY_TRANSITION) {
        RetryTransitionScreen(
            uiState = uiState,
            onStartRetry = viewModel::startRetryRound,
            onRequestExit = { showExitConfirm = true }
        )
        return
    }

    val item = uiState.currentItem
    if (item == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Không có câu hỏi trong phần bài này.")
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onExitToHome) { Text("Quay lại") }
            }
        }
        return
    }

    val timeFraction by animateFloatAsState(
        targetValue = (uiState.remainingMillis.toFloat() / QUESTION_TIME_MILLIS.toFloat()).coerceIn(0f, 1f),
        label = "timerFraction"
    )
    val timerColor by animateColorAsState(
        targetValue = when {
            timeFraction > 0.45f -> EmeraldPrimary
            timeFraction > 0.2f -> XpGold
            else -> WrongCoral
        },
        label = "timerColor"
    )
    val remainingSec = ((uiState.remainingMillis + 999L) / 1000L).toInt().coerceAtLeast(0)
    val optionLetters = listOf("A", "B", "C", "D")

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.Center)
                .padding(horizontal = 18.dp, vertical = 12.dp)
        ) {
            // Top HUD
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = { showExitConfirm = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("quiz_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Thoát ván chơi"
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                ) {
                    val isRetry = uiState.phase == QuizPhase.RETRY_WRONG
                    Text(
                        text = if (isRetry) {
                            "Làm lại câu sai • ${uiState.currentIndex + 1}/${uiState.items.size}"
                        } else {
                            "Câu ${uiState.currentIndex + 1}/${uiState.items.size}"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (isRetry) StreakFlame else MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    LinearProgressIndicator(
                        progress = { (uiState.currentIndex + 1).toFloat() / uiState.items.size.coerceAtLeast(1) },
                        color = if (isRetry) StreakFlame else EmeraldPrimary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )
                }

                Surface(
                    color = if (uiState.comboCount >= 2) StreakFlameContainer else MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LocalFireDepartment,
                            contentDescription = "Combo",
                            tint = if (uiState.comboCount >= 2) StreakFlame else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "x${uiState.comboCount}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (uiState.comboCount >= 2) StreakFlame else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // 15s Countdown Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Timer,
                    contentDescription = "Thời gian còn lại",
                    tint = timerColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                LinearProgressIndicator(
                    progress = { timeFraction },
                    color = timerColor,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    color = timerColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${remainingSec}s",
                        style = MaterialTheme.typography.labelLarge,
                        color = timerColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Question + Answers
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = AiIndigoContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${uiState.deck.subject} • ${uiState.moduleTitle}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OnAiIndigoContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }

                            if (item.question.speechText.isNotBlank()) {
                                IconButton(
                                    onClick = { speakText(item.question.speechText) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("tts_speak_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Nghe phát âm ${item.question.speechText}",
                                        tint = AiIndigo
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = item.question.prompt,
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )

                        if (item.question.hintOrPhonetic.isNotBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = item.question.hintOrPhonetic,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 4 Options
                item.shuffledOptions.forEachIndexed { idx, option ->
                    val isAnswered = uiState.isCurrentAnswered
                    val isCorrectOption = option == item.question.correctAnswer
                    val isSelectedOption = option == uiState.selectedOption

                    val bgColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.surface
                        isCorrectOption -> EmeraldContainer
                        isSelectedOption && !isCorrectOption -> WrongCoralContainer
                        else -> MaterialTheme.colorScheme.surface.copy(alpha = 0.65f)
                    }
                    val borderColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.outline
                        isCorrectOption -> EmeraldPrimary
                        isSelectedOption && !isCorrectOption -> WrongCoral
                        else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                    }
                    val textColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.onSurface
                        isCorrectOption -> OnEmeraldContainer
                        isSelectedOption && !isCorrectOption -> OnWrongCoralContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bgColor,
                        border = BorderStroke(if (isAnswered && (isCorrectOption || isSelectedOption)) 2.dp else 1.dp, borderColor),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(enabled = !isAnswered) { viewModel.selectAnswer(option) }
                            .testTag("quiz_option_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            isAnswered && isCorrectOption -> EmeraldPrimary
                                            isAnswered && isSelectedOption -> WrongCoral
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = optionLetters.getOrElse(idx) { "${idx + 1}" },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (isAnswered && (isCorrectOption || isSelectedOption)) {
                                        Color.White
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = option,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = textColor,
                                modifier = Modifier.weight(1f)
                            )
                            if (isAnswered && isCorrectOption) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Đáp án đúng",
                                    tint = EmeraldPrimary
                                )
                            }
                        }
                    }
                }

                // Instant feedback & explanation
                AnimatedVisibility(visible = uiState.isCurrentAnswered) {
                    val container = when {
                        uiState.isCurrentCorrect -> EmeraldContainer
                        else -> WrongCoralContainer
                    }
                    val contentColor = when {
                        uiState.isCurrentCorrect -> OnEmeraldContainer
                        else -> OnWrongCoralContainer
                    }
                    val title = when {
                        uiState.isCurrentCorrect -> "Chính xác! +XP"
                        uiState.hasTimedOut -> "Hết giờ! Đáp án đúng: ${item.question.correctAnswer}"
                        else -> "Chưa đúng rồi! Đáp án đúng: ${item.question.correctAnswer}"
                    }

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = container,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                color = contentColor
                            )
                            if (item.question.explanation.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = item.question.explanation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = contentColor.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }
            }

            if (uiState.isCurrentAnswered) {
                Spacer(modifier = Modifier.height(10.dp))
                val isLast = uiState.currentIndex >= uiState.items.lastIndex
                val buttonLabel = when {
                    !isLast -> "Câu tiếp theo"
                    uiState.phase == QuizPhase.MAIN_ROUND && uiState.mainWrongQuestions.isNotEmpty() ->
                        "Làm lại ${uiState.mainWrongQuestions.size} câu đã sai"
                    else -> "Xem tổng kết"
                }
                TactileGameButton(
                    text = buttonLabel,
                    onClick = viewModel::advanceToNext,
                    icon = Icons.AutoMirrored.Rounded.ArrowForward,
                    containerColor = if (isLast && uiState.phase == QuizPhase.MAIN_ROUND && uiState.mainWrongQuestions.isNotEmpty()) {
                        StreakFlame
                    } else {
                        EmeraldPrimary
                    },
                    contentColor = Color.White,
                    testTag = "quiz_next_button",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun RetryTransitionScreen(
    uiState: QuizSessionUiState,
    onStartRetry: () -> Unit,
    onRequestExit: () -> Unit
) {
    val wrongCountInMain = uiState.mainWrongQuestions.size
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 540.dp)
                .align(Alignment.Center)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = StreakFlameContainer,
                modifier = Modifier.size(84.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = StreakFlame,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = "Ôn lại $wrongCountInMain câu đã sai!",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Lượt chính: Đúng ${uiState.mainCorrectCount}/${uiState.mainRoundCount} câu. " +
                    "Hãy làm lại ngay $wrongCountInMain câu vừa trả lời sai để hệ thống tính lại tỉ lệ Đúng/Sai " +
                    "(chỉ trừ 1 mạng nếu tỉ lệ sai vượt quá 70%).",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            TactileGameButton(
                text = "Bắt đầu làm lại $wrongCountInMain câu sai",
                onClick = onStartRetry,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                containerColor = StreakFlame,
                contentColor = Color.White,
                testTag = "start_retry_wrong_button",
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            TextButton(
                onClick = onRequestExit,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Thoát về trang chủ", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun QuizResultScreen(
    uiState: QuizSessionUiState,
    onSpeak: (String) -> Unit,
    onRetrySync: () -> Unit,
    onReplay: () -> Unit,
    onExitToHome: () -> Unit
) {
    val correctPercent = uiState.correctRatePercent
    val wrongPercent = uiState.wrongRatePercent

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 620.dp)
                .align(Alignment.Center),
            contentPadding = PaddingValues(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(26.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .background(
                                Brush.linearGradient(
                                    listOf(EmeraldPrimary, Color(0xFF047857))
                                )
                            )
                            .padding(22.dp)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = Color(0xFFFEF08A),
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Hoàn thành phần bài học!",
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${uiState.deck.title} • ${uiState.moduleTitle}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.9f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Streak sync status card
            item {
                when {
                    uiState.isSubmittingResult -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = StreakFlameContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    color = StreakFlame,
                                    modifier = Modifier.size(22.dp),
                                    strokeWidth = 2.5.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Đang đồng bộ chuỗi ngày học & XP lên đám mây...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF7C2D12)
                                )
                            }
                        }
                    }

                    uiState.submitError != null -> {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = WrongCoralContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text(
                                    text = uiState.submitError,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = OnWrongCoralContainer
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = onRetrySync) {
                                    Text("Thử đồng bộ lại")
                                }
                            }
                        }
                    }

                    uiState.streakSummary != null -> {
                        val summary = uiState.streakSummary
                        val bannerText = when (summary.outcome) {
                            StreakOutcome.STARTED_NEW -> "Bắt đầu chuỗi mới: ${summary.newStreak} ngày!"
                            StreakOutcome.EXTENDED -> "Tuyệt vời! Chuỗi tăng lên ${summary.newStreak} ngày liên tiếp!"
                            StreakOutcome.SHIELD_SAVED -> "Khiên Giữ Chuỗi đã bảo vệ chuỗi ${summary.newStreak} ngày!"
                            StreakOutcome.ALREADY_DONE_TODAY -> "Chuỗi hôm nay vững chắc: ${summary.newStreak} ngày!"
                            StreakOutcome.RESET_TO_ONE -> "Khởi động lại chuỗi mới: 1 ngày!"
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = StreakFlameContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = StreakFlame,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = bannerText,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color(0xFF7C2D12)
                                    )
                                }
                                if (summary.shieldEarned) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = AiIndigo,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Thưởng mốc 7 ngày: +1 Khiên Giữ Chuỗi!",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AiIndigo
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val lifeBg = if (summary.lifeDeducted) WrongCoralContainer else EmeraldContainer
                        val lifeFg = if (summary.lifeDeducted) OnWrongCoralContainer else OnEmeraldContainer
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = lifeBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("result_daily_lives_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (summary.remainingDailyLives > 0) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Trạng thái điểm mạng hôm nay",
                                    tint = if (summary.lifeDeducted) WrongCoral else EmeraldPrimary,
                                    modifier = Modifier.size(26.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = if (summary.lifeDeducted) {
                                            "Tỉ lệ sai $wrongPercent% (> 70%) — Trừ 1 điểm mạng"
                                        } else {
                                            "Tỉ lệ sai $wrongPercent% (<= 70%) — Bảo toàn điểm mạng!"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = lifeFg
                                    )
                                    Text(
                                        text = if (summary.remainingDailyLives > 0) {
                                            "Đúng $correctPercent% • Còn lại ${summary.remainingDailyLives}/$DAILY_MAX_LIVES điểm mạng hôm nay."
                                        } else {
                                            "Đã hết 0/$DAILY_MAX_LIVES điểm mạng hôm nay. Hồi đầy vào ngày mai!"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = lifeFg.copy(alpha = 0.9f)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Metrics row (Correct %, Wrong %, XP)
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ResultMetricBox(
                        label = "Tỉ lệ đúng",
                        value = "$correctPercent% (${uiState.correctCount}/${uiState.totalAttemptsCount})",
                        container = EmeraldContainer,
                        contentColor = OnEmeraldContainer,
                        modifier = Modifier.weight(1f)
                    )
                    ResultMetricBox(
                        label = "Tỉ lệ sai",
                        value = "$wrongPercent% (${uiState.wrongCount}/${uiState.totalAttemptsCount})",
                        container = WrongCoralContainer,
                        contentColor = OnWrongCoralContainer,
                        modifier = Modifier.weight(1f)
                    )
                    ResultMetricBox(
                        label = "Điểm XP",
                        value = "+${uiState.totalXpEarned}",
                        container = XpGoldContainer,
                        contentColor = Color(0xFF78350F),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (uiState.retryTotalCount > 0) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = AiIndigoContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Lượt chính: ${uiState.mainCorrectCount}/${uiState.mainRoundCount} đúng • " +
                                "Làm lại câu sai: ${uiState.retryCorrectCount}/${uiState.retryTotalCount} đúng • Combo đỉnh x${uiState.maxCombo}",
                            style = MaterialTheme.typography.labelMedium,
                            color = OnAiIndigoContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Xem lại câu hỏi & giải thích",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            itemsIndexed(uiState.reviewEntries) { index, entry ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (entry.isCorrect) EmeraldPrimary.copy(alpha = 0.45f) else WrongCoral.copy(alpha = 0.45f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val roundLabel = if (entry.isRetry) "Làm lại" else "Lượt chính"
                            Text(
                                text = "Lượt ${index + 1} ($roundLabel) • ${if (entry.isCorrect) "Đúng" else "Sai"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (entry.isCorrect) EmeraldPrimary else WrongCoral
                            )
                            if (entry.speechText.isNotBlank()) {
                                IconButton(
                                    onClick = { onSpeak(entry.speechText) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = "Nghe lại ${entry.speechText}",
                                        tint = AiIndigo
                                    )
                                }
                            }
                        }
                        Text(
                            text = entry.prompt,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Đáp án đúng: ${entry.correctAnswer}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = EmeraldPrimary
                        )
                        if (entry.explanation.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = entry.explanation,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp)
                ) {
                    val remainingLivesAfter = uiState.streakSummary?.remainingDailyLives ?: 1
                    val canReplay = !uiState.isSubmittingResult && remainingLivesAfter > 0
                    OutlinedButton(
                        onClick = onReplay,
                        enabled = canReplay,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("result_replay_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (remainingLivesAfter <= 0) "Hết mạng (0/$DAILY_MAX_LIVES)" else "Chơi lại")
                    }
                    Button(
                        onClick = onExitToHome,
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("result_home_button")
                    ) {
                        Text("Về trang chủ")
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetricBox(
    label: String,
    value: String,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = container,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
                textAlign = TextAlign.Center
            )
        }
    }
}
