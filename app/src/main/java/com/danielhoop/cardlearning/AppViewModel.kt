package com.danielhoop.cardlearning

import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val database = LearningDatabase(application)

    var screen by mutableStateOf(AppScreen.HOME)
        private set
    var groups by mutableStateOf<List<LearningGroup>>(emptyList())
        private set
    var sets by mutableStateOf<List<LearningSet>>(emptyList())
        private set
    var selectedGroup by mutableStateOf<LearningGroup?>(null)
        private set
    var isGroupLoading by mutableStateOf(false)
        private set
    var groupName by mutableStateOf("")
        private set
    var groupCreationError by mutableStateOf<String?>(null)
        private set
    var isCreatingGroup by mutableStateOf(false)
        private set
    var editingGroupId by mutableStateOf<Long?>(null)
        private set
    var editingGroupName by mutableStateOf("")
        private set
    var editingGroupOcrRules by mutableStateOf<List<OcrRemovalRule>>(emptyList())
        private set
    var groupEditError by mutableStateOf<String?>(null)
        private set
    var isSavingGroup by mutableStateOf(false)
        private set
    var sortAscending by mutableStateOf(true)
        private set
    var isLoading by mutableStateOf(true)
        private set
    var repeatSetWhenNoMistakes by mutableStateOf(false)
        private set
    var showCorrectResult by mutableStateOf(false)
        private set
    var qrPageByteLimit by mutableIntStateOf(DEFAULT_QR_PAGE_BYTE_LIMIT)
        private set
    var repeatMistakesCount by mutableIntStateOf(DEFAULT_REPEAT_MISTAKES_COUNT)
        private set
    var repeatMistakesCountText by mutableStateOf(DEFAULT_REPEAT_MISTAKES_COUNT.toString())
        private set
    private var savedDefaultQuestionLanguageTag = ""
    private var savedDefaultQuestionTtsEngine = ""
    private var savedDefaultAnswerLanguageTag = ""
    private var savedDefaultAnswerTtsEngine = ""

    var availableLanguages by mutableStateOf(
        listOf(
            LanguageOption(
                enginePackage = "",
                languageTag = Locale.getDefault().toLanguageTag(),
                label = Locale.getDefault().displayName,
            ),
        ),
    )
        private set
    var defaultQuestionLanguage by mutableStateOf(availableLanguages.first())
        private set
    var defaultAnswerLanguage by mutableStateOf(availableLanguages.first())
        private set
    var setName by mutableStateOf("")
        private set
    var selectedQuestionLanguage by mutableStateOf(availableLanguages.first())
        private set
    var selectedAnswerLanguage by mutableStateOf(availableLanguages.first())
        private set
    var toleranceText by mutableStateOf("0")
        private set
    var ignoreCase by mutableStateOf(false)
        private set
    var stripNonAlphanumeric by mutableStateOf(true)
        private set
    var swapQuestionAndAnswer by mutableStateOf(false)
        private set
    var learnMode by mutableStateOf(false)
        private set
    var cardDrafts by mutableStateOf(defaultDrafts())
        private set
    var creationError by mutableStateOf<String?>(null)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var editingSetId by mutableStateOf<Long?>(null)
        private set
    var showExportFilenameDialog by mutableStateOf(false)
        private set
    var exportFilename by mutableStateOf("")
        private set
    private var exportJson: String? = null
    val exportJsonForQr: String?
        get() = exportJson

    fun groupJsonForQr(): String? {
        val group = selectedGroup ?: return null
        return JSONObject().apply {
            put("type", "group")
            put("n", group.name)
            put("sets", JSONArray().apply {
                sortedSets.forEach { set -> put(JSONObject(setToJson(set))) }
            })
        }.toString()
    }

    fun prepareGroupExport() {
        val group = selectedGroup ?: return
        exportJson = groupJsonForQr() ?: return
        exportFilename = safeExportFilename(group.name)
        showExportFilenameDialog = true
    }

    var activeSet by mutableStateOf<LearningSet?>(null)
        private set
    var currentCard by mutableStateOf<LearningCard?>(null)
        private set
    var practiceNumber by mutableIntStateOf(0)
        private set
    var practiceTotal by mutableIntStateOf(0)
        private set
    var errorCount by mutableIntStateOf(0)
        private set
    var feedback by mutableStateOf(AnswerFeedback.NONE)
        private set
    var wrongDialogCard by mutableStateOf<LearningCard?>(null)
        private set
    var correctResultCard by mutableStateOf<LearningCard?>(null)
        private set
    var answerSequence by mutableIntStateOf(0)
        private set
    var isRetrying by mutableStateOf(false)
        private set
    var showLeaveConfirmation by mutableStateOf(false)
        private set
    var showLeaveCreationConfirmation by mutableStateOf(false)
        private set
    var creationDirty by mutableStateOf(false)
        private set

    var timerMinutes by mutableIntStateOf(30)
        private set
    var timerIsArmed by mutableStateOf(false)
        private set
    var remainingTimerSeconds by mutableIntStateOf(30 * 60)
        private set
    var stopwatchIsArmed by mutableStateOf(false)
        private set
    var elapsedStopwatchSeconds by mutableIntStateOf(0)
        private set
    val isPracticeClockActive: Boolean get() = timerIsArmed || stopwatchIsArmed
    var showTimeUpDialog by mutableStateOf(false)
        private set
    var timerHistory by mutableStateOf<List<TimerHistoryEntry>>(emptyList())
        private set
    var setHistory by mutableStateOf<List<SetHistoryEntry>?>(null)
        private set
    var setHistoryError by mutableStateOf(false)
        private set
    var isTimerHistoryLoading by mutableStateOf(false)
        private set

    private var nextDraftKey = 10L
    private var practiceCards = emptyList<LearningCard>()
    private var practiceIndex = 0
    private var firstRoundLength = 0
    private val wrongCardIds = mutableSetOf<Long>()
    private var transitionJob: Job? = null
    private var setCompletionJob: Job? = null
    private var rightAttempts = 0
    private var wrongAttempts = 0
    private var setOrderSaveJob: Job? = null

    private var timerJob: Job? = null
    private var clockSaveJob: Job? = null
    private var historySaveJob: Job? = null
    private var remainingTimerMillis = 30L * 60L * 1000L
    private var elapsedStopwatchMillis = 0L
    private var lastClockSaveMillis = 0L
    private var activeUntilElapsedMillis = 0L
    private var lastTimerTickElapsedMillis = 0L
    private var timedAnswerCount = 0
    private var timedCorrectAnswers = 0

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val savedMinutes = database.loadTimerMinutes()
                Triple(
                    database.loadGroups() to database.loadQrPageByteLimit(),
                    savedMinutes to database.loadClockProgress(),
                    database.loadPracticeSettings(),
                )
            }
            groups = loaded.first.first
            qrPageByteLimit = loaded.first.second
            loaded.second.first?.let { minutes ->
                timerMinutes = minutes
                remainingTimerMillis = minutes * 60_000L
                updateDisplayedTimerSeconds()
            }
            loaded.second.second?.let { clock ->
                timerMinutes = clock.minutes
                timerIsArmed = clock.mode == 1 && clock.remainingMillis > 0
                stopwatchIsArmed = clock.mode == 2
                remainingTimerMillis = if (timerIsArmed) clock.remainingMillis else clock.minutes * 60_000L
                elapsedStopwatchMillis = clock.elapsedMillis
                timedAnswerCount = clock.answerCount
                timedCorrectAnswers = clock.correctAnswers
                updateDisplayedTimerSeconds()
                updateDisplayedStopwatchSeconds()
            }
            repeatSetWhenNoMistakes = loaded.third.repeatSetWhenNoMistakes
            showCorrectResult = loaded.third.showCorrectResult
            repeatMistakesCount = loaded.third.repeatMistakesCount
            repeatMistakesCountText = loaded.third.repeatMistakesCount.toString()
            defaultQuestionLanguage = languageFromSettings(
                loaded.third.defaultQuestionLanguageTag,
                loaded.third.defaultQuestionTtsEngine,
            )
            defaultAnswerLanguage = languageFromSettings(
                loaded.third.defaultAnswerLanguageTag,
                loaded.third.defaultAnswerTtsEngine,
            )
            savedDefaultQuestionLanguageTag = loaded.third.defaultQuestionLanguageTag
            savedDefaultQuestionTtsEngine = loaded.third.defaultQuestionTtsEngine
            savedDefaultAnswerLanguageTag = loaded.third.defaultAnswerLanguageTag
            savedDefaultAnswerTtsEngine = loaded.third.defaultAnswerTtsEngine
            isLoading = false
        }
    }

    fun saveQrPageByteLimit(value: Int) {
        if (value !in 1..MAX_QR_PAGE_BYTE_LIMIT) return
        qrPageByteLimit = value
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { database.saveQrPageByteLimit(value) }
                .onFailure { Log.e("CardLearningQr", "Could not save QR page byte limit", it) }
        }
    }

    val sortedSets: List<LearningSet>
        get() = when (selectedGroup?.setSortMode ?: 0) {
            1 -> sets.sortedByDescending { it.name.lowercase() }
            2 -> sets.sortedWith(compareBy<LearningSet> { it.manualPosition }.thenBy { it.id })
            else -> sets.sortedBy { it.name.lowercase() }
        }

    fun cycleSetSortMode() {
        val group = selectedGroup ?: return
        val updated = group.copy(setSortMode = (group.setSortMode + 1) % 3)
        selectedGroup = updated
        groups = groups.map { if (it.id == group.id) updated else it }
        val previous = setOrderSaveJob
        setOrderSaveJob = viewModelScope.launch(Dispatchers.IO) { previous?.join(); database.saveSetSortMode(group.id, updated.setSortMode) }
    }

    fun moveManualSet(fromId: Long, toId: Long) {
        if (selectedGroup?.setSortMode != 2 || fromId == toId) return
        val ordered = sortedSets.toMutableList()
        val from = ordered.indexOfFirst { it.id == fromId }
        val to = ordered.indexOfFirst { it.id == toId }
        if (from < 0 || to < 0) return
        ordered.add(to, ordered.removeAt(from))
        sets = ordered.mapIndexed { index, set -> set.copy(manualPosition = index) }
    }

    fun saveManualSetOrder() {
        val groupId = selectedGroup?.id ?: return
        val ids = sets.sortedBy { it.manualPosition }.map { it.id }
        val previous = setOrderSaveJob
        setOrderSaveJob = viewModelScope.launch(Dispatchers.IO) { previous?.join(); database.saveManualSetOrder(groupId, ids) }
    }

    val sortedGroups: List<LearningGroup>
        get() = if (sortAscending) {
            groups.sortedBy { it.name.lowercase() }
        } else {
            groups.sortedByDescending { it.name.lowercase() }
        }

    fun updateLanguages(languages: List<LanguageOption>) {
        if (languages.isEmpty()) return
        val previousQuestion = selectedQuestionLanguage
        val previousAnswer = selectedAnswerLanguage
        val previousDefaultQuestion = if (savedDefaultQuestionLanguageTag.isNotBlank()) {
            LanguageOption(
                savedDefaultQuestionTtsEngine,
                savedDefaultQuestionLanguageTag,
                savedDefaultQuestionLanguageTag,
            )
        } else defaultQuestionLanguage
        val previousDefaultAnswer = if (savedDefaultAnswerLanguageTag.isNotBlank()) {
            LanguageOption(
                savedDefaultAnswerTtsEngine,
                savedDefaultAnswerLanguageTag,
                savedDefaultAnswerLanguageTag,
            )
        } else defaultAnswerLanguage
        val matchingQuestion = languages.firstOrNull {
            it.enginePackage == previousQuestion.enginePackage &&
                it.languageTag == previousQuestion.languageTag
        }
        val matchingAnswer = languages.firstOrNull {
            it.enginePackage == previousAnswer.enginePackage &&
                it.languageTag == previousAnswer.languageTag
        }
        val matchingDefaultQuestion = languages.firstOrNull {
            it.enginePackage == previousDefaultQuestion.enginePackage &&
                it.languageTag == previousDefaultQuestion.languageTag
        }
        val matchingDefaultAnswer = languages.firstOrNull {
            it.enginePackage == previousDefaultAnswer.enginePackage &&
                it.languageTag == previousDefaultAnswer.languageTag
        }
        val preserveQuestion = editingSetId != null && matchingQuestion == null
        val preserveAnswer = editingSetId != null && matchingAnswer == null
        availableLanguages = (languages +
            listOfNotNull(previousQuestion.takeIf { preserveQuestion }) +
            listOfNotNull(previousAnswer.takeIf { preserveAnswer }))
            .distinctBy { it.enginePackage to it.languageTag }
        val defaultLanguage = languages.firstOrNull {
            it.languageTag == Locale.getDefault().toLanguageTag()
        } ?: languages.first()
        selectedQuestionLanguage = matchingQuestion
            ?: previousQuestion.takeIf { preserveQuestion }
            ?: defaultLanguage
        selectedAnswerLanguage = matchingAnswer
            ?: previousAnswer.takeIf { preserveAnswer }
            ?: languages.firstOrNull { it.languageTag == Locale.getDefault().toLanguageTag() }
            ?: languages.first()
        defaultQuestionLanguage = matchingDefaultQuestion
            ?: languages.firstOrNull { it.languageTag == previousDefaultQuestion.languageTag }
            ?: defaultLanguage
        defaultAnswerLanguage = matchingDefaultAnswer
            ?: languages.firstOrNull { it.languageTag == previousDefaultAnswer.languageTag }
            ?: defaultLanguage
    }

    fun openCreateGroup() {
        groupName = ""
        groupCreationError = null
        screen = AppScreen.CREATE_GROUP
    }

    fun updateGroupName(value: String) {
        groupName = value
        groupCreationError = null
    }

    fun createGroup() {
        if (isCreatingGroup) return
        val name = groupName.trim()
        if (name.isEmpty()) {
            groupCreationError = "Enter a name for this group."
            return
        }
        isCreatingGroup = true
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val id = database.createGroup(name)
                    database.loadGroups() to id
                }
            }
            result.onSuccess { (loadedGroups, groupId) ->
                groups = loadedGroups
                selectedGroup = loadedGroups.first { it.id == groupId }
                sets = emptyList()
                screen = AppScreen.GROUP_SETS
            }.onFailure {
                groupCreationError = if (groups.any { it.name.equals(name, ignoreCase = true) }) {
                    "A group with this name already exists."
                } else {
                    "The group could not be created. Please try again."
                }
            }
            isCreatingGroup = false
        }
    }

    fun cancelCreateGroup() {
        groupCreationError = null
        screen = AppScreen.HOME
    }

    fun importLearningObjectJson(json: String) {
        val root = runCatching { JSONObject(json) }.getOrElse {
            groupCreationError = "Could not recognise this .cl file."
            Log.e("CardLearningImport", "Could not parse learning object JSON", it)
            return
        }
        when {
            root.optString("type") == "group" -> importGroupJson(json)
            root.has("c") && root.has("n") -> {
                val groupJson = JSONObject().apply {
                    put("type", "group")
                    put("n", root.optString("n").trim().ifEmpty { "Imported group" })
                    put("sets", JSONArray().put(root))
                }
                importGroupJson(groupJson.toString())
            }
            else -> {
                groupCreationError = "This file does not contain a learning group or set."
            }
        }
    }

    fun importGroupJson(json: String) {
        if (isCreatingGroup) return
        Log.i("CardLearningQr", "Parsing group payload bytes=${json.toByteArray(Charsets.UTF_8).size}")
        val imported = runCatching {
            val root = JSONObject(json)
            require(root.getString("type") == "group")
            val importedSets = root.getJSONArray("sets").let { array ->
                buildList {
                    for (index in 0 until array.length()) {
                        val set = array.getJSONObject(index)
                        val cards = set.getJSONArray("c")
                        val questionLanguage = languageFromTag(set.getString("ql"))
                        val answerLanguage = languageFromTag(set.getString("al"))
                        add(
                            LearningSet(
                                id = index.toLong(),
                                name = set.getString("n").trim().ifEmpty { "Imported set" },
                                questionLanguageTag = questionLanguage.languageTag,
                                questionTtsEngine = questionLanguage.enginePackage,
                                answerLanguageTag = answerLanguage.languageTag,
                                answerTtsEngine = answerLanguage.enginePackage,
                                tolerancePercent = set.getInt("t").coerceIn(0, 100),
                                ignoreCase = set.getBoolean("i"),
                                stripNonAlphanumeric = set.getBoolean("s"),
                                swapQuestionAndAnswer = set.getBoolean("x"),
                                learnMode = set.optBoolean("l", false),
                                cards = buildList {
                                    for (cardIndex in 0 until cards.length()) {
                                        val card = cards.getJSONArray(cardIndex)
                                        add(LearningCard(cardIndex.toLong(), card.getString(0), card.getString(1)))
                                    }
                                },
                                lastErrorCount = null,
                            ),
                        )
                    }
                }
            }
            root.getString("n").trim().ifEmpty { "Imported group" } to importedSets
        }.getOrElse {
            Log.e("CardLearningQr", "Group payload parsing failed", it)
            groupCreationError = "Could not recognise group QR code."
            return
        }
        isCreatingGroup = true
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val groupId = database.importGroup(imported.first, imported.second)
                    database.loadGroups() to (groupId to database.loadSets(groupId))
                }
            }
            result.onSuccess { (loadedGroups, groupData) ->
                groups = loadedGroups
                selectedGroup = loadedGroups.first { it.id == groupData.first }
                sets = groupData.second
                groupCreationError = null
                screen = AppScreen.GROUP_SETS
                Log.i("CardLearningQr", "Group import complete groupId=${groupData.first} sets=${groupData.second.size}")
            }.onFailure {
                Log.e("CardLearningQr", "Group persistence failed", it)
                groupCreationError = "The group could not be imported. Please try again."
            }
            isCreatingGroup = false
        }
    }

    private fun languageFromTag(tag: String): LanguageOption = availableLanguages.firstOrNull {
        it.languageTag.equals(tag, ignoreCase = true)
    } ?: availableLanguages.first()

    fun openEditGroup(group: LearningGroup) {
        editingGroupId = group.id
        editingGroupName = group.name
        editingGroupOcrRules = group.ocrRules
        groupEditError = null
        screen = AppScreen.GROUP_SETTINGS
    }

    fun updateEditingGroupName(value: String) {
        editingGroupName = value
        groupEditError = null
    }

    fun addOcrRemovalRule() { editingGroupOcrRules = editingGroupOcrRules + OcrRemovalRule() }
    fun updateOcrRemovalRule(index: Int, rule: OcrRemovalRule) {
        editingGroupOcrRules = editingGroupOcrRules.toMutableList().also { it[index] = rule }
        groupEditError = null
    }
    fun removeOcrRemovalRule(index: Int) {
        editingGroupOcrRules = editingGroupOcrRules.filterIndexed { i, _ -> i != index }
        groupEditError = null
    }

    fun cancelGroupEdit() {
        editingGroupId = null
        groupEditError = null
        screen = AppScreen.HOME
    }

    fun saveGroupEdit() {
        if (isSavingGroup) return
        val groupId = editingGroupId ?: return
        val name = editingGroupName.trim()
        val rules = editingGroupOcrRules.filter { it.text.isNotEmpty() }
        if (rules.any { it.regex && runCatching { Regex(it.text) }.isFailure }) {
            groupEditError = "One of the OCR regular expressions is invalid."
            return
        }
        if (name.isEmpty()) {
            groupEditError = "Enter a name for this group."
            return
        }
        isSavingGroup = true
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    database.updateGroup(groupId, name, rules)
                    database.loadGroups()
                }
            }
            result.onSuccess { loadedGroups ->
                groups = loadedGroups
                selectedGroup = selectedGroup?.let { selected ->
                    loadedGroups.firstOrNull { it.id == selected.id }
                }
                editingGroupId = null
                groupEditError = null
                screen = AppScreen.GROUP_SETS.takeIf { selectedGroup != null } ?: AppScreen.HOME
            }.onFailure {
                groupEditError = if (groups.any {
                        it.id != groupId && it.name.equals(name, ignoreCase = true)
                    }
                ) {
                    "A group with this name already exists."
                } else {
                    "The group could not be saved. Please try again."
                }
            }
            isSavingGroup = false
        }
    }

    fun deleteEditingGroup() {
        if (isSavingGroup) return
        val groupId = editingGroupId ?: return
        isSavingGroup = true
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    database.deleteGroup(groupId)
                    database.loadGroups()
                }
            }
            result.onSuccess { loadedGroups ->
                groups = loadedGroups
                selectedGroup = null
                sets = emptyList()
                editingGroupId = null
                groupEditError = null
                screen = AppScreen.HOME
            }.onFailure {
                groupEditError = "The group could not be deleted. Please try again."
            }
            isSavingGroup = false
        }
    }

    fun openGroup(group: LearningGroup) {
        selectedGroup = group
        isGroupLoading = true
        screen = AppScreen.GROUP_SETS
        viewModelScope.launch {
            setOrderSaveJob?.join()
            sets = withContext(Dispatchers.IO) { database.loadSets(group.id) }
            isGroupLoading = false
        }
    }

    fun leaveGroup() {
        selectedGroup = null
        sets = emptyList()
        screen = AppScreen.HOME
    }

    fun openCreateSet() {
        if (selectedGroup == null) return
        editingSetId = null
        creationDirty = false
        showLeaveCreationConfirmation = false
        exportJson = null
        showExportFilenameDialog = false
        setName = ""
        selectedQuestionLanguage = defaultQuestionLanguage
        selectedAnswerLanguage = defaultAnswerLanguage
        toleranceText = "0"
        ignoreCase = false
        stripNonAlphanumeric = true
        swapQuestionAndAnswer = false
        learnMode = false
        nextDraftKey = 1L
        cardDrafts = defaultDrafts()
        creationError = null
        screen = AppScreen.CREATE_SET
    }

    fun openEditSet(set: LearningSet) {
        editingSetId = set.id
        creationDirty = false
        showLeaveCreationConfirmation = false
        setName = set.name
        selectedQuestionLanguage = findOrAddLanguage(
            enginePackage = set.questionTtsEngine,
            languageTag = set.questionLanguageTag,
        )
        selectedAnswerLanguage = findOrAddLanguage(
            enginePackage = set.answerTtsEngine,
            languageTag = set.answerLanguageTag,
        )
        toleranceText = set.tolerancePercent.toString()
        ignoreCase = set.ignoreCase
        stripNonAlphanumeric = set.stripNonAlphanumeric
        swapQuestionAndAnswer = set.swapQuestionAndAnswer
        learnMode = set.learnMode
        val loadedDrafts = set.cards.mapIndexed { index, card ->
            CardDraft(key = index.toLong(), question = card.question, answer = card.answer)
        }
        nextDraftKey = maxOf(1, loadedDrafts.size).toLong()
        cardDrafts = loadedDrafts.ifEmpty { listOf(CardDraft(key = 0L)) }
        creationError = null
        screen = AppScreen.CREATE_SET
    }

    fun updateSetName(value: String) {
        setName = value
        markCreationDirty()
        creationError = null
    }

    fun chooseQuestionLanguage(value: LanguageOption) {
        selectedQuestionLanguage = value
        markCreationDirty()
    }

    fun chooseAnswerLanguage(value: LanguageOption) {
        selectedAnswerLanguage = value
        markCreationDirty()
    }

    fun updateTolerance(value: String) {
        if (value.all(Char::isDigit)) toleranceText = value
        markCreationDirty()
        creationError = null
    }

    fun updateIgnoreCase(value: Boolean) {
        ignoreCase = value
        markCreationDirty()
    }

    fun updateStripNonAlphanumeric(value: Boolean) {
        stripNonAlphanumeric = value
        markCreationDirty()
    }

    fun updateSwapQuestionAndAnswer(value: Boolean) {
        swapQuestionAndAnswer = value
        markCreationDirty()
    }

    fun updateLearnMode(value: Boolean) {
        learnMode = value
        markCreationDirty()
    }

    fun updateShowCorrectResult(value: Boolean) {
        showCorrectResult = value
    }

    fun chooseDefaultQuestionLanguage(value: LanguageOption) {
        defaultQuestionLanguage = value
        savedDefaultQuestionLanguageTag = value.languageTag
        savedDefaultQuestionTtsEngine = value.enginePackage
    }

    fun chooseDefaultAnswerLanguage(value: LanguageOption) {
        defaultAnswerLanguage = value
        savedDefaultAnswerLanguageTag = value.languageTag
        savedDefaultAnswerTtsEngine = value.enginePackage
    }

    fun updateQuestion(key: Long, value: String) {
        cardDrafts = cardDrafts.map { if (it.key == key) it.copy(question = value) else it }
        markCreationDirty()
        creationError = null
    }

    fun updateAnswer(key: Long, value: String) {
        cardDrafts = cardDrafts.map { if (it.key == key) it.copy(answer = value) else it }
        markCreationDirty()
        creationError = null
    }

    fun addCard(): Long {
        val key = nextDraftKey++
        cardDrafts = cardDrafts + CardDraft(key = key)
        markCreationDirty()
        return key
    }

    fun addOcrCards(cards: List<Pair<String, String>>) {
        if (cards.isEmpty()) return
        cardDrafts = cardDrafts.filterNot { it.question.isBlank() && it.answer.isBlank() } +
            cards.map { (question, answer) -> CardDraft(nextDraftKey++, question, answer) }
        markCreationDirty()
        creationError = null
    }

    fun removeCardDraft(key: Long) {
        cardDrafts = cardDrafts.filterNot { it.key == key }
        markCreationDirty()
        creationError = null
    }

    fun saveSet() {
        saveSetInternal(exportAfterSave = false)
    }

    fun prepareExport() {
        if (editingSetId == null) return
        saveSetInternal(exportAfterSave = true)
    }

    private fun saveSetInternal(exportAfterSave: Boolean) {
        if (isSaving) return
        val groupId = selectedGroup?.id
        if (groupId == null) {
            creationError = "Choose a group before creating a learning set."
            return
        }
        val trimmedName = setName.trim()
        val tolerance = toleranceText.toIntOrNull()
        val nonEmptyCards = cardDrafts
            .map { it.question.trim() to it.answer.trim() }
            .filterNot { (question, answer) -> question.isEmpty() && answer.isEmpty() }

        creationError = when {
            trimmedName.isEmpty() -> "Enter a name for this set."
            tolerance == null || tolerance !in 0..100 -> "Tolerance must be from 0 to 100%."
            nonEmptyCards.isEmpty() -> "Enter at least one question and answer."
            nonEmptyCards.any { (question, answer) -> question.isEmpty() || answer.isEmpty() } ->
                "Every non-empty card needs both a question and an answer."
            else -> null
        }
        if (creationError != null || tolerance == null) return

        isSaving = true
        viewModelScope.launch {
            setOrderSaveJob?.join()
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    database.saveSet(
                        setId = editingSetId,
                        groupId = groupId,
                        name = trimmedName,
                        questionLanguage = selectedQuestionLanguage,
                        answerLanguage = selectedAnswerLanguage,
                        tolerancePercent = tolerance,
                        ignoreCase = ignoreCase,
                        stripNonAlphanumeric = stripNonAlphanumeric,
                        swapQuestionAndAnswer = swapQuestionAndAnswer,
                        learnMode = learnMode,
                        cards = nonEmptyCards,
                    )
                    database.loadSets(groupId)
                }
            }
            result.onSuccess { loadedSets ->
                sets = loadedSets
                creationDirty = false
                showLeaveCreationConfirmation = false
                if (exportAfterSave) {
                    val savedSet = loadedSets.firstOrNull { it.id == editingSetId }
                    if (savedSet == null) {
                        creationError = "The set could not be loaded for export."
                    } else {
                        exportJson = setToJson(savedSet)
                        exportFilename = safeExportFilename(savedSet.name)
                        showExportFilenameDialog = true
                        creationError = null
                    }
                } else {
                    editingSetId = null
                    screen = AppScreen.GROUP_SETS
                }
            }.onFailure {
                creationError = if (sets.any {
                        it.id != editingSetId && it.name.equals(trimmedName, ignoreCase = true)
                    }
                ) {
                    "A set with this name already exists."
                } else {
                    "The set could not be saved. Please try again."
                }
            }
            isSaving = false
        }
    }

    fun updateExportFilename(value: String) {
        exportFilename = value
    }

    fun confirmExportFilename(): String? {
        val base = exportFilename.trim().ifEmpty { "learning-set" }
        val filename = base.replace(Regex("(?i)\\.cl$"), "") + ".cl"
        showExportFilenameDialog = false
        return filename
    }

    fun cancelExport() {
        showExportFilenameDialog = false
        exportJson = null
    }

    fun writeExport(uri: Uri, resolver: ContentResolver) {
        val json = exportJson ?: return
        runCatching {
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(json.toByteArray(Charsets.UTF_8))
            } ?: error("Unable to open the selected file")
        }.onSuccess {
            exportJson = null
            creationError = null
        }.onFailure {
            creationError = "The file could not be written. Please choose another location."
        }
    }

    fun importJson(json: String, invalidMessage: String? = null) {
        Log.i("CardLearningQr", "Parsing set payload bytes=${json.toByteArray(Charsets.UTF_8).size}")
        val result = runCatching {
            val root = JSONObject(json)
            val importedCards = root.getJSONArray("c").let { array ->
                buildList {
                    for (index in 0 until array.length()) {
                        val item = array.getJSONArray(index)
                        add(
                            CardDraft(
                                key = index.toLong(),
                                question = item.getString(0),
                                answer = item.getString(1),
                            ),
                        )
                    }
                }
            }
            val defaultLanguage = availableLanguages.firstOrNull {
                it.languageTag == Locale.getDefault().toLanguageTag()
            } ?: availableLanguages.first()
            fun languageFor(tag: String): LanguageOption = availableLanguages.firstOrNull {
                it.languageTag.equals(tag, ignoreCase = true)
            } ?: defaultLanguage
            setName = root.getString("n").trim()
            selectedQuestionLanguage = languageFor(root.getString("ql"))
            selectedAnswerLanguage = languageFor(root.getString("al"))
            toleranceText = root.getInt("t").coerceIn(0, 100).toString()
            ignoreCase = root.getBoolean("i")
            stripNonAlphanumeric = root.getBoolean("s")
            swapQuestionAndAnswer = root.getBoolean("x")
            learnMode = root.optBoolean("l", false)
            cardDrafts = importedCards.ifEmpty { listOf(CardDraft(0L)) }
            nextDraftKey = maxOf(1, importedCards.size).toLong()
            editingSetId = null
            creationError = null
            showExportFilenameDialog = false
            creationDirty = true
            showLeaveCreationConfirmation = false
            screen = AppScreen.CREATE_SET
        }
        result.onFailure { error ->
            Log.e("CardLearningQr", "Set payload parsing failed", error)
            creationError = invalidMessage ?: "Import failed: ${error.message ?: "invalid .cl file"}"
        }
    }

    fun toggleSortOrder() {
        sortAscending = !sortAscending
    }

    fun openSettings() {
        screen = AppScreen.SETTINGS
    }

    fun updateRepeatSetWhenNoMistakes(value: Boolean) {
        repeatSetWhenNoMistakes = value
    }

    fun updateRepeatMistakesCount(value: String) {
        if (!value.all(Char::isDigit)) return
        val count = value.toIntOrNull()
        if (count != null && count !in MIN_REPEAT_MISTAKES_COUNT..MAX_REPEAT_MISTAKES_COUNT) return
        repeatMistakesCountText = value
        if (count != null) repeatMistakesCount = count
    }

    fun closeSettings() {
        repeatMistakesCountText = repeatMistakesCount.toString()
        val settings = PracticeSettings(
            showCorrectResult = showCorrectResult,
            repeatSetWhenNoMistakes = repeatSetWhenNoMistakes,
            repeatMistakesCount = repeatMistakesCount,
            defaultQuestionLanguageTag = defaultQuestionLanguage.languageTag,
            defaultQuestionTtsEngine = defaultQuestionLanguage.enginePackage,
            defaultAnswerLanguageTag = defaultAnswerLanguage.languageTag,
            defaultAnswerTtsEngine = defaultAnswerLanguage.enginePackage,
        )
        screen = AppScreen.HOME
        viewModelScope.launch(Dispatchers.IO) { database.savePracticeSettings(settings) }
    }

    fun deleteEditingSet() {
        val setId = editingSetId ?: return
        val groupId = selectedGroup?.id ?: return
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            setOrderSaveJob?.join()
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    database.deleteSet(setId)
                    database.loadSets(groupId)
                }
            }
            result.onSuccess { loadedSets ->
                sets = loadedSets
                editingSetId = null
                creationDirty = false
                showLeaveCreationConfirmation = false
                screen = AppScreen.GROUP_SETS
            }.onFailure {
                creationError = "The set could not be deleted. Please try again."
            }
            isSaving = false
        }
    }

    fun startPractice(set: LearningSet) {
        if (set.cards.isEmpty()) return
        if (set.learnMode) pauseTimerActivity()
        transitionJob?.cancel()
        activeSet = set
        practiceCards = PracticeEngine.firstRound(set.cards)
        firstRoundLength = practiceCards.size
        practiceTotal = if (!set.learnMode && repeatSetWhenNoMistakes) firstRoundLength * 2 else firstRoundLength
        practiceIndex = 0
        practiceNumber = 1
        currentCard = practiceCards.first()
        wrongCardIds.clear()
        errorCount = 0
        rightAttempts = 0
        wrongAttempts = 0
        feedback = AnswerFeedback.NONE
        wrongDialogCard = null
        correctResultCard = null
        isRetrying = false
        answerSequence++
        showLeaveConfirmation = false
        screen = AppScreen.PRACTICE
    }

    fun submitAnswer(answer: String) {
        if (screen != AppScreen.PRACTICE) return
        val set = activeSet ?: return
        val card = currentCard ?: return
        if (feedback != AnswerFeedback.NONE || wrongDialogCard != null) return

        val expected = if (set.swapQuestionAndAnswer) card.question else card.answer
        val normalizedExpected = PracticeEngine.normalizeAnswer(
            expected,
            set.ignoreCase,
            set.stripNonAlphanumeric,
        )
        val normalizedActual = PracticeEngine.normalizeAnswer(
            answer = answer,
            ignoreCase = set.ignoreCase,
            stripNonAlphanumeric = set.stripNonAlphanumeric,
        )
        val distance = PracticeEngine.levenshteinDistance(normalizedExpected, normalizedActual)
        val maximumDistance = normalizedExpected.length * set.tolerancePercent / 100
        val correct = if (set.tolerancePercent == 0) {
            distance == 0
        } else {
            distance <= maximumDistance
        }
        if (!set.learnMode) {
            if (correct) rightAttempts++ else wrongAttempts++
        }
        if (!isRetrying) registerTimedAnswer(correct)
        else renewTimerActivityWindow()

        if (correct) {
            feedback = AnswerFeedback.CORRECT
            if (showCorrectResult && set.tolerancePercent > 0 && distance > 0) {
                correctResultCard = card
            } else {
                transitionJob = viewModelScope.launch {
                    delay(CORRECT_FLASH_MILLIS)
                    feedback = AnswerFeedback.NONE
                    advancePractice()
                }
            }
        } else {
            if (!isRetrying) {
                errorCount++
                wrongCardIds += card.id
                if (!repeatSetWhenNoMistakes && practiceIndex < firstRoundLength) {
                    practiceTotal = firstRoundLength * 2
                }
            }
            feedback = AnswerFeedback.WRONG
            wrongDialogCard = card
        }
    }

    fun advanceLearnMode() {
        if (activeSet?.learnMode != true || screen != AppScreen.PRACTICE || showLeaveConfirmation || showTimeUpDialog) return
        advancePractice()
    }

    fun onAnswerTextChanged(characterWasAdded: Boolean) {
        if (!characterWasAdded || !isPracticeClockActive || activeSet?.learnMode == true || screen != AppScreen.PRACTICE) return
        val now = SystemClock.elapsedRealtime()
        if (now < activeUntilElapsedMillis) return
        consumeActiveTimerTime(now)
        if (!isPracticeClockActive) return
        lastTimerTickElapsedMillis = now
        activeUntilElapsedMillis = now + ACTIVE_INPUT_TIMEOUT_SECONDS * 1000L
        ensureTimerJob()
    }

    fun acknowledgeWrongAnswer() {
        if (wrongDialogCard == null) return
        wrongDialogCard = null
        feedback = AnswerFeedback.NONE
        isRetrying = true
        answerSequence++
    }

    fun acknowledgeCorrectResult() {
        if (correctResultCard == null) return
        correctResultCard = null
        feedback = AnswerFeedback.NONE
        advancePractice()
    }

    fun requestLeaveFromRetry() {
        if (isRetrying) showLeaveConfirmation = true
    }

    fun requestBack() {
        when (screen) {
            AppScreen.HOME -> Unit
            AppScreen.HISTORY -> screen = AppScreen.HOME
            AppScreen.CREATE_GROUP -> cancelCreateGroup()
            AppScreen.GROUP_SETTINGS -> cancelGroupEdit()
            AppScreen.GROUP_SETS -> leaveGroup()
            AppScreen.SETTINGS -> closeSettings()
            AppScreen.CREATE_SET -> {
                if (creationDirty) {
                    showLeaveCreationConfirmation = true
                } else {
                    editingSetId = null
                    screen = AppScreen.GROUP_SETS
                }
            }
            AppScreen.RESULTS -> screen = AppScreen.GROUP_SETS
            AppScreen.PRACTICE -> showLeaveConfirmation = true
        }
    }

    fun continuePractice() {
        showLeaveConfirmation = false
    }

    fun continueEditingCreation() {
        showLeaveCreationConfirmation = false
    }

    fun confirmLeaveCreation() {
        showLeaveCreationConfirmation = false
        editingSetId = null
        creationDirty = false
        exportJson = null
        showExportFilenameDialog = false
        screen = AppScreen.GROUP_SETS
    }

    fun confirmLeavePractice() {
        transitionJob?.cancel()
        showLeaveConfirmation = false
        wrongDialogCard = null
        correctResultCard = null
        feedback = AnswerFeedback.NONE
        pauseTimerActivity()
        screen = AppScreen.GROUP_SETS
    }

    fun finishResults() {
        screen = AppScreen.GROUP_SETS
    }

    fun openSetHistory() {
        screen = AppScreen.HISTORY
        setHistory = null
        setHistoryError = false
        viewModelScope.launch {
            setCompletionJob?.join()
            try {
                setHistory = withContext(Dispatchers.IO) { database.loadSetHistory() }
            } catch (error: android.database.SQLException) {
                Log.e("CardLearningHistory", "Could not load set history", error)
                setHistoryError = true
            }
        }
    }

    private fun advancePractice() {
        if (screen != AppScreen.PRACTICE) return
        practiceIndex++
        if (activeSet?.learnMode != true && practiceIndex == firstRoundLength &&
            (wrongCardIds.isNotEmpty() || repeatSetWhenNoMistakes)
        ) {
            practiceCards = practiceCards + PracticeEngine.reviewRound(
                cards = activeSet?.cards.orEmpty(),
                wrongCardIds = wrongCardIds,
                previousCardId = practiceCards.lastOrNull()?.id,
                repeat = repeatMistakesCount,
            )
            practiceTotal = practiceCards.size
        }
        if (practiceIndex >= practiceCards.size) {
            currentCard = null
            pauseTimerActivity()
            if (activeSet?.learnMode == true) {
                screen = AppScreen.RESULTS
                return
            }
            val completedSet = activeSet ?: return
            val setId = completedSet.id
            val finalErrorCount = errorCount
            sets = sets.map {
                if (it.id == setId) it.copy(lastErrorCount = finalErrorCount) else it
            }
            val finishedAt = System.currentTimeMillis()
            val right = rightAttempts
            val wrong = wrongAttempts
            val previous = setCompletionJob
            setCompletionJob = viewModelScope.launch(Dispatchers.IO) {
                previous?.join()
                try {
                    database.saveSetCompletion(setId, completedSet.name, finishedAt, right, wrong, finalErrorCount)
                } catch (error: android.database.SQLException) {
                    Log.e("CardLearningHistory", "Could not record completed set", error)
                }
            }
            screen = AppScreen.RESULTS
            return
        }
        isRetrying = false
        practiceNumber = practiceIndex + 1
        currentCard = practiceCards[practiceIndex]
        answerSequence++
    }

    fun configureTimer(minutes: Int) {
        require(minutes in 1..1440)
        finishActiveClock()
        timerMinutes = minutes
        remainingTimerMillis = minutes * 60_000L
        updateDisplayedTimerSeconds()
        activeUntilElapsedMillis = 0L
        lastTimerTickElapsedMillis = SystemClock.elapsedRealtime()
        timerIsArmed = true
        stopwatchIsArmed = false
        showTimeUpDialog = false
        timedAnswerCount = 0
        timedCorrectAnswers = 0
        saveClockProgress()
    }

    fun configureStopwatch() {
        finishActiveClock()
        elapsedStopwatchMillis = 0
        updateDisplayedStopwatchSeconds()
        stopwatchIsArmed = true
        timerIsArmed = false
        activeUntilElapsedMillis = 0L
        lastTimerTickElapsedMillis = SystemClock.elapsedRealtime()
        timedAnswerCount = 0
        timedCorrectAnswers = 0
        showTimeUpDialog = false
        saveClockProgress()
    }

    fun stopStopwatch() { if (stopwatchIsArmed) finishActiveClock() }

    fun loadTimerHistory() {
        isTimerHistoryLoading = true
        viewModelScope.launch {
            historySaveJob?.join()
            timerHistory = withContext(Dispatchers.IO) { database.loadTimerHistory() }
            isTimerHistoryLoading = false
        }
    }

    fun acknowledgeTimeUp() {
        showTimeUpDialog = false
    }

    fun pauseTimerForBackground() {
        pauseTimerActivity()
    }

    private fun registerTimedAnswer(correct: Boolean) {
        if (!isPracticeClockActive || activeSet?.learnMode == true) return
        timedAnswerCount++
        if (correct) timedCorrectAnswers++
        renewTimerActivityWindow()
    }

    private fun renewTimerActivityWindow() {
        if (!isPracticeClockActive || activeSet?.learnMode == true || screen != AppScreen.PRACTICE) return
        val now = SystemClock.elapsedRealtime()
        consumeActiveTimerTime(now)
        if (!isPracticeClockActive) return
        lastTimerTickElapsedMillis = now
        activeUntilElapsedMillis = now + ACTIVE_INPUT_TIMEOUT_SECONDS * 1000L
        ensureTimerJob()
    }

    private fun ensureTimerJob() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (isPracticeClockActive) {
                delay(TIMER_TICK_MILLIS)
                val now = SystemClock.elapsedRealtime()
                consumeActiveTimerTime(now)
                if (!isPracticeClockActive || now >= activeUntilElapsedMillis) break
            }
        }
    }

    private fun consumeActiveTimerTime(now: Long) {
        if (activeUntilElapsedMillis <= lastTimerTickElapsedMillis) return
        val elapsed = activeClockElapsed(now, lastTimerTickElapsedMillis, activeUntilElapsedMillis, activeSet?.learnMode == true)
        lastTimerTickElapsedMillis = now
        if (timerIsArmed) {
            remainingTimerMillis = (remainingTimerMillis - elapsed).coerceAtLeast(0L)
            updateDisplayedTimerSeconds()
        } else if (stopwatchIsArmed) {
            elapsedStopwatchMillis += elapsed
            updateDisplayedStopwatchSeconds()
        }
        if (timerIsArmed && remainingTimerMillis == 0L) {
            timerIsArmed = false
            activeUntilElapsedMillis = 0L
            showTimeUpDialog = true
            saveClockProgress()
            saveClockHistory(timerMinutes * 60_000L)
        } else if (isPracticeClockActive && now - lastClockSaveMillis >= 10_000L) {
            saveClockProgress()
            lastClockSaveMillis = now
        }
    }

    private fun pauseTimerActivity() {
        if (!isPracticeClockActive) return
        consumeActiveTimerTime(SystemClock.elapsedRealtime())
        activeUntilElapsedMillis = 0L
        timerJob?.cancel()
        timerJob = null
        saveClockProgress()
    }

    private fun finishActiveClock() {
        if (!isPracticeClockActive) return
        consumeActiveTimerTime(SystemClock.elapsedRealtime())
        if (!isPracticeClockActive) return
        val elapsed = if (timerIsArmed) timerMinutes * 60_000L - remainingTimerMillis else elapsedStopwatchMillis
        timerIsArmed = false
        stopwatchIsArmed = false
        activeUntilElapsedMillis = 0
        timerJob?.cancel()
        timerJob = null
        saveClockProgress()
        if (elapsed > 1_000L) saveClockHistory(elapsed)
    }

    private fun saveClockProgress() {
        val state = ClockProgress(timerMinutes, remainingTimerMillis, elapsedStopwatchMillis,
            if (timerIsArmed) 1 else if (stopwatchIsArmed) 2 else 0, timedAnswerCount, timedCorrectAnswers)
        val previous = clockSaveJob
        clockSaveJob = viewModelScope.launch(Dispatchers.IO) { previous?.join(); database.saveClockProgress(state) }
    }

    private fun saveClockHistory(elapsed: Long) {
        val finished = System.currentTimeMillis()
        val correct = timedCorrectAnswers
        val count = timedAnswerCount
        val previous = historySaveJob
        historySaveJob = viewModelScope.launch(Dispatchers.IO) {
            previous?.join()
            database.saveTimerCompletion(finished, (elapsed / 60_000L).toInt(), correct, count, elapsed)
        }
    }

    private fun updateDisplayedTimerSeconds() {
        remainingTimerSeconds = ((remainingTimerMillis + 999L) / 1000L).toInt()
    }
    private fun updateDisplayedStopwatchSeconds() { elapsedStopwatchSeconds = (elapsedStopwatchMillis / 1000L).toInt() }

    override fun onCleared() {
        transitionJob?.cancel()
        timerJob?.cancel()
        database.close()
        super.onCleared()
    }

    private fun findOrAddLanguage(enginePackage: String, languageTag: String): LanguageOption {
        return availableLanguages.firstOrNull {
            it.enginePackage == enginePackage && it.languageTag == languageTag
        } ?: LanguageOption(
            enginePackage = enginePackage,
            languageTag = languageTag,
            label = Locale.forLanguageTag(languageTag).displayName,
        ).also { savedOption -> availableLanguages = availableLanguages + savedOption }
    }

    private fun languageFromSettings(tag: String, engine: String): LanguageOption {
        return availableLanguages.firstOrNull {
            it.languageTag.equals(tag, ignoreCase = true) && it.enginePackage == engine
        } ?: availableLanguages.firstOrNull {
            it.languageTag.equals(tag, ignoreCase = true)
        } ?: availableLanguages.first()
    }

    private fun markCreationDirty() {
        if (screen == AppScreen.CREATE_SET) creationDirty = true
    }

    private fun setToJson(set: LearningSet): String = JSONObject().apply {
        // Compact keys and tuple cards keep QR payloads small. Engines, scores and trophies
        // are deliberately absent: they are device-specific or derived state.
        put("n", set.name)
        put("ql", set.questionLanguageTag)
        put("al", set.answerLanguageTag)
        put("t", set.tolerancePercent)
        put("i", set.ignoreCase)
        put("s", set.stripNonAlphanumeric)
        put("x", set.swapQuestionAndAnswer)
        put("l", set.learnMode)
        put("c", JSONArray().apply {
            set.cards.forEach { card ->
                put(JSONArray().put(card.question).put(card.answer))
            }
        })
    }.toString()

    private fun safeExportFilename(name: String): String {
        val clean = name.trim().replace(Regex("[^a-zA-Z0-9 _-]"), "_")
            .trim().ifEmpty { "learning-set" }
        return if (clean.lowercase().endsWith(".cl")) clean else "$clean.cl"
    }

    private companion object {
        const val ACTIVE_INPUT_TIMEOUT_SECONDS = 30
        const val TIMER_TICK_MILLIS = 250L
        const val CORRECT_FLASH_MILLIS = 600L

        fun defaultDrafts(): List<CardDraft> = listOf(CardDraft(key = 0L))
    }
}
