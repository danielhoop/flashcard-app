package com.danielhoop.cardlearning

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val PageColor = Color(0xFFF7F5ED)
private val PrimaryGreen = Color(0xFF536B3F)
private val MildGreen = Color(0xFFD9EED4)
private val MildRed = Color(0xFFF4D2CF)
private val Ink = Color(0xFF20231F)

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()
    private lateinit var speech: TtsController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speech = TtsController(applicationContext)
        speech.discoverLanguages(model::updateLanguages)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = PrimaryGreen,
                    background = PageColor,
                    surface = PageColor,
                    onBackground = Ink,
                    onSurface = Ink,
                ),
            ) {
                CardLearningApp(model = model, onSpeak = speech::speak)
            }
        }
    }

    override fun onStop() {
        model.pauseTimerForBackground()
        super.onStop()
    }

    override fun onDestroy() {
        speech.shutdown()
        super.onDestroy()
    }
}

@Composable
private fun CardLearningApp(
    model: AppViewModel,
    onSpeak: (String, String, String) -> Unit,
) {
    BackHandler(enabled = model.screen != AppScreen.HOME) { model.requestBack() }
    when (model.screen) {
        AppScreen.HOME -> HomeScreen(model)
        AppScreen.CREATE_SET -> CreateSetScreen(model)
        AppScreen.PRACTICE -> PracticeScreen(model, onSpeak)
        AppScreen.RESULTS -> ResultsScreen(model)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(model: AppViewModel) {
    var showTimerDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { Text("") },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PageColor),
                actions = {
                    TextButton(onClick = model::toggleSortOrder) {
                        Text(if (model.sortAscending) "A–Z ↓" else "Z–A ↑")
                    }
                    TextButton(onClick = { showTimerDialog = true }) { Text("⏱ Timer") }
                    TextButton(onClick = model::openCreateSet) { Text("Create new set") }
                },
            )
        },
    ) { padding ->
        when {
            model.isLoading -> Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator() }

            model.sortedSets.isEmpty() -> EmptyHome(
                modifier = Modifier.fillMaxSize().padding(padding),
                onCreate = model::openCreateSet,
            )

            else -> LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item { Spacer(Modifier.height(4.dp)) }
                items(model.sortedSets, key = { it.id }) { set ->
                    LearningSetCard(
                        set = set,
                        onClick = { model.startPractice(set) },
                        onLongClick = { model.openEditSet(set) },
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
                item { Spacer(Modifier.height(20.dp).navigationBarsPadding()) }
            }
        }
    }

    if (showTimerDialog) {
        TimerDialog(
            initialMinutes = model.timerMinutes,
            onDismiss = { showTimerDialog = false },
            onOpenHistory = {
                showTimerDialog = false
                model.loadTimerHistory()
                showHistoryDialog = true
            },
            onStart = { minutes ->
                model.configureTimer(minutes)
                showTimerDialog = false
            },
        )
    }
    if (showHistoryDialog) {
        TimerHistoryDialog(model = model, onDismiss = { showHistoryDialog = false })
    }
}

