package com.example.ui.home

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.MySqlExportGenerator
import com.example.model.AnomalyLog
import com.example.model.AnomalySeverity
import com.example.model.AnomalyType
import com.example.model.DAILY_MAX_LIVES
import com.example.model.QuizLog
import com.example.model.StudyDeck
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.ui.theme.WrongCoralContainer
import com.example.ui.theme.OnWrongCoralContainer
import com.example.ui.auth.signOutFromApp
import com.example.ui.components.StreakHeroCard
import com.example.ui.components.StudyDeckCard
import com.example.ui.components.SubjectFilterRow
import com.example.ui.studio.AiStudioScreen
import com.example.ui.theme.AiIndigo
import com.example.ui.theme.AiIndigoContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.OnAiIndigoContainer
import com.example.ui.theme.OnEmeraldContainer
import com.example.ui.theme.StreakFlame
import com.example.ui.theme.StreakFlameContainer
import com.example.ui.theme.WrongCoral
import com.example.ui.theme.XpGoldContainer
import com.example.viewmodel.AiStudioViewModel
import com.example.viewmodel.MainDashboardViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeDashboardScreen(
    dashboardViewModel: MainDashboardViewModel,
    aiStudioViewModel: AiStudioViewModel,
    userEmail: String,
    userDisplayName: String,
    onStartQuiz: (UserProfile, StudyDeck, Int?) -> Unit,
    onSignedOut: () -> Unit
) {
    val profileState by dashboardViewModel.profileState.collectAsStateWithLifecycle()
    val decksState by dashboardViewModel.decksState.collectAsStateWithLifecycle()
    val logsState by dashboardViewModel.logsState.collectAsStateWithLifecycle()
    val anomalyLogsState by dashboardViewModel.anomalyLogsState.collectAsStateWithLifecycle()
    val selectedSubject by dashboardViewModel.selectedSubject.collectAsStateWithLifecycle()
    val actionMessage by dashboardViewModel.actionMessage.collectAsStateWithLifecycle()

    var currentTab by remember { mutableIntStateOf(0) }
    var inspectedDeck by remember { mutableStateOf<StudyDeck?>(null) }
    var pendingDeleteDeck by remember { mutableStateOf<StudyDeck?>(null) }
    var showOutOfLivesDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    LaunchedEffect(actionMessage) {
        val msg = actionMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            dashboardViewModel.clearActionMessage()
        }
    }

    BackHandler(enabled = currentTab != 0) {
        currentTab = 0
    }

    val activeProfile = (profileState as? UiState.Success)?.data ?: UserProfile(
        displayName = userDisplayName.ifBlank { "Người học" }
    )
    val allDecks = (decksState as? UiState.Success)?.data.orEmpty()
    val allLogs = (logsState as? UiState.Success)?.data.orEmpty()
    val allAnomalyLogs = (anomalyLogsState as? UiState.Success)?.data.orEmpty()

    val startQuizGuarded: (UserProfile, StudyDeck, Int?) -> Unit = { profile, deck, moduleIndex ->
        if (profile.effectiveDailyLives() <= 0) {
            dashboardViewModel.reportZeroLivesBlocked(deck.title)
            showOutOfLivesDialog = true
        } else {
            onStartQuiz(profile, deck, moduleIndex)
        }
    }

    if (showOutOfLivesDialog) {
        AlertDialog(
            onDismissRequest = { showOutOfLivesDialog = false },
            title = { Text("Đã hết điểm mạng hôm nay (0/$DAILY_MAX_LIVES)") },
            text = {
                Text(
                    "Mỗi ngày bạn có $DAILY_MAX_LIVES điểm mạng. Sau khi làm lại các câu sai trong bài, " +
                        "nếu tổng tỉ lệ sai vượt quá 70% bạn sẽ bị trừ 1 điểm mạng. Điểm mạng sẽ tự động hồi đầy $DAILY_MAX_LIVES/$DAILY_MAX_LIVES vào ngày mai!"
                )
            },
            confirmButton = {
                TextButton(onClick = { showOutOfLivesDialog = false }) {
                    Text("Đã hiểu")
                }
            }
        )
    }

    if (pendingDeleteDeck != null) {
        val deckToDelete = pendingDeleteDeck!!
        AlertDialog(
            onDismissRequest = { pendingDeleteDeck = null },
            title = { Text("Xóa bộ bài học?") },
            text = { Text("Bạn muốn xóa \"${deckToDelete.title}\" khỏi bộ nhớ thiết bị?") },
            confirmButton = {
                TextButton(onClick = {
                    dashboardViewModel.deleteDeck(deckToDelete.id)
                    pendingDeleteDeck = null
                }) {
                    Text("Xóa", color = WrongCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteDeck = null }) {
                    Text("Hủy")
                }
            }
        )
    }

    if (inspectedDeck != null) {
        val deck = inspectedDeck!!
        ModalBottomSheet(
            onDismissRequest = { inspectedDeck = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(
                    text = deck.title,
                    style = MaterialTheme.typography.headlineSmall
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${deck.subject} • ${deck.modules.size} phần bài học • ${deck.totalQuestions} câu hỏi",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = {
                        inspectedDeck = null
                        startQuizGuarded(activeProfile, deck, null)
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("sheet_play_all_button")
                ) {
                    Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Chơi tổng hợp (tối đa 10 câu)")
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "Hoặc chọn từng phần bài học:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))

                deck.modules.forEachIndexed { idx, mod ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                inspectedDeck = null
                                startQuizGuarded(activeProfile, deck, idx)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mod.moduleTitle,
                                    style = MaterialTheme.typography.titleMedium
                                )
                                if (mod.summary.isNotBlank()) {
                                    Text(
                                        text = mod.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = EmeraldContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${mod.questions.size} câu",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OnEmeraldContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = currentTab == 0,
                    onClick = { currentTab = 0 },
                    icon = { Icon(Icons.Rounded.Home, contentDescription = "Trang chủ") },
                    label = { Text("Trang chủ") },
                    modifier = Modifier.testTag("nav_home")
                )
                NavigationBarItem(
                    selected = currentTab == 1,
                    onClick = { currentTab = 1 },
                    icon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = "AI Quét đề") },
                    label = { Text("AI Quét đề") },
                    modifier = Modifier.testTag("nav_ai_studio")
                )
                NavigationBarItem(
                    selected = currentTab == 2,
                    onClick = { currentTab = 2 },
                    icon = { Icon(Icons.Rounded.Storage, contentDescription = "Chuỗi & MySQL") },
                    label = { Text("Chuỗi & SQL") },
                    modifier = Modifier.testTag("nav_streak_sql")
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                0 -> HomeOverviewTab(
                    profileState = profileState,
                    decksState = decksState,
                    selectedSubject = selectedSubject,
                    onSelectSubject = dashboardViewModel::selectSubjectFilter,
                    onOpenAiStudio = { currentTab = 1 },
                    onQuickPlayFirst = {
                        val firstDeck = allDecks.firstOrNull()
                        if (firstDeck != null) {
                            startQuizGuarded(activeProfile, firstDeck, null)
                        } else {
                            currentTab = 1
                        }
                    },
                    onOpenDeck = { deck -> inspectedDeck = deck },
                    onQuickPlayDeck = { deck -> startQuizGuarded(activeProfile, deck, null) },
                    onDeleteDeck = { deck -> pendingDeleteDeck = deck },
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                )

                1 -> AiStudioScreen(
                    viewModel = aiStudioViewModel,
                    onDeckSavedAndPlay = { savedDeck ->
                        currentTab = 0
                        startQuizGuarded(activeProfile, savedDeck, 0)
                    },
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                )

                2 -> StreakAndMySqlTab(
                    profile = activeProfile,
                    decks = allDecks,
                    logs = allLogs,
                    anomalyLogs = allAnomalyLogs,
                    userEmail = userEmail,
                    onShowToast = { msg ->
                        scope.launch { snackbarHostState.showSnackbar(msg) }
                    },
                    onSignOut = {
                        val cm = CredentialManager.create(context)
                        signOutFromApp(cm, scope, onSignOutComplete = onSignedOut)
                    },
                    modifier = Modifier
                        .widthIn(max = 680.dp)
                        .align(Alignment.TopCenter)
                )
            }
        }
    }
}

