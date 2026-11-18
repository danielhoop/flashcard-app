package com.danielhoop.cardlearning

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import androidx.core.content.ContextCompat
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PanTool
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val PageColor: Color
    @Composable get() = MaterialTheme.colorScheme.background
private val PrimaryGreen = Color(0xFF536B3F)
private val MildGreen: Color
    @Composable get() = if (isSystemInDarkThemeEnabled()) Color(0xFF24432C) else Color(0xFFD9EED4)
private val MildRed: Color
    @Composable get() = if (isSystemInDarkThemeEnabled()) Color(0xFF542D2B) else Color(0xFFF4D2CF)

@Composable
private fun isSystemInDarkThemeEnabled(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && isSystemInDarkTheme()

private data class PendingSpeechRequest(
    val languageTag: String,
    val onText: (String) -> Unit,
)

class MainActivity : ComponentActivity() {
    private val model: AppViewModel by viewModels()
    private lateinit var speech: TtsController

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        speech = TtsController(applicationContext)
        speech.discoverLanguages(model::updateLanguages)
        setContent {
            val darkTheme = isSystemInDarkThemeEnabled()
            MaterialTheme(
                colorScheme = if (darkTheme) {
                    darkColorScheme(
                        primary = Color(0xFFB7D19A),
                        onPrimary = Color(0xFF24311B),
                        background = Color(0xFF121510),
                        surface = Color(0xFF1D211A),
                        onBackground = Color(0xFFE5E8DE),
                        onSurface = Color(0xFFE5E8DE),
                        surfaceVariant = Color(0xFF41483B),
                        onSurfaceVariant = Color(0xFFC2C9B9),
                    )
                } else {
                    lightColorScheme(
                        primary = PrimaryGreen,
                        background = Color(0xFFF7F5ED),
                        surface = Color(0xFFF7F5ED),
                        onBackground = Color(0xFF20231F),
                        onSurface = Color(0xFF20231F),
                        surfaceVariant = Color(0xFFE6E3DA),
                        onSurfaceVariant = Color(0xFF555A50),
                    )
                },
            ) {
                val exportFileLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.CreateDocument("application/octet-stream"),
                ) { uri ->
                    if (uri == null) {
                        model.cancelExport()
                    } else {
                        model.writeExport(uri, contentResolver)
                    }
                }
                val importFileLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocument(),
                ) { uri ->
                    if (uri != null) {
                        val json = contentResolver.openInputStream(uri)?.use { input ->
                            input.readBytes().toString(Charsets.UTF_8)
                        }.orEmpty()
                        if (model.screen == AppScreen.CREATE_GROUP) {
                            model.importLearningObjectJson(json)
                        } else {
                            model.importJson(json)
                        }
                    }
                }
                val speechRecognizer = remember { SpeechRecognitionController(this@MainActivity) }
                var isSpeechRecognitionListening by remember { mutableStateOf(false) }
                var speechRecognitionError by remember { mutableStateOf<String?>(null) }
                var pendingSpeechRequest by remember {
                    mutableStateOf<PendingSpeechRequest?>(null)
                }
                val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission(),
                ) { granted ->
                    val pendingRequest = pendingSpeechRequest
                    pendingSpeechRequest = null
                    if (granted && pendingRequest != null) {
                        speechRecognizer.start(
                            languageTag = pendingRequest.languageTag,
                            onText = pendingRequest.onText,
                            onListeningChanged = { isSpeechRecognitionListening = it },
                            onUnavailable = { speechRecognitionError = it },
                        )
                    } else if (!granted) {
                        speechRecognitionError = "Microphone permission is required for speech recognition."
                    }
                }
                DisposableEffect(speechRecognizer) {
                    onDispose { speechRecognizer.shutdown() }
                }
                LaunchedEffect(model.screen) {
                    if (model.screen != AppScreen.PRACTICE && isSpeechRecognitionListening) {
                        speechRecognizer.stop()
                    }
                }
                CardLearningApp(
                    model = model,
                    onSpeak = speech::speak,
                    onExportFile = { filename -> exportFileLauncher.launch(filename) },
                    onImportFile = {
                        importFileLauncher.launch(
                            arrayOf("application/octet-stream", "application/json", "text/plain", "*/*"),
                        )
                    },
                    isSpeechRecognitionListening = isSpeechRecognitionListening,
                    speechRecognitionError = speechRecognitionError,
                    onToggleSpeechRecognition = { languageTag, onText ->
                        speechRecognitionError = null
                        if (isSpeechRecognitionListening) {
                            speechRecognizer.stop()
                        } else if (
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            speechRecognizer.start(
                                languageTag = languageTag,
                                onText = onText,
                                onListeningChanged = { isSpeechRecognitionListening = it },
                                onUnavailable = { speechRecognitionError = it },
                            )
                        } else {
                            pendingSpeechRequest = PendingSpeechRequest(languageTag, onText)
                            recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                )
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
    onExportFile: (String) -> Unit,
    onImportFile: () -> Unit,
    isSpeechRecognitionListening: Boolean,
    speechRecognitionError: String?,
    onToggleSpeechRecognition: (String, (String) -> Unit) -> Unit,
) {
    BackHandler(enabled = model.screen != AppScreen.HOME) { model.requestBack() }
    when (model.screen) {
        AppScreen.HOME -> HomeScreen(model)
        AppScreen.HISTORY -> SetHistoryScreen(model)
        AppScreen.CREATE_GROUP -> CreateGroupScreen(model, onImportFile)
        AppScreen.GROUP_SETTINGS -> GroupSettingsScreen(model)
        AppScreen.GROUP_SETS -> GroupSetsScreen(model, onExportFile)
        AppScreen.CREATE_SET -> CreateSetScreen(model, onExportFile, onImportFile)
        AppScreen.SETTINGS -> SettingsScreen(model)
        AppScreen.PRACTICE -> PracticeScreen(
            model = model,
            onSpeak = onSpeak,
            isSpeechRecognitionListening = isSpeechRecognitionListening,
            speechRecognitionError = speechRecognitionError,
            onToggleSpeechRecognition = onToggleSpeechRecognition,
        )
        AppScreen.RESULTS -> ResultsScreen(model)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(model: AppViewModel) {
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                modifier = Modifier.statusBarsPadding(),
                title = { TextButton(onClick = model::openSetHistory) { Text("History") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PageColor),
                actions = {
                    TextButton(onClick = model::toggleSortOrder) {
                        Text(if (model.sortAscending) "A–Z ↓" else "Z–A ↑")
                    }
                    TextButton(onClick = model::openCreateGroup) { Text("+", fontSize = 26.sp) }
                    TextButton(onClick = model::openSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
            if (!model.isLoading) ClockControls(model)
            when {
                model.isLoading -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }

                model.sortedGroups.isEmpty() -> EmptyHome(
                    modifier = Modifier.fillMaxSize(),
                    onCreate = model::openCreateGroup,
                )

                else -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Spacer(Modifier.height(4.dp)) }
                    items(model.sortedGroups, key = { it.id }) { group ->
                        LearningGroupCard(
                            group = group,
                            onClick = { model.openGroup(group) },
                            onLongClick = { model.openEditGroup(group) },
                            modifier = Modifier.padding(horizontal = 16.dp),
                        )
                    }
                    item { Spacer(Modifier.height(20.dp)) }
                }
            }
        }
    }

}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SetHistoryScreen(model: AppViewModel) {
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { AppTopBar("History", model::requestBack) },
    ) { padding ->
        val history = model.setHistory
        val content = Modifier.fillMaxSize().padding(padding).navigationBarsPadding()
        when {
            model.setHistoryError || history?.isEmpty() == true -> Box(
                modifier = content.padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(if (model.setHistoryError) "Could not load history." else "No completed tests yet.")
            }
            history == null -> Box(modifier = content, contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            else -> LazyColumn(
                modifier = content,
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(history, key = { it.id }) { entry ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(formatHistoryDate(entry.finishedAtMillis), maxLines = 1, softWrap = false)
                        Text(
                            entry.setName,
                            modifier = Modifier.weight(1f, fill = false),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val totalAttempts = entry.rightAttempts + entry.wrongAttempts
                        Text("${entry.rightAttempts}/$totalAttempts", maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun ClockControls(model: AppViewModel) {
    var showTimerDialog by remember { mutableStateOf(false) }
    var showStopwatchDialog by remember { mutableStateOf(false) }
    var pendingClockMinutes by remember { mutableStateOf<Int?>(null) }
    var showReplaceClock by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { showTimerDialog = true }, modifier = Modifier.weight(1f)) { Text("⏲ Timer") }
        OutlinedButton(onClick = { showStopwatchDialog = true }, modifier = Modifier.weight(1f)) { Text("⏱ Stopwatch") }
    }
    if (showTimerDialog) {
        TimerDialog(
            initialMinutes = model.timerMinutes,
            onDismiss = { showTimerDialog = false },
            onOpenHistory = { showTimerDialog = false; model.loadTimerHistory(); showHistoryDialog = true },
            onStart = { minutes ->
                if (model.isPracticeClockActive) { pendingClockMinutes = minutes; showReplaceClock = true }
                else { model.configureTimer(minutes); showTimerDialog = false }
            },
        )
    }
    if (showStopwatchDialog) {
        AlertDialog(
            onDismissRequest = { showStopwatchDialog = false },
            title = { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Stopwatch", fontWeight = FontWeight.Bold)
                TextButton(onClick = { showStopwatchDialog = false; model.loadTimerHistory(); showHistoryDialog = true }) { Text("History") }
            } },
            text = { Text(formatTimer(model.elapsedStopwatchSeconds)) },
            confirmButton = { Button(onClick = {
                if (model.isPracticeClockActive) { pendingClockMinutes = null; showReplaceClock = true }
                else { model.configureStopwatch(); showStopwatchDialog = false }
            }) { Text("Start stopwatch") } },
            dismissButton = { TextButton(onClick = {
                if (model.stopwatchIsArmed) model.stopStopwatch()
                showStopwatchDialog = false
            }) { Text(if (model.stopwatchIsArmed) "Stop stopwatch" else "Cancel") } },
        )
    }
    if (showReplaceClock) {
        AlertDialog(
            onDismissRequest = { showReplaceClock = false },
            title = { Text("A timer or stopwatch is already active") },
            text = { Text("Start a new one?") },
            confirmButton = { Button(onClick = { showReplaceClock = false; showTimerDialog = false; showStopwatchDialog = false }) { Text("Keep current") } },
            dismissButton = { TextButton(onClick = {
                val minutes = pendingClockMinutes
                if (minutes == null) model.configureStopwatch() else model.configureTimer(minutes)
                showReplaceClock = false; showTimerDialog = false; showStopwatchDialog = false
            }) { Text(if (pendingClockMinutes == null) "Start stopwatch" else "Start new timer") } },
        )
    }
    if (showHistoryDialog) TimerHistoryDialog(model = model, onDismiss = { showHistoryDialog = false })
}

@Composable
private fun EmptyHome(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Build your first group", fontSize = 25.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        Text(
            "Add a group, then create learning sets inside it.",
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCreate) { Text("+", fontSize = 26.sp) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateGroupScreen(model: AppViewModel, onImportFile: () -> Unit) {
    var showQrScanner by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar("Create group", model::cancelCreateGroup, actions = {
                TextButton(onClick = { showQrScanner = true }) {
                    Icon(Icons.Default.QrCode2, contentDescription = "Import group from QR code")
                }
                TextButton(onClick = onImportFile) {
                    DownloadIcon()
                }
            })
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = model.groupName,
                onValueChange = model::updateGroupName,
                label = { Text("Group name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { model.createGroup() }),
                modifier = Modifier.fillMaxWidth(),
            )
            model.groupCreationError?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = model::cancelCreateGroup,
                    modifier = Modifier.weight(1f),
                ) { Text("Cancel") }
                Button(
                    onClick = model::createGroup,
                    enabled = !model.isCreatingGroup,
                    modifier = Modifier.weight(1f),
                ) { Text("Create") }
            }
        }
    }
    if (showQrScanner) {
        QrImportDialog(
            onDismiss = { showQrScanner = false },
            onPayload = { payload ->
                showQrScanner = false
                model.importLearningObjectJson(payload)
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupSetsScreen(model: AppViewModel, onExportFile: (String) -> Unit) {
    val group = model.selectedGroup ?: return
    val setListState = rememberLazyListState()
    val setListScope = rememberCoroutineScope()
    var showQrCode by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar("", model::leaveGroup, actions = {
                TextButton(onClick = model::cycleSetSortMode) {
                    when (group.setSortMode) {
                        1 -> Text("Z–A ↑")
                        2 -> Icon(Icons.Default.PanTool, contentDescription = "Manual sort", modifier = Modifier.size(17.dp))
                        else -> Text("A–Z ↓")
                    }
                }
                TextButton(onClick = model::openCreateSet) { Text("+", fontSize = 26.sp) }
                TextButton(onClick = model::prepareGroupExport) {
                    ShareIcon()
                }
            })
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).navigationBarsPadding()) {
            Text(
                group.name,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                textAlign = TextAlign.Center,
                fontSize = 21.sp,
                fontWeight = FontWeight.SemiBold,
            )
            Box(modifier = Modifier.fillMaxSize().weight(1f)) {
                when {
                    model.isGroupLoading -> Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator() }

                    model.sortedSets.isEmpty() -> EmptyGroup(
                        modifier = Modifier.fillMaxSize(),
                        onCreate = model::openCreateSet,
                    )

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        state = setListState,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item { Spacer(Modifier.height(4.dp)) }
                        items(model.sortedSets, key = { it.id }) { set ->
                            LearningSetCard(
                                set = set,
                                onClick = { model.startPractice(set) },
                                onLongClick = { model.openEditSet(set) },
                                modifier = Modifier.padding(horizontal = 16.dp),
                                dragHandle = if (group.setSortMode == 2) Modifier.pointerInput(set.id) {
                                    var dragY = 0f
                                    detectDragGestures(
                                        onDragStart = {
                                            val item = setListState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == set.id }
                                            dragY = item?.let { it.offset + it.size / 2f } ?: 0f
                                        },
                                        onDragEnd = { model.saveManualSetOrder() },
                                        onDragCancel = { model.saveManualSetOrder() },
                                        onDrag = { change, amount ->
                                            change.consume()
                                            dragY += amount.y
                                            val info = setListState.layoutInfo
                                            val target = info.visibleItemsInfo.filter { it.key is Long }
                                                .minByOrNull { kotlin.math.abs((it.offset + it.size / 2f) - dragY) }
                                            (target?.key as? Long)?.let { model.moveManualSet(set.id, it) }
                                            val edge = 60.dp.toPx()
                                            val scroll = when {
                                                dragY < info.viewportStartOffset + edge -> -12.dp.toPx()
                                                dragY > info.viewportEndOffset - edge -> 12.dp.toPx()
                                                else -> 0f
                                            }
                                            if (scroll != 0f) setListScope.launch { setListState.scrollBy(scroll) }
                                        },
                                    )
                                } else null,
                            )
                        }
                        item { Spacer(Modifier.height(20.dp)) }
                    }
                }
            }
        }
    }
    if (model.showExportFilenameDialog) {
        AlertDialog(
            onDismissRequest = model::cancelExport,
            containerColor = PageColor,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Export learning set")
                    TextButton(onClick = { showQrCode = true }) {
                        Icon(Icons.Default.QrCode2, contentDescription = "Show QR code")
                    }
                }
            },
            text = {
                OutlinedTextField(
                    value = model.exportFilename,
                    onValueChange = model::updateExportFilename,
                    label = { Text("Filename") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(onClick = { model.confirmExportFilename()?.let(onExportFile) }) {
                    Text("Next")
                }
            },
            dismissButton = { TextButton(onClick = model::cancelExport) { Text("Cancel") } },
        )
    }
    if (showQrCode) {
        model.exportJsonForQr?.let { json ->
            QrCodeDialog(
                json = json,
                pageByteLimit = model.qrPageByteLimit,
                onPageByteLimitSaved = model::saveQrPageByteLimit,
                onDismissRequest = { showQrCode = false },
            )
        } ?: run { showQrCode = false }
    }
}

@Composable
private fun EmptyGroup(modifier: Modifier, onCreate: () -> Unit) {
    Column(
        modifier = modifier.padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("This group has no learning sets", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Button(onClick = onCreate) { Text("+", fontSize = 26.sp) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LearningGroupCard(
    group: LearningGroup,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth().combinedClickable(
            onClick = onClick,
            onLongClick = onLongClick,
        ),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Text(
            group.name,
            modifier = Modifier.padding(18.dp),
            fontSize = 21.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupSettingsScreen(model: AppViewModel) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showFinalDeleteConfirmation by remember { mutableStateOf(false) }
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AppTopBar("Group settings", model::cancelGroupEdit, actions = {
                TextButton(onClick = { showDeleteConfirmation = true }) { TrashIcon() }
            })
        },
        bottomBar = {
            Surface(shadowElevation = 8.dp, color = PageColor) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(
                        onClick = model::cancelGroupEdit,
                        modifier = Modifier.weight(1f),
                    ) { Text("Cancel") }
                    Button(
                        onClick = model::saveGroupEdit,
                        enabled = !model.isSavingGroup,
                        modifier = Modifier.weight(1f),
                    ) { Text("Save") }
                }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).imePadding().padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = model.editingGroupName,
                onValueChange = model::updateEditingGroupName,
                label = { Text("Group name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Text to remove from OCR", fontWeight = FontWeight.SemiBold)
            model.editingGroupOcrRules.forEachIndexed { index, rule ->
                Column {
                    OutlinedTextField(
                        value = rule.text,
                        onValueChange = { model.updateOcrRemovalRule(index, rule.copy(text = it)) },
                        label = { Text("Removal rule ${index + 1}") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = rule.regex, onCheckedChange = { model.updateOcrRemovalRule(index, rule.copy(regex = it)) })
                        Text("Regex")
                        Checkbox(checked = rule.matchCase, onCheckedChange = { model.updateOcrRemovalRule(index, rule.copy(matchCase = it)) })
                        Text("Match case")
                    }
                    TextButton(onClick = { model.removeOcrRemovalRule(index) }) { Text("Remove rule") }
                }
            }
            OutlinedButton(onClick = model::addOcrRemovalRule) { Text("Add removal rule") }
            model.groupEditError?.let { error ->
                Text(error, color = MaterialTheme.colorScheme.error)
            }
        }
    }
    if (showDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmation = false },
            containerColor = PageColor,
            title = { Text("Delete group?") },
            text = {
                Text(
                    buildAnnotatedString {
                        append("Delete group \"${model.editingGroupName}\" ")
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        append("and all learning sets")
                        pop()
                        append(" inside it?")
                    },
                )
            },
            confirmButton = {
                Button(onClick = { showDeleteConfirmation = false }) { Text("Keep it") }
            },
            dismissButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    onClick = {
                        showDeleteConfirmation = false
                        showFinalDeleteConfirmation = true
                    },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Delete entire group")
                        TrashIcon()
                    }
                }
            },
        )
    }
    if (showFinalDeleteConfirmation) {
        AlertDialog(
            onDismissRequest = { showFinalDeleteConfirmation = false },
            containerColor = PageColor,
            title = { Text("Are you sure 🧐?") },
            text = { Text("All sets will be deleted!") },
            confirmButton = {
                Button(onClick = { showFinalDeleteConfirmation = false }) { Text("Keep it") }
            },
            dismissButton = {
                TextButton(
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showFinalDeleteConfirmation = false
                        model.deleteEditingGroup()
                    },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Delete entire group")
                        TrashIcon()
                    }
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(model: AppViewModel) {
    Scaffold(
        containerColor = PageColor,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { AppTopBar("Settings", model::closeSettings) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Show correct result in case of difference",
                    modifier = Modifier.weight(1f),
                    fontSize = 17.sp,
                )
                Switch(
                    checked = model.showCorrectResult,
                    onCheckedChange = model::updateShowCorrectResult,
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    "Repeat the set even if all answers are correct",
                    modifier = Modifier.weight(1f),
                    fontSize = 17.sp,
                )
                Switch(
                    checked = model.repeatSetWhenNoMistakes,
                    onCheckedChange = model::updateRepeatSetWhenNoMistakes,
                )
            }
            OutlinedTextField(
                value = model.repeatMistakesCountText,
                onValueChange = model::updateRepeatMistakesCount,
                label = { Text("Repeat mistakes ... times") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
            LanguageDropdown(
                label = "Default question language",
                selected = model.defaultQuestionLanguage,
                options = model.availableLanguages,
                onSelect = model::chooseDefaultQuestionLanguage,
            )
            LanguageDropdown(
                label = "Default answer language",
                selected = model.defaultAnswerLanguage,
                options = model.availableLanguages,
                onSelect = model::chooseDefaultAnswerLanguage,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LearningSetCard(
    set: LearningSet,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandle: Modifier? = null,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                val trophyCount = trophyCountForErrors(set.lastErrorCount)
                if (trophyCount > 0) {
                    Text("🏆".repeat(trophyCount), fontSize = 16.sp)
                }
            }
            if (dragHandle != null) {
                Icon(Icons.Default.Menu, contentDescription = "Drag to reorder ${set.name}", modifier = dragHandle.padding(start = 12.dp).size(32.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateSetScreen(
    model: AppViewModel,
    onExportFile: (String) -> Unit,
    onImportFile: () -> Unit,
) {
    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showQrScanner by remember { mutableStateOf(false) }
    var showOcr by rememberSaveable { mutableStateOf(false) }
    var showQrCode by remember { mutableStateOf(false) }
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
                        TextButton(onClick = model::prepareExport) {
                            ShareIcon()
                        }
                        TextButton(onClick = { showDeleteConfirmation = true }) {
                            TrashIcon()
                        }
                    } else {
                        TextButton(onClick = { showQrScanner = true }) {
                            Icon(Icons.Default.QrCode2, contentDescription = "Scan QR code")
                        }
                        TextButton(onClick = onImportFile) {
                            DownloadIcon()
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
                        OutlinedButton(onClick = { showOcr = true }) {
                            Icon(Icons.Default.CameraAlt, contentDescription = "Import cards using camera")
                        }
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
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = model.stripNonAlphanumeric,
                            onCheckedChange = model::updateStripNonAlphanumeric,
                        )
                    }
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
                        Text("Question ↔ Answer", fontSize = 17.sp)
                        Switch(
                            checked = model.swapQuestionAndAnswer,
                            onCheckedChange = model::updateSwapQuestionAndAnswer,
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Learn Mode", fontSize = 17.sp)
                        Switch(checked = model.learnMode, onCheckedChange = model::updateLearnMode)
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
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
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
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Next),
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
    if (showOcr) {
        OcrImportDialog(model.selectedGroup, onDismiss = { showOcr = false }) {
            model.addOcrCards(it)
            showOcr = false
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
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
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

    if (model.showExportFilenameDialog) {
        AlertDialog(
            onDismissRequest = model::cancelExport,
            containerColor = PageColor,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Export learning set")
                    TextButton(onClick = { showQrCode = true }) {
                        Icon(Icons.Default.QrCode2, contentDescription = "Show QR code")
                    }
                }
            },
            text = {
                OutlinedTextField(
                    value = model.exportFilename,
                    onValueChange = model::updateExportFilename,
                    label = { Text("Filename") },
                    singleLine = true,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        model.confirmExportFilename()?.let(onExportFile)
                    },
                ) { Text("Next") }
            },
            dismissButton = { TextButton(onClick = model::cancelExport) { Text("Cancel") } },
        )
    }

    if (showQrCode) {
        model.exportJsonForQr?.let { json ->
            QrCodeDialog(
                json = json,
                pageByteLimit = model.qrPageByteLimit,
                onPageByteLimitSaved = model::saveQrPageByteLimit,
                onDismissRequest = { showQrCode = false },
            )
        } ?: run { showQrCode = false }
    }

    if (showQrScanner) {
        QrImportDialog(
            onDismiss = { showQrScanner = false },
            onPayload = { payload ->
                showQrScanner = false
                model.importJson(payload, invalidMessage = "Could not recognise QR code.")
            },
        )
    }

    if (model.showLeaveCreationConfirmation) {
        AlertDialog(
            onDismissRequest = model::continueEditingCreation,
            containerColor = PageColor,
            title = { Text("Leave without saving?") },
            text = { Text("Your changes will be lost.") },
            confirmButton = {
                Button(onClick = model::continueEditingCreation) {
                    Text("Keep editing")
                }
            },
            dismissButton = {
                TextButton(onClick = model::confirmLeaveCreation) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Leave without saving")
                        DoorIcon()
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
    var searchQuery by remember { mutableStateOf("") }
    val matchingOptions = options.filter { option ->
        option.label.contains(searchQuery, ignoreCase = true) ||
            option.languageTag.contains(searchQuery, ignoreCase = true) ||
            option.enginePackage.contains(searchQuery, ignoreCase = true)
    }
    Column {
        Text(label, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(5.dp))
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = {
                    searchQuery = ""
                    expanded = true
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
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
                onDismissRequest = {
                    searchQuery = ""
                    expanded = false
                },
                modifier = Modifier.heightIn(max = 420.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search languages") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                )
                if (matchingOptions.isEmpty()) {
                    Text(
                        "No matching language",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                matchingOptions.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onSelect(option)
                            searchQuery = ""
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
    isSpeechRecognitionListening: Boolean,
    speechRecognitionError: String?,
    onToggleSpeechRecognition: (String, (String) -> Unit) -> Unit,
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
                Text("${model.practiceNumber} / ${model.practiceTotal}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (model.timerIsArmed || model.stopwatchIsArmed || model.showTimeUpDialog) {
                    Text(
                        "⏱ ${formatTimer(if (model.stopwatchIsArmed) model.elapsedStopwatchSeconds else model.remainingTimerSeconds)}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().weight(0.75f),
                contentAlignment = Alignment.BottomCenter,
            ) {
                SpokenCardText(prompt, "Listen to prompt", backgroundColor) {
                    onSpeak(promptEngine, promptLanguageTag, prompt)
                }
            }
            Spacer(Modifier.height(24.dp))
            if (set.learnMode) {
                SpokenCardText(expectedResponse, "Listen to $responseLabel", backgroundColor) {
                    onSpeak(responseEngine, responseLanguageTag, expectedResponse)
                }
                Spacer(Modifier.height(36.dp))
                Button(onClick = model::advanceLearnMode, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("OK", fontSize = 18.sp) }
            } else PracticeAnswerInput(
                sequence = model.answerSequence,
                enabled = model.feedback == AnswerFeedback.NONE &&
                    model.wrongDialogCard == null && !model.showLeaveConfirmation &&
                    !model.isRetrying,
                label = responseLabel,
                speechLanguageTag = responseLanguageTag,
                isSpeechRecognitionListening = isSpeechRecognitionListening,
                speechRecognitionError = speechRecognitionError,
                onToggleSpeechRecognition = onToggleSpeechRecognition,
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
        model.correctResultCard != null -> CorrectResultDialog(
            expectedResponse = expectedResponse,
            onAcknowledge = model::acknowledgeCorrectResult,
        )
        model.wrongDialogCard != null -> WrongAnswerDialog(
            prompt = prompt,
            expectedResponse = expectedResponse,
            responseLabel = responseLabel,
            onSpeakPrompt = { onSpeak(promptEngine, promptLanguageTag, prompt) },
            onSpeakResponse = { onSpeak(responseEngine, responseLanguageTag, expectedResponse) },
            onAcknowledge = model::acknowledgeWrongAnswer,
        )
        model.isRetrying -> RetryAnswerDialog(
            prompt = prompt,
            responseLabel = responseLabel,
            sequence = model.answerSequence,
            enabled = model.feedback == AnswerFeedback.NONE,
            speechLanguageTag = responseLanguageTag,
            isSpeechRecognitionListening = isSpeechRecognitionListening,
            speechRecognitionError = speechRecognitionError,
            onToggleSpeechRecognition = onToggleSpeechRecognition,
            onTextChanged = model::onAnswerTextChanged,
            onSubmit = model::submitAnswer,
            onDismiss = model::requestLeaveFromRetry,
        )
    }
}

@Composable
private fun SpokenCardText(text: String, description: String, backgroundColor: Color, onSpeak: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSpeak),
        shape = RoundedCornerShape(18.dp),
        color = backgroundColor,
        shadowElevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 25.sp, lineHeight = 32.sp, fontWeight = FontWeight.Normal)
            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = description, modifier = Modifier.clickable(onClick = onSpeak))
        }
    }
}

@Composable
private fun PracticeAnswerInput(
    sequence: Int,
    enabled: Boolean,
    label: String,
    speechLanguageTag: String,
    isSpeechRecognitionListening: Boolean,
    speechRecognitionError: String?,
    onToggleSpeechRecognition: (String, (String) -> Unit) -> Unit,
    onTextChanged: (Boolean) -> Unit,
    onSubmit: (String) -> Unit,
) {
    var answer by remember(sequence) { mutableStateOf(TextFieldValue("")) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(sequence) {
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = answer,
                onValueChange = { value ->
                    onTextChanged(value.text.length > answer.text.length)
                    answer = value
                },
                enabled = enabled,
                label = { Text(label) },
                minLines = 1,
                maxLines = 5,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onSubmit(answer.text) }),
                modifier = Modifier.weight(1f).focusRequester(focusRequester),
            )
            IconButton(
                onClick = {
                    onToggleSpeechRecognition(speechLanguageTag) { recognizedText ->
                        onTextChanged(recognizedText.length > answer.text.length)
                        answer = TextFieldValue(
                            text = recognizedText,
                            selection = TextRange(recognizedText.length),
                        )
                    }
                },
                enabled = enabled || isSpeechRecognitionListening,
            ) {
                Icon(
                    imageVector = if (isSpeechRecognitionListening) Icons.Default.Stop else Icons.Default.Mic,
                    contentDescription = if (isSpeechRecognitionListening) {
                        "Stop speech recognition"
                    } else {
                        "Start speech recognition"
                    },
                )
            }
        }
        if (speechRecognitionError != null) {
            Text(
                speechRecognitionError,
                modifier = Modifier.padding(top = 6.dp),
                color = MaterialTheme.colorScheme.error,
                fontSize = 12.sp,
            )
        }
        Spacer(Modifier.height(36.dp))
        Button(
            onClick = { onSubmit(answer.text) },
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
    onSpeakPrompt: () -> Unit,
    onSpeakResponse: () -> Unit,
    onAcknowledge: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = PageColor,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    prompt,
                    modifier = Modifier.weight(1f).clickable(onClick = onSpeakPrompt),
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Bold,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Listen to prompt",
                    modifier = Modifier.clickable(onClick = onSpeakPrompt),
                )
            }
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.KeyboardArrowDown,
                    contentDescription = "Correct ${responseLabel.lowercase()}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        expectedResponse,
                        modifier = Modifier.weight(1f).clickable(onClick = onSpeakResponse),
                        textAlign = TextAlign.Center,
                        fontSize = 25.sp,
                        lineHeight = 32.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Listen to correct response",
                        modifier = Modifier.clickable(onClick = onSpeakResponse),
                    )
                }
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
    speechLanguageTag: String,
    isSpeechRecognitionListening: Boolean,
    speechRecognitionError: String?,
    onToggleSpeechRecognition: (String, (String) -> Unit) -> Unit,
    onTextChanged: (Boolean) -> Unit,
    onSubmit: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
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
                speechLanguageTag = speechLanguageTag,
                isSpeechRecognitionListening = isSpeechRecognitionListening,
                speechRecognitionError = speechRecognitionError,
                onToggleSpeechRecognition = onToggleSpeechRecognition,
                onTextChanged = onTextChanged,
                onSubmit = onSubmit,
            )
        },
        confirmButton = {},
    )
}

@Composable
private fun CorrectResultDialog(
    expectedResponse: String,
    onAcknowledge: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = {},
        containerColor = PageColor,
        title = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "Correct result",
                    tint = Color(0xFFFFC107),
                    modifier = Modifier.size(52.dp),
                )
            }
        },
        text = {
            Text(
                expectedResponse,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                fontSize = 25.sp,
                lineHeight = 32.sp,
                fontWeight = FontWeight.SemiBold,
            )
        },
        confirmButton = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onAcknowledge) {
                    Text("OK ")
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Confirm",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        },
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
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("⏱", fontSize = 54.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.height(20.dp))
                Text("🥳", fontSize = 72.sp, textAlign = TextAlign.Center)
            }
        },
        confirmButton = {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Button(onClick = onAcknowledge) { Text("Yay! 😊", fontSize = 20.sp) }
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
            Text(if (model.activeSet?.learnMode == true) "Learning complete" else "Great work!", fontSize = 32.sp, fontWeight = FontWeight.Bold)
            if (model.activeSet?.learnMode != true) {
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
            }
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
                                "${formatTimer(((entry.elapsedMillis + 999L) / 1000L).toInt())} " +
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

private fun generateQrBitmap(content: String, size: Int = 800): Bitmap? = runCatching {
    val hints = mapOf(
        EncodeHintType.CHARACTER_SET to "UTF-8",
        EncodeHintType.MARGIN to 4,
    )
    val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, size, size, hints)
    Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also { bitmap ->
        for (x in 0 until size) {
            for (y in 0 until size) {
                bitmap.setPixel(
                    x,
                    y,
                    if (matrix[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE,
                )
            }
        }
    }
}.onFailure { error ->
    Log.e("CardLearningQr", "Failed to generate QR code", error)
}.getOrNull()

@Composable
private fun QrCodeDialog(
    json: String,
    pageByteLimit: Int,
    onPageByteLimitSaved: (Int) -> Unit,
    onDismissRequest: () -> Unit,
) {
    val pages = remember(json, pageByteLimit) { splitQrPayload(json, pageByteLimit) }
    var page by remember(json, pageByteLimit) { mutableStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var byteLimitInput by remember(pageByteLimit) { mutableStateOf(pageByteLimit.toString()) }
    var byteLimitError by remember { mutableStateOf<String?>(null) }
    val bitmap = remember(pages, page) { pages.getOrNull(page)?.let { generateQrBitmap(it, 1100) } }
    LaunchedEffect(pages, page) {
        val payload = pages[page]
        val header = if (payload.startsWith(QR_PAGE_PREFIX)) payload.split(':', limit = 5).take(4).joinToString(":") else "single"
        Log.i("CardLearningQr", "Displaying page=${page + 1}/${pages.size} header=$header bytes=${payload.toByteArray(Charsets.UTF_8).size}")
    }
    Dialog(onDismissRequest = onDismissRequest, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = PageColor,
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("QR code", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    IconButton(onClick = {
                        byteLimitInput = pageByteLimit.toString()
                        byteLimitError = null
                        showSettings = true
                    }) {
                        Icon(Icons.Default.Settings, contentDescription = "QR code settings")
                    }
                }
                if (pages.isEmpty() || bitmap == null) {
                    Text("This set is too large to encode in a QR code.", color = MaterialTheme.colorScheme.error)
                } else {
                    androidx.compose.foundation.Image(
                        bitmap = bitmap.asImageBitmap(),
                        contentDescription = "Learning set QR code, page ${page + 1} of ${pages.size}",
                        modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    )
                    if (pages.size > 1) Text("Page ${page + 1} of ${pages.size}")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { page = (page - 1).coerceAtLeast(0) }, enabled = page > 0) {
                            Text("Previous")
                        }
                        if (page < pages.lastIndex) {
                            Button(onClick = { page++ }) { Text("Next") }
                        } else {
                            Button(onClick = onDismissRequest) { Text("Close") }
                        }
                    }
                }
                if (pages.isEmpty() || bitmap == null) {
                    Button(onClick = onDismissRequest) { Text("Close") }
                }
            }
        }
    }
    if (showSettings) {
        val saveAndClose = {
            val value = byteLimitInput.toIntOrNull()
            if (value == null || value !in 1..MAX_QR_PAGE_BYTE_LIMIT) {
                byteLimitError = "Enter a whole number from 1 to $MAX_QR_PAGE_BYTE_LIMIT."
            } else {
                onPageByteLimitSaved(value)
                showSettings = false
                byteLimitError = null
            }
        }
        AlertDialog(
            onDismissRequest = saveAndClose,
            containerColor = PageColor,
            title = { Text("QR page size") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("If scans often fail, lower this value. Lower values require more QR pages to complete the transfer.")
                    OutlinedTextField(
                        value = byteLimitInput,
                        onValueChange = { input ->
                            if (input.all { it in '0'..'9' }) {
                                byteLimitInput = input
                                byteLimitError = null
                            }
                        },
                        label = { Text("Maximum UTF-8 bytes per page") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    byteLimitError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = { Button(onClick = saveAndClose) { Text("OK") } },
        )
    }
}

@Composable
private fun QrImportDialog(
    onDismiss: () -> Unit,
    onPayload: (String) -> Unit,
) {
    val collector = remember { QrTransferCollector { message -> Log.i("CardLearningQr", message) } }
    var scanning by remember { mutableStateOf(true) }
    var progress by remember { mutableStateOf<QrTransferProgress?>(null) }
    var retryMessage by remember { mutableStateOf<String?>(null) }
    if (scanning) {
        QrScannerDialog(
            onDismiss = onDismiss,
            statusMessage = retryMessage,
            onCodeRecognized = { value ->
                val result = collector.accept(value)
                if (result is QrTransferProgress.Invalid) {
                    retryMessage = "${result.reason} Try scanning again."
                    false
                } else {
                    retryMessage = null
                    scanning = false
                    progress = result
                    (result as? QrTransferProgress.Complete)?.let { onPayload(it.payload) }
                    true
                }
            },
        )
    } else {
        val incomplete = progress as? QrTransferProgress.Incomplete
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = PageColor,
            title = { Text("Scan next QR code") },
            text = {
                Text(
                    "${incomplete?.scanned ?: 0} of ${incomplete?.total ?: 0} pages scanned. Scan page ${incomplete?.nextPage ?: 1} to continue.",
                )
            },
            confirmButton = {
                Button(onClick = { scanning = true }) { Text("Scan next") }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
    }
}

@Composable
private fun QrScannerDialog(
    onDismiss: () -> Unit,
    statusMessage: String? = null,
    onCodeRecognized: (String) -> Boolean,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasCameraPermission = granted }
    LaunchedEffect(Unit) {
        if (!hasCameraPermission) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!hasCameraPermission) {
        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = PageColor,
            title = { Text("Camera permission required") },
            text = { Text("Allow camera access to scan a learning set or group QR code.") },
            confirmButton = {
                Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Allow camera")
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
        return
    }

    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanEnabled = remember { AtomicBoolean(true) }
    val disposed = remember { AtomicBoolean(false) }
    val providerFuture = remember { ProcessCameraProvider.getInstance(context) }
    val preview = remember { Preview.Builder().build() }
    val analysis = remember {
        ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
    }
    val latestOnCodeRecognized by rememberUpdatedState(onCodeRecognized)
    val sessionId = remember { java.util.UUID.randomUUID().toString().take(8) }
    DisposableEffect(Unit) {
        Log.i("CardLearningQr", "Scanner session=$sessionId opened")
        onDispose {
            disposed.set(true)
            scanEnabled.set(false)
            analysis.clearAnalyzer()
            if (providerFuture.isDone) {
                runCatching { providerFuture.get().unbind(preview, analysis) }.onFailure {
                    Log.e("CardLearningQr", "Scanner session=$sessionId cleanup failed", it)
                }
            }
            cameraExecutor.shutdown()
            Log.i("CardLearningQr", "Scanner session=$sessionId disposed; camera unbound and analyzer cleared")
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = Color.Black) {
            Box(modifier = Modifier.fillMaxSize()) {
                AndroidView(
                    factory = { viewContext ->
                        val previewView = PreviewView(viewContext)
                        previewView.scaleType = PreviewView.ScaleType.FILL_CENTER
                        providerFuture.addListener({
                            if (disposed.get()) return@addListener
                            runCatching {
                                val provider = providerFuture.get()
                                preview.surfaceProvider = previewView.surfaceProvider
                                val reader = MultiFormatReader()
                                var frameCount = 0
                                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                                    try {
                                        if (disposed.get() || !scanEnabled.get()) return@setAnalyzer
                                        frameCount++
                                        if (frameCount == 1 || frameCount % 120 == 0) {
                                            Log.d("CardLearningQr", "Scanner session=$sessionId frames=$frameCount image=${imageProxy.width}x${imageProxy.height} rotation=${imageProxy.imageInfo.rotationDegrees}")
                                        }
                                        val result = decodeQrFromImage(imageProxy, reader)
                                        if (result != null && scanEnabled.compareAndSet(true, false)) {
                                            Log.i("CardLearningQr", "Scanner session=$sessionId decoded chars=${result.length} after frames=$frameCount")
                                            Handler(Looper.getMainLooper()).post {
                                                if (!disposed.get() && !latestOnCodeRecognized(result)) {
                                                    Log.i("CardLearningQr", "Scanner session=$sessionId page rejected; resuming camera scan")
                                                    Handler(Looper.getMainLooper()).postDelayed({
                                                        if (!disposed.get()) scanEnabled.set(true)
                                                    }, 1000L)
                                                }
                                            }
                                        }
                                    } catch (error: Exception) {
                                        Log.e("CardLearningQr", "Scanner session=$sessionId frame analysis failed", error)
                                    } finally {
                                        imageProxy.close()
                                    }
                                }
                                provider.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis,
                                )
                                Log.i("CardLearningQr", "Scanner session=$sessionId camera bound")
                            }.onFailure { error ->
                                Log.e("CardLearningQr", "Could not bind camera", error)
                            }
                        }, ContextCompat.getMainExecutor(viewContext))
                        previewView
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
                ) { Text("Close", color = Color.White) }
                Text(
                    statusMessage ?: "Point the camera at a learning set or group QR code",
                    modifier = Modifier.align(Alignment.BottomCenter).padding(24.dp),
                    color = Color.White,
                )
            }
        }
    }
}

@androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
private fun decodeQrFromImage(imageProxy: ImageProxy, reader: MultiFormatReader): String? {
    val image = imageProxy.image ?: return null
    val plane = image.planes.firstOrNull() ?: return null
    val width = image.width
    val height = image.height
    val buffer = plane.buffer.duplicate()
    val bufferStart = buffer.position()
    val luminance = ByteArray(width * height)
    for (y in 0 until height) {
        for (x in 0 until width) {
            val index = bufferStart + y * plane.rowStride + x * plane.pixelStride
            luminance[y * width + x] = if (index < buffer.limit()) buffer.get(index) else 0
        }
    }

    data class LuminanceFrame(val bytes: ByteArray, val width: Int, val height: Int)

    fun rotateClockwise(frame: LuminanceFrame, quarterTurns: Int): LuminanceFrame {
        val turns = quarterTurns.mod(4)
        if (turns == 0) return frame
        var current = frame
        repeat(turns) {
            val rotated = ByteArray(current.width * current.height)
            val rotatedWidth = current.height
            for (y in 0 until current.height) {
                for (x in 0 until current.width) {
                    val rotatedX = current.height - 1 - y
                    val rotatedY = x
                    rotated[rotatedY * rotatedWidth + rotatedX] = current.bytes[y * current.width + x]
                }
            }
            current = LuminanceFrame(rotated, rotatedWidth, current.width)
        }
        return current
    }

    fun decode(frame: LuminanceFrame): String? {
        val source = PlanarYUVLuminanceSource(
            frame.bytes,
            frame.width,
            frame.height,
            0,
            0,
            frame.width,
            frame.height,
            false,
        )
        return try {
            reader.decode(BinaryBitmap(HybridBinarizer(source))).text
        } catch (_: Exception) {
            null
        } finally {
            reader.reset()
        }
    }

    val frame = LuminanceFrame(luminance, width, height)
    val requestedTurns = (imageProxy.imageInfo.rotationDegrees / 90).mod(4)
    // CameraX reports clockwise correction degrees. Try that orientation first, then
    // the remaining orientations so devices with unusual sensor rotations still work.
    val turnsToTry = listOf(requestedTurns, 0, 1, 2, 3).distinct()
    for (turns in turnsToTry) {
        decode(rotateClockwise(frame, turns))?.let { return it }
    }
    return null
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
private fun ShareIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val stroke = 1.7.dp.toPx()
        val top = androidx.compose.ui.geometry.Offset(14.dp.toPx(), 4.dp.toPx())
        val left = androidx.compose.ui.geometry.Offset(5.dp.toPx(), 10.dp.toPx())
        val bottom = androidx.compose.ui.geometry.Offset(14.dp.toPx(), 16.dp.toPx())
        drawLine(color, left, top, stroke)
        drawLine(color, left, bottom, stroke)
        drawCircle(color, 2.2.dp.toPx(), left)
        drawCircle(color, 2.2.dp.toPx(), top)
        drawCircle(color, 2.2.dp.toPx(), bottom)
    }
}

@Composable
private fun DownloadIcon(modifier: Modifier = Modifier) {
    val color = LocalContentColor.current
    Canvas(modifier.size(20.dp)) {
        val stroke = 1.7.dp.toPx()
        val centerX = 10.dp.toPx()
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(centerX, 2.dp.toPx()),
            androidx.compose.ui.geometry.Offset(centerX, 12.dp.toPx()),
            stroke,
        )
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(6.dp.toPx(), 9.dp.toPx()),
            androidx.compose.ui.geometry.Offset(centerX, 13.dp.toPx()),
            stroke,
        )
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(14.dp.toPx(), 9.dp.toPx()),
            androidx.compose.ui.geometry.Offset(centerX, 13.dp.toPx()),
            stroke,
        )
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(3.dp.toPx(), 16.dp.toPx()),
            androidx.compose.ui.geometry.Offset(17.dp.toPx(), 16.dp.toPx()),
            stroke,
        )
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(3.dp.toPx(), 16.dp.toPx()),
            androidx.compose.ui.geometry.Offset(3.dp.toPx(), 13.dp.toPx()),
            stroke,
        )
        drawLine(
            color,
            androidx.compose.ui.geometry.Offset(17.dp.toPx(), 16.dp.toPx()),
            androidx.compose.ui.geometry.Offset(17.dp.toPx(), 13.dp.toPx()),
            stroke,
        )
    }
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