@Composable
private fun EmptyHome(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Build your first learning set", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            "Add questions and answers, then practise them in two focused rounds.",
            textAlign = TextAlign.Center,
            color = Color.DarkGray,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCreate) { Text("Create new set") }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LearningSetCard(
    set: LearningSet,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(set.name, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                Text(
                    "${set.cards.size} ${if (set.cards.size == 1) "card" else "cards"}",
                    color = Color.DarkGray,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val trophyCount = trophyCountForErrors(set.lastErrorCount)
                if (trophyCount > 0) {
                    Text("🏆".repeat(trophyCount), fontSize = 16.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSetScreen(model: AppViewModel) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var draftPendingDelete by remember { mutableStateOf<CardDraft?>(null) }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val setNameFocusRequester = remember { FocusRequester() }
    val toleranceFocusRequester = remember { FocusRequester() }
    var pendingQuestionFocusKey by remember { mutableStateOf<Long?>(null) }

    fun focusQuestion(cardIndex: Int, key: Long) {
        pendingQuestionFocusKey = key
        coroutineScope.launch {
            snapshotFlow { listState.layoutInfo.totalItemsCount }
                .first { itemCount -> itemCount > cardIndex + 1 }
            listState.animateScrollToItem(cardIndex + 1)
        }
    }

    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar(
                if (model.editingSetId == null) "Create learning set" else "Edit learning set",
                model::requestBack,
                actions = {
                    if (model.editingSetId != null) {
                        TextButton(onClick = { showDeleteConfirmation = true }) {
                            TrashIcon()
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = PageColor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    model.creationError?.let { error ->
                        Text(
                            error,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { model.addCard() },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("＋ Add card")
                        }
                        Button(
                            onClick = model::saveSet,
                            enabled = !model.isSaving,
                            modifier = Modifier.weight(1f),
                        ) {
                            if (model.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                )
                            } else {
                                Text("Save")
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedTextField(
                        value = model.setName,
                        onValueChange = model::updateSetName,
                        label = { Text("Set name") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(
                            onNext = { toleranceFocusRequester.requestFocus() },
                        ),
                        modifier = Modifier.fillMaxWidth().focusRequester(setNameFocusRequester),
                    )
                    LanguageDropdown(
                        label = "Question language",
                        selected = model.selectedQuestionLanguage,
                        options = model.availableLanguages,
                        onSelect = model::chooseQuestionLanguage,
                    )
                    LanguageDropdown(
                        label = "Answer language",
                        selected = model.selectedAnswerLanguage,
                        options = model.availableLanguages,
                        onSelect = model::chooseAnswerLanguage,
                    )
                    OutlinedTextField(
                        value = model.toleranceText,
                        onValueChange = model::updateTolerance,
                        label = { Text("Tolerance %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = {
                                model.cardDrafts.firstOrNull()?.let { first ->
                                    focusQuestion(0, first.key)
                                }
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(toleranceFocusRequester),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Ignore case", fontSize = 17.sp)
                        Switch(checked = model.ignoreCase, onCheckedChange = model::updateIgnoreCase)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Ignore punctuation and symbols", fontSize = 17.sp)
                            Text(
                                "Keeps letters, numbers, spaces and apostrophes",
                                fontSize = 13.sp,
                                color = Color.DarkGray,
                            )
                        }
                        Switch(
                            checked = model.stripNonAlphanumeric,
                            onCheckedChange = model::updateStripNonAlphanumeric,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Question ↔ Answer", fontSize = 17.sp)
                        Switch(
                            checked = model.swapQuestionAndAnswer,
                            onCheckedChange = model::updateSwapQuestionAndAnswer,
                        )
                    }
                    HorizontalDivider()
                    Text("Cards", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                }
            }
            itemsIndexed(model.cardDrafts, key = { _, draft -> draft.key }) { index, draft ->
                val questionFocusRequester = remember(draft.key) { FocusRequester() }
                val answerFocusRequester = remember(draft.key) { FocusRequester() }
                LaunchedEffect(pendingQuestionFocusKey) {
                    if (pendingQuestionFocusKey == draft.key) {
                        questionFocusRequester.requestFocus()
                        keyboard?.show()
                        pendingQuestionFocusKey = null
                    }
                }
                Card(
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("Card ${index + 1}", fontWeight = FontWeight.SemiBold)
                            TextButton(onClick = { draftPendingDelete = draft }) {
                                TrashIcon()
                            }
                        }
                        OutlinedTextField(
                            value = draft.question,
                            onValueChange = { model.updateQuestion(draft.key, it) },
                            label = { Text("Question") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    answerFocusRequester.requestFocus()
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(questionFocusRequester),
                        )
                        OutlinedTextField(
                            value = draft.answer,
                            onValueChange = { model.updateAnswer(draft.key, it) },
                            label = { Text("Answer") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                            keyboardActions = KeyboardActions(
                                onNext = {
                                    val nextDraft = model.cardDrafts.getOrNull(index + 1)
                                    if (nextDraft != null) {
                                        focusQuestion(index + 1, nextDraft.key)
                                    } else {
                                        val newKey = model.addCard()
                                        focusQuestion(index + 1, newKey)
                                    }
                                },
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .focusRequester(answerFocusRequester),
                        )
                    }
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            containerColor = PageColor,
            title = { Text("Delete this learning set?") },
            text = { Text("This permanently deletes the set and all of its cards.") },
            confirmButton = {
                Button(onClick = { showDeleteConfirmation = false }) { Text("Keep it") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirmation = false
                        model.deleteEditingSet()
                    },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Delete entire set")
                        TrashIcon()
                    }
                }
            },
        )
    }

    draftPendingDelete?.let { draft ->
        AlertDialog(
            onDismissRequest = { draftPendingDelete = null },
            containerColor = PageColor,
            title = { Text("Delete this card?") },
            text = { Text("The question and answer will be removed when you save this set.") },
            confirmButton = {
                Button(onClick = { draftPendingDelete = null }) { Text("Keep it") }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        model.removeCardDraft(draft.key)
                        draftPendingDelete = null
                    },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Delete card")
                        TrashIcon()
                    }
                }
            },
        )
    }
}

@Composable
private fun LanguageDropdown(
    label: String,
    selected: LanguageOption,
    options: List<LanguageOption>,
    onSelect: (LanguageOption) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, fontSize = 14.sp, color = Color.DarkGray)
        Spacer(Modifier.height(5.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(
                    selected.label,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                )
                Text("▾")
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.heightIn(max = 420.dp),
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PracticeScreen(
    model: AppViewModel,
    onSpeak: (String, String, String) -> Unit,
) {
    val set = model.activeSet ?: return
    val card = model.currentCard ?: return
    val prompt = if (set.swapQuestionAndAnswer) card.answer else card.question
    val expectedResponse = if (set.swapQuestionAndAnswer) card.question else card.answer
    val responseLabel = if (set.swapQuestionAndAnswer) "Question" else "Answer"
    val promptEngine = if (set.swapQuestionAndAnswer) {
        set.answerTtsEngine
    } else {
        set.questionTtsEngine
    }
    val promptLanguageTag = if (set.swapQuestionAndAnswer) {
        set.answerLanguageTag
    } else {
        set.questionLanguageTag
    }
    val responseEngine = if (set.swapQuestionAndAnswer) {
        set.questionTtsEngine
    } else {
        set.answerTtsEngine
    }
    val responseLanguageTag = if (set.swapQuestionAndAnswer) {
        set.questionLanguageTag
    } else {
        set.answerLanguageTag
    }
    val backgroundColor by animateColorAsState(
        targetValue = when (model.feedback) {
            AnswerFeedback.CORRECT -> MildGreen
            AnswerFeedback.WRONG -> MildRed
            AnswerFeedback.NONE -> PageColor
        },
        animationSpec = tween(300),
        label = "answer feedback",
    )

    Scaffold(
        containerColor = backgroundColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { AppTopBar(set.name, model::requestBack, backgroundColor) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(backgroundColor)
                .padding(padding)
                .padding(horizontal = 24.dp)
                .navigationBarsPadding()
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("${model.practiceNumber} / ${model.practiceTotal}", color = Color.DarkGray)
                if (model.timerIsArmed || model.showTimeUpDialog) {
                    Text(
                        "⏱ ${formatTimer(model.remainingTimerSeconds)}",
                        color = Color.DarkGray,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().weight(0.75f),
                contentAlignment = Alignment.BottomCenter,
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onSpeak(promptEngine, promptLanguageTag, prompt)
                        },
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White.copy(alpha = 0.8f),
                    shadowElevation = 1.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("Tap to listen 🔊", color = Color.DarkGray, fontSize = 13.sp)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            prompt,
                            modifier = Modifier.fillMaxWidth(),
                            textAlign = TextAlign.Center,
                            fontSize = 28.sp,
                            lineHeight = 35.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
            PracticeAnswerInput(
                sequence = model.answerSequence,
                enabled = model.feedback == AnswerFeedback.NONE &&
                    model.wrongDialogCard == null && !model.showLeaveConfirmation &&
                    !model.isRetrying,
                label = responseLabel,
                onTextChanged = model::onAnswerTextChanged,
                onSubmit = model::submitAnswer,
            )
            Spacer(Modifier.weight(1.25f))
        }
    }

    when {
        model.showTimeUpDialog -> TimeUpDialog(model::acknowledgeTimeUp)
        model.showLeaveConfirmation -> LeavePracticeDialog(
            onContinue = model::continuePractice,
            onLeave = model::confirmLeavePractice,
        )
        model.wrongDialogCard != null -> WrongAnswerDialog(
            prompt = prompt,
            expectedResponse = expectedResponse,
            responseLabel = responseLabel,
            onSpeak = { onSpeak(responseEngine, responseLanguageTag, expectedResponse) },
            onAcknowledge = model::acknowledgeWrongAnswer,
        )
        model.isRetrying -> RetryAnswerDialog(
            prompt = prompt,
            responseLabel = responseLabel,
            sequence = model.answerSequence,
            enabled = model.feedback == AnswerFeedback.NONE,
            onTextChanged = model::onAnswerTextChanged,
            onSubmit = model::submitAnswer,
        )
    }
}

@Composable
private fun PracticeAnswerInput(
    sequence: Int,
    enabled: Boolean,
    label: String,
    onTextChanged: (Boolean) -> Unit,
    onSubmit: (String) -> Unit,
) {
    var answer by remember(sequence) { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(sequence) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        OutlinedTextField(
            value = answer,
            onValueChange = { value ->
                onTextChanged(value.length > answer.length)
                answer = value
            },
            enabled = enabled,
            label = { Text(label) },
            minLines = 1,
            maxLines = 5,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onSubmit(answer) }),
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onSubmit(answer) },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) { Text("OK", fontSize = 18.sp) }
    }
}

@Composable
private fun WrongAnswerDialog(
    prompt: String,
    expectedResponse: String,
    responseLabel: String,
    onSpeak: () -> Unit,
    onAcknowledge: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = PageColor,
        title = {
            Text(
                prompt,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Correct ${responseLabel.lowercase()}", color = Color.DarkGray)
                Spacer(Modifier.height(8.dp))
                Text(
                    expectedResponse,
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onSpeak),
                    textAlign = TextAlign.Center,
                    fontSize = 25.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                Text("Tap the correct response to listen 🔊", color = Color.DarkGray, fontSize = 13.sp)
            }
        },
        confirmButton = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onAcknowledge) { Text("OK 😊", fontSize = 18.sp) }
            }
        },
    )
}

@Composable
private fun RetryAnswerDialog(
    prompt: String,
    responseLabel: String,
    sequence: Int,
    enabled: Boolean,
    onTextChanged: (Boolean) -> Unit,
    onSubmit: (String) -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = PageColor,
        title = {
            Text(
                prompt,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            PracticeAnswerInput(
                sequence = sequence,
                enabled = enabled,
                label = responseLabel,
                onTextChanged = onTextChanged,
                onSubmit = onSubmit,
            )
        },
        confirmButton = {},
    )
}

@Composable
private fun LeavePracticeDialog(onContinue: () -> Unit, onLeave: () -> Unit) {
    AlertDialog(
        onDismissRequest = onContinue,
        containerColor = PageColor,
        title = { Text("Leave this set?") },
        text = { Text("Your current practice progress will be lost.") },
        confirmButton = {
            Button(onClick = onContinue) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Continue")
                    BookIcon()
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onLeave) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Leave")
                    DoorIcon()
                }
            }
        },
    )
}

@Composable
private fun TimeUpDialog(onAcknowledge: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = PageColor,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("⏱", fontSize = 52.sp)
                Spacer(Modifier.height(12.dp))
                Text("Time is up!", fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Great practice session 🎉", color = Color.DarkGray)
            }
        },
        confirmButton = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onAcknowledge) { Text("Yay! 😊") }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ResultsScreen(model: AppViewModel) {
    val trophyCount = trophyCountForErrors(model.errorCount)
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { AppTopBar("Session complete", model::finishResults) },
    ) { padding ->
        CenteredPage(modifier = Modifier.padding(padding)) {
            Text("Great work!", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(28.dp))
            Text(
                if (trophyCount > 0) List(trophyCount) { "🏆" }.joinToString(" ") else "😊",
                fontSize = 58.sp,
            )
            Spacer(Modifier.height(18.dp))
            Text(
                if (model.errorCount == 0) {
                    "A perfect session!"
                } else {
                    "${model.errorCount} ${if (model.errorCount == 1) "mistake" else "mistakes"} this time"
                },
                fontSize = 20.sp,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(36.dp))
            Button(onClick = model::finishResults, modifier = Modifier.height(54.dp)) {
                Text("Back to my sets", fontSize = 18.sp)
            }
        }
    }
}