@Composable
private fun HomeOverviewTab(
    profileState: UiState<UserProfile?>,
    decksState: UiState<List<StudyDeck>>,
    selectedSubject: String,
    onSelectSubject: (String) -> Unit,
    onOpenAiStudio: () -> Unit,
    onQuickPlayFirst: () -> Unit,
    onOpenDeck: (StudyDeck) -> Unit,
    onQuickPlayDeck: (StudyDeck) -> Unit,
    onDeleteDeck: (StudyDeck) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = (profileState as? UiState.Success)?.data ?: UserProfile()
    val decks = (decksState as? UiState.Success)?.data.orEmpty()
    val subjects = remember(decks) {
        listOf("Tất cả") + decks.map { it.subject }.distinct()
    }
    val filteredDecks = remember(decks, selectedSubject) {
        if (selectedSubject == "Tất cả") decks else decks.filter { it.subject == selectedSubject }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Chào ${profile.displayName}!",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Sẵn sàng phá kỷ lục chuỗi hôm nay?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            when (profileState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = profileState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                is UiState.Success -> {
                    StreakHeroCard(
                        profile = profile,
                        onQuickPlayClick = onQuickPlayFirst
                    )
                }
            }
        }

        // AI Studio Banner Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = AiIndigoContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenAiStudio)
                    .testTag("home_open_ai_studio_card")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_ai_scanner),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(72.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Nạp ảnh đề / file câu hỏi mới",
                            style = MaterialTheme.typography.titleMedium,
                            color = OnAiIndigoContainer
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "AI lọc nhiễu, tách câu hỏi và lưu gọn trên bộ nhớ máy để giảm tải máy chủ.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = OnAiIndigoContainer.copy(alpha = 0.85f)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Bộ bài học & Chủ đề",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            SubjectFilterRow(
                subjects = subjects,
                selectedSubject = selectedSubject,
                onSelect = onSelectSubject
            )
        }

        when (decksState) {
            is UiState.Loading -> {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = decksState.message,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            is UiState.Success -> {
                if (filteredDecks.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "Chưa có bộ bài nào ở mục này.",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(onClick = onOpenAiStudio) {
                                    Text("Tạo bộ bài bằng AI")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredDecks, key = { it.id.ifBlank { it.title } }) { deck ->
                        StudyDeckCard(
                            deck = deck,
                            onOpenDeck = { onOpenDeck(deck) },
                            onQuickPlayDeck = { onQuickPlayDeck(deck) },
                            onDeleteDeck = { onDeleteDeck(deck) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakAndMySqlTab(
    profile: UserProfile,
    decks: List<StudyDeck>,
    logs: List<QuizLog>,
    anomalyLogs: List<AnomalyLog>,
    userEmail: String,
    onShowToast: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var showSqlPreview by remember { mutableStateOf(false) }

    val sqlScript = remember(profile, decks, logs, anomalyLogs) {
        MySqlExportGenerator.generateSqlDump(profile, decks, logs, anomalyLogs)
    }

    val createSqlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/sql")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { stream ->
                            stream.write(sqlScript.toByteArray(Charsets.UTF_8))
                        }
                        true
                    } catch (_: Exception) {
                        false
                    }
                }
                if (ok) {
                    onShowToast("Đã xuất file .sql! Mở trực tiếp trong HeidiSQL để chạy.")
                } else {
                    onShowToast("Không thể ghi tệp .sql vào vị trí đã chọn.")
                }
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Thành tích & Database MySQL",
                style = MaterialTheme.typography.headlineMedium
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatChipCard(
                    title = "Chuỗi hiện tại",
                    value = "${profile.currentStreak} ngày",
                    container = StreakFlameContainer,
                    contentColor = Color(0xFF7C2D12),
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    title = "Kỷ lục chuỗi",
                    value = "${profile.longestStreak} ngày",
                    container = XpGoldContainer,
                    contentColor = Color(0xFF78350F),
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                StatChipCard(
                    title = "Tổng điểm XP",
                    value = "${profile.totalXp}",
                    container = EmeraldContainer,
                    contentColor = OnEmeraldContainer,
                    modifier = Modifier.weight(1f)
                )
                StatChipCard(
                    title = "Số câu đã giải",
                    value = "${profile.questionsAnsweredCount}",
                    container = AiIndigoContainer,
                    contentColor = OnAiIndigoContainer,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            val livesToday = profile.effectiveDailyLives()
            StatChipCard(
                title = "Điểm mạng hôm nay (trừ 1 nếu tỉ lệ sai > 70%)",
                value = "$livesToday / $DAILY_MAX_LIVES điểm mạng",
                container = if (livesToday > 0) EmeraldContainer else WrongCoralContainer,
                contentColor = if (livesToday > 0) OnEmeraldContainer else OnWrongCoralContainer,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // MySQL / HeidiSQL Export Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(AiIndigoContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null,
                                tint = AiIndigo
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Xuất Database MySQL cho HeidiSQL",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = "Gồm 6 bảng quan hệ (dữ liệu bài học lưu tại máy + giám sát bất thường trên máy chủ).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                createSqlLauncher.launch("streakstudy_heidi_export.sql")
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AiIndigo),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("export_mysql_sql_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Xuất file .sql")
                        }

                        OutlinedButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(sqlScript))
                                onShowToast("Đã sao chép mã SQL vào bộ nhớ tạm!")
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("copy_mysql_sql_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Sao chép SQL")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    TextButton(
                        onClick = { showSqlPreview = !showSqlPreview },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(if (showSqlPreview) "Ẩn xem trước SQL" else "Xem trước mã SQL (${decks.size} bộ bài)")
                    }

                    if (showSqlPreview) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 220.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(12.dp)
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = sqlScript.take(3500) + if (sqlScript.length > 3500) "\n-- ... (xuất file .sql để xem đầy đủ)" else "",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = FontFamily.Monospace
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Lịch sử các lượt chơi gần đây",
                style = MaterialTheme.typography.titleLarge
            )
        }

        if (logs.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Chưa có lượt chơi nào. Hoàn thành 1 phần bài để ghi nhận vào lịch sử!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(logs.take(10), key = { it.id.ifBlank { "${it.deckId}_${it.completedDate}_${it.xpEarned}" } }) { log ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.deckTitle,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${log.subject} • ${log.moduleTitle} • ${log.completedDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${log.correctCount}/${log.totalCount} đúng",
                                style = MaterialTheme.typography.labelLarge,
                                color = EmeraldPrimary
                            )
                            Text(
                                text = "+${log.xpEarned} XP",
                                style = MaterialTheme.typography.labelSmall,
                                color = StreakFlame
                            )
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Giám sát hành động khác thường (Máy chủ)",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "Dữ liệu học lưu trên thiết bị; máy chủ chỉ quản lý tài khoản & các hành vi bất thường.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (anomalyLogs.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EmeraldContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("anomaly_empty_state")
                ) {
                    Text(
                        text = "Chưa phát hiện hành động khác thường nào.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = OnEmeraldContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(
                anomalyLogs.take(15),
                key = { it.id.ifBlank { "${it.eventType}_${it.detectedDate}_${it.description}" } }
            ) { anomaly ->
                val sev = AnomalySeverity.fromWire(anomaly.severity)
                val type = AnomalyType.fromWire(anomaly.eventType)
                val (badgeBg, badgeFg) = when (sev) {
                    AnomalySeverity.HIGH -> WrongCoralContainer to OnWrongCoralContainer
                    AnomalySeverity.MEDIUM -> StreakFlameContainer to Color(0xFF7C2D12)
                    AnomalySeverity.LOW -> AiIndigoContainer to OnAiIndigoContainer
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("anomaly_log_item")
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = type.labelVi,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                color = badgeBg,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Mức ${sev.labelVi}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = anomaly.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (anomaly.detectedDate.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Ngày ghi nhận: ${anomaly.detectedDate}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }

        // Google account & sign-out
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = profile.displayName,
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (userEmail.isNotBlank()) {
                            Text(
                                text = userEmail,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Đăng xuất")
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatChipCard(
    title: String,
    value: String,
    container: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = container,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.85f)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = contentColor
            )
        }
    }
}