@Composable
private fun TimerDialog(
    initialMinutes: Int,
    onDismiss: () -> Unit,
    onOpenHistory: () -> Unit,
    onStart: (Int) -> Unit,
) {
    var minutesText by remember { mutableStateOf(initialMinutes.toString()) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageColor,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Practice timer", fontWeight = FontWeight.Bold)
                TextButton(onClick = onOpenHistory) { Text("History") }
            }
        },
        text = {
            OutlinedTextField(
                value = minutesText,
                onValueChange = { value ->
                    if (value.all(Char::isDigit)) minutesText = value
                    error = null
                },
                label = { Text("Minutes") },
                supportingText = { error?.let { Text(it) } },
                isError = error != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done,
                ),
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val minutes = minutesText.toIntOrNull()
                    if (minutes == null || minutes !in 1..1440) {
                        error = "Enter a number from 1 to 1440."
                    } else {
                        onStart(minutes)
                    }
                },
            ) { Text("Start timer") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun TimerHistoryDialog(model: AppViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PageColor,
        title = { Text("Timer history", fontWeight = FontWeight.Bold) },
        text = {
            when {
                model.isTimerHistoryLoading -> Box(
                    modifier = Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
                model.timerHistory.isEmpty() -> Text("No finished timers yet.")
                else -> LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(model.timerHistory, key = { it.id }) { entry ->
                        val cups = historyTrophies(entry)
                        Text(
                            "${formatHistoryDate(entry.finishedAtMillis)}, " +
                                "${entry.durationMinutes} min " +
                                "(${entry.correctAnswers}/${entry.answerCount}" +
                                if (cups > 0) " ${"🏆".repeat(cups)})" else ")",
                        )
                    }
                }
            }
        },
        confirmButton = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppTopBar(
    title: String,
    onBack: () -> Unit,
    color: Color = PageColor,
    actions: @Composable RowScope.() -> Unit = {},
) {
    CenterAlignedTopAppBar(
        modifier = Modifier.statusBarsPadding(),
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = { TextButton(onClick = onBack) { Text("‹ Back", fontSize = 17.sp) } },
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(containerColor = color),
    )
}

@Composable
private fun TrashIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(18.dp)) {
        val strokeWidth = 1.7.dp.toPx()
        val stroke = Stroke(strokeWidth)
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(3.dp.toPx(), 5.dp.toPx()),
            androidx.compose.ui.geometry.Offset(15.dp.toPx(), 5.dp.toPx()),
            strokeWidth,
        )
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(7.dp.toPx(), 2.5.dp.toPx()),
            androidx.compose.ui.geometry.Offset(11.dp.toPx(), 2.5.dp.toPx()),
            strokeWidth,
        )
        drawRoundRect(
            color = color,
            topLeft = androidx.compose.ui.geometry.Offset(4.5.dp.toPx(), 6.5.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(9.dp.toPx(), 9.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(1.5.dp.toPx()),
            style = stroke,
        )
        listOf(7.dp.toPx(), 11.dp.toPx()).forEach { x ->
            drawLine(
                color,
                androidx.compose.ui.geometry.Offset(x, 8.dp.toPx()),
                androidx.compose.ui.geometry.Offset(x, 14.dp.toPx()),
                strokeWidth,
            )
        }
    }
}

@Composable
private fun DoorIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(18.dp)) {
        val strokeWidth = 1.7.dp.toPx()
        val left = 2.dp.toPx()
        val right = 10.dp.toPx()
        val top = 2.dp.toPx()
        val bottom = 16.dp.toPx()
        drawLine(color, androidx.compose.ui.geometry.Offset(left, top), androidx.compose.ui.geometry.Offset(right, top), strokeWidth)
        drawLine(color, androidx.compose.ui.geometry.Offset(left, top), androidx.compose.ui.geometry.Offset(left, bottom), strokeWidth)
        drawLine(color, androidx.compose.ui.geometry.Offset(left, bottom), androidx.compose.ui.geometry.Offset(right, bottom), strokeWidth)
        drawLine(color, androidx.compose.ui.geometry.Offset(right, top), androidx.compose.ui.geometry.Offset(right, bottom), strokeWidth)
        val arrowY = 9.dp.toPx()
        drawLine(color, androidx.compose.ui.geometry.Offset(7.dp.toPx(), arrowY), androidx.compose.ui.geometry.Offset(17.dp.toPx(), arrowY), strokeWidth)
        drawLine(color, androidx.compose.ui.geometry.Offset(17.dp.toPx(), arrowY), androidx.compose.ui.geometry.Offset(14.dp.toPx(), 6.dp.toPx()), strokeWidth)
        drawLine(color, androidx.compose.ui.geometry.Offset(17.dp.toPx(), arrowY), androidx.compose.ui.geometry.Offset(14.dp.toPx(), 12.dp.toPx()), strokeWidth)
    }
}

@Composable
private fun BookIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(18.dp)) {
        val strokeWidth = 1.7.dp.toPx()
        val stroke = Stroke(strokeWidth)
        val center = 9.dp.toPx()
        val top = 3.dp.toPx()
        val bottom = 15.dp.toPx()
        val leftPage = androidx.compose.ui.graphics.Path().apply {
            moveTo(center, 5.dp.toPx())
            quadraticTo(6.dp.toPx(), top, 2.dp.toPx(), 4.dp.toPx())
            lineTo(2.dp.toPx(), bottom)
            quadraticTo(6.dp.toPx(), 14.dp.toPx(), center, 16.dp.toPx())
            close()
        }
        val rightPage = androidx.compose.ui.graphics.Path().apply {
            moveTo(center, 5.dp.toPx())
            quadraticTo(12.dp.toPx(), top, 16.dp.toPx(), 4.dp.toPx())
            lineTo(16.dp.toPx(), bottom)
            quadraticTo(12.dp.toPx(), 14.dp.toPx(), center, 16.dp.toPx())
            close()
        }
        drawPath(leftPage, color, style = stroke)
        drawPath(rightPage, color, style = stroke)
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(center, 5.dp.toPx()),
            androidx.compose.ui.geometry.Offset(center, 16.dp.toPx()),
            strokeWidth,
        )
    }
}

@Composable
private fun CenteredPage(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        content = content,
    )
}

private fun trophyCountForErrors(errorCount: Int?): Int = when (errorCount) {
    0 -> 3
    1 -> 2
    2 -> 1
    else -> 0
}

private fun formatTimer(totalSeconds: Int): String =
    "%d:%02d".format(totalSeconds / 60, totalSeconds % 60)

private fun formatHistoryDate(timestampMillis: Long): String =
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(timestampMillis))

private fun historyTrophies(entry: TimerHistoryEntry): Int {
    if (entry.answerCount == 0) return 0
    val percentage = entry.correctAnswers * 100.0 / entry.answerCount
    return when {
        percentage >= 98.0 -> 3
        percentage >= 95.0 -> 2
        percentage >= 90.0 -> 1
        else -> 0
    }
}
