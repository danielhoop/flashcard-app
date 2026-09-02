package com.danielhoop.cardlearning

import android.app.Application
import android.os.SystemClock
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
import java.util.Locale

class AppViewModel(application: Application) : AndroidViewModel(application) {
    private val database = LearningDatabase(application)

    var screen by mutableStateOf(AppScreen.HOME)
        private set
    var sets by mutableStateOf<List<LearningSet>>(emptyList())
        private set
    var sortAscending by mutableStateOf(true)
        private set
    var isLoading by mutableStateOf(true)
        private set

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
    var cardDrafts by mutableStateOf(defaultDrafts())
        private set
    var creationError by mutableStateOf<String?>(null)
        private set
    var isSaving by mutableStateOf(false)
        private set
    var editingSetId by mutableStateOf<Long?>(null)
        private set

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
    var answerSequence by mutableIntStateOf(0)
        private set
    var isRetrying by mutableStateOf(false)
        private set
    var showLeaveConfirmation by mutableStateOf(false)
        private set

    var timerMinutes by mutableIntStateOf(30)
        private set
    var timerIsArmed by mutableStateOf(false)
        private set
    var remainingTimerSeconds by mutableIntStateOf(30 * 60)
        private set
    var showTimeUpDialog by mutableStateOf(false)
        private set
    var timerHistory by mutableStateOf<List<TimerHistoryEntry>>(emptyList())
        private set
    var isTimerHistoryLoading by mutableStateOf(false)
        private set

    private var nextDraftKey = 10L
    private var practiceCards = emptyList<LearningCard>()
    private var practiceIndex = 0
    private var firstRoundLength = 0
    private val wrongCardIds = mutableSetOf<Long>()
    private var transitionJob: Job? = null

    private var timerJob: Job? = null
    private var remainingTimerMillis = 30L * 60L * 1000L
    private var activeUntilElapsedMillis = 0L
    private var lastTimerTickElapsedMillis = 0L
    private var timedAnswerCount = 0
    private var timedCorrectAnswers = 0

    init {
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                val savedMinutes = database.loadTimerMinutes()
                database.loadSets() to savedMinutes
            }
            sets = loaded.first
            loaded.second?.let { minutes ->
                timerMinutes = minutes
                remainingTimerMillis = minutes * 60_000L
                updateDisplayedTimerSeconds()
            }
            isLoading = false
        }
    }

    val sortedSets: List<LearningSet>
        get() = if (sortAscending) {
            sets.sortedBy { it.name.lowercase() }
        } else {
            sets.sortedByDescending { it.name.lowercase() }
        }

    fun updateLanguages(languages: List<LanguageOption>) {
        if (languages.isEmpty()) return
        val previousQuestion = selectedQuestionLanguage
        val previousAnswer = selectedAnswerLanguage
        val matchingQuestion = languages.firstOrNull {
            it.enginePackage == previousQuestion.enginePackage &&
                it.languageTag == previousQuestion.languageTag
        }
        val matchingAnswer = languages.firstOrNull {
            it.enginePackage == previousAnswer.enginePackage &&
                it.languageTag == previousAnswer.languageTag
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
    }

    fun openCreateSet() {
        editingSetId = null
        setName = ""
        val defaultLanguage = availableLanguages.firstOrNull {
            it.languageTag == Locale.getDefault().toLanguageTag()
        } ?: availableLanguages.first()
        selectedQuestionLanguage = defaultLanguage
        selectedAnswerLanguage = defaultLanguage
        toleranceText = "0"
        ignoreCase = false
        stripNonAlphanumeric = true
        swapQuestionAndAnswer = false
        nextDraftKey = 1L
        cardDrafts = defaultDrafts()
        creationError = null
        screen = AppScreen.CREATE_SET
    }

    fun openEditSet(set: LearningSet) {
        editingSetId = set.id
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
        creationError = null
    }

    fun chooseQuestionLanguage(value: LanguageOption) {
        selectedQuestionLanguage = value
    }

    fun chooseAnswerLanguage(value: LanguageOption) {
        selectedAnswerLanguage = value
    }

    fun updateTolerance(value: String) {
        if (value.all(Char::isDigit)) toleranceText = value
        creationError = null
    }

    fun updateIgnoreCase(value: Boolean) {
        ignoreCase = value
    }

    fun updateStripNonAlphanumeric(value: Boolean) {
        stripNonAlphanumeric = value
    }

    fun updateSwapQuestionAndAnswer(value: Boolean) {
        swapQuestionAndAnswer = value
    }

    fun updateQuestion(key: Long, value: String) {
        cardDrafts = cardDrafts.map { if (it.key == key) it.copy(question = value) else it }
        creationError = null
    }

    fun updateAnswer(key: Long, value: String) {
        cardDrafts = cardDrafts.map { if (it.key == key) it.copy(answer = value) else it }
        creationError = null
    }

    fun addCard(): Long {
        val key = nextDraftKey++
        cardDrafts = cardDrafts + CardDraft(key = key)
        return key
    }

    fun removeCardDraft(key: Long) {
        cardDrafts = cardDrafts.filterNot { it.key == key }
        creationError = null
    }

    fun saveSet() {
        if (isSaving) return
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
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    database.saveSet(
                        setId = editingSetId,
                        name = trimmedName,
                        questionLanguage = selectedQuestionLanguage,
                        answerLanguage = selectedAnswerLanguage,
                        tolerancePercent = tolerance,
                        ignoreCase = ignoreCase,
                        stripNonAlphanumeric = stripNonAlphanumeric,
                        swapQuestionAndAnswer = swapQuestionAndAnswer,
                        cards = nonEmptyCards,
                    )
                    database.loadSets()
                }
            }
            result.onSuccess { loadedSets ->
                sets = loadedSets
                editingSetId = null
                screen = AppScreen.HOME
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

    fun toggleSortOrder() {
        sortAscending = !sortAscending
    }

    fun deleteEditingSet() {
        val setId = editingSetId ?: return
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    database.deleteSet(setId)
                    database.loadSets()
                }
            }
            result.onSuccess { loadedSets ->
                sets = loadedSets
                editingSetId = null
                screen = AppScreen.HOME
            }.onFailure {
                creationError = "The set could not be deleted. Please try again."
            }
            isSaving = false
        }
    }

    fun startPractice(set: LearningSet) {
        if (set.cards.isEmpty()) return
        transitionJob?.cancel()
        activeSet = set
        practiceCards = PracticeEngine.firstRound(set.cards)
        firstRoundLength = practiceCards.size
        practiceTotal = firstRoundLength * 2
        practiceIndex = 0
        practiceNumber = 1
        currentCard = practiceCards.first()
        wrongCardIds.clear()
        errorCount = 0
        feedback = AnswerFeedback.NONE
        wrongDialogCard = null
        isRetrying = false
        answerSequence++
        showLeaveConfirmation = false
        screen = AppScreen.PRACTICE
    }

    fun submitAnswer(answer: String) {
        val set = activeSet ?: return
        val card = currentCard ?: return
        if (feedback != AnswerFeedback.NONE || wrongDialogCard != null) return

        val correct = PracticeEngine.isCorrect(
            expected = if (set.swapQuestionAndAnswer) card.question else card.answer,
            actual = answer,
            ignoreCase = set.ignoreCase,
            stripNonAlphanumeric = set.stripNonAlphanumeric,
            tolerancePercent = set.tolerancePercent,
        )
        if (!isRetrying) registerTimedAnswer(correct)
        else renewTimerActivityWindow()

        if (correct) {
            feedback = AnswerFeedback.CORRECT
            transitionJob = viewModelScope.launch {
                delay(CORRECT_FLASH_MILLIS)
                feedback = AnswerFeedback.NONE
                advancePractice()
            }
        } else {
            if (!isRetrying) {
                errorCount++
                wrongCardIds += card.id
            }
            feedback = AnswerFeedback.WRONG
            wrongDialogCard = card
        }
    }

    fun onAnswerTextChanged(characterWasAdded: Boolean) {
        if (characterWasAdded) renewTimerActivityWindow()
    }

    fun acknowledgeWrongAnswer() {
        if (wrongDialogCard == null) return
        wrongDialogCard = null
        feedback = AnswerFeedback.NONE
        isRetrying = true
        answerSequence++
    }

    fun requestBack() {
        when (screen) {
            AppScreen.HOME -> Unit
            AppScreen.CREATE_SET -> {
                editingSetId = null
                screen = AppScreen.HOME
            }
            AppScreen.RESULTS -> screen = AppScreen.HOME
            AppScreen.PRACTICE -> showLeaveConfirmation = true
        }
    }

    fun continuePractice() {
        showLeaveConfirmation = false
    }

    fun confirmLeavePractice() {
        transitionJob?.cancel()
        showLeaveConfirmation = false
        wrongDialogCard = null
        feedback = AnswerFeedback.NONE
        pauseTimerActivity()
        screen = AppScreen.HOME
    }

    fun finishResults() {
        screen = AppScreen.HOME
    }

    private fun advancePractice() {
        practiceIndex++
        if (practiceIndex == firstRoundLength) {
            practiceCards = practiceCards + PracticeEngine.reviewRound(
                cards = activeSet?.cards.orEmpty(),
                wrongCardIds = wrongCardIds,
                previousCardId = practiceCards.lastOrNull()?.id,
            )
            practiceTotal = practiceCards.size
        }
        if (practiceIndex >= practiceCards.size) {
            currentCard = null
            pauseTimerActivity()
            val setId = activeSet?.id ?: return
            val finalErrorCount = errorCount
            sets = sets.map {
                if (it.id == setId) it.copy(lastErrorCount = finalErrorCount) else it
            }
            viewModelScope.launch(Dispatchers.IO) {
                database.saveLastErrorCount(setId, finalErrorCount)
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
        timerJob?.cancel()
        timerMinutes = minutes
        remainingTimerMillis = minutes * 60_000L
        updateDisplayedTimerSeconds()
        activeUntilElapsedMillis = 0L
        lastTimerTickElapsedMillis = SystemClock.elapsedRealtime()
        timerIsArmed = true
        showTimeUpDialog = false
        timedAnswerCount = 0
        timedCorrectAnswers = 0
        viewModelScope.launch(Dispatchers.IO) { database.saveTimerMinutes(minutes) }
    }

    fun loadTimerHistory() {
        isTimerHistoryLoading = true
        viewModelScope.launch {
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
        if (!timerIsArmed) return
        timedAnswerCount++
        if (correct) timedCorrectAnswers++
        renewTimerActivityWindow()
    }

    private fun renewTimerActivityWindow() {
        if (!timerIsArmed || remainingTimerMillis <= 0L) return
        val now = SystemClock.elapsedRealtime()
        consumeActiveTimerTime(now)
        if (!timerIsArmed) return
        lastTimerTickElapsedMillis = now
        activeUntilElapsedMillis = now + ACTIVE_INPUT_TIMEOUT_SECONDS * 1000L
        ensureTimerJob()
    }

    private fun ensureTimerJob() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (timerIsArmed) {
                delay(TIMER_TICK_MILLIS)
                val now = SystemClock.elapsedRealtime()
                consumeActiveTimerTime(now)
                if (!timerIsArmed || now >= activeUntilElapsedMillis) break
            }
        }
    }

    private fun consumeActiveTimerTime(now: Long) {
        if (activeUntilElapsedMillis <= lastTimerTickElapsedMillis) return
        val countedUntil = minOf(now, activeUntilElapsedMillis)
        val elapsed = (countedUntil - lastTimerTickElapsedMillis).coerceAtLeast(0L)
        remainingTimerMillis = (remainingTimerMillis - elapsed).coerceAtLeast(0L)
        lastTimerTickElapsedMillis = now
        updateDisplayedTimerSeconds()
        if (remainingTimerMillis == 0L) {
            timerIsArmed = false
            activeUntilElapsedMillis = 0L
            showTimeUpDialog = true
            val historyEntry = TimerHistoryEntry(
                id = -System.currentTimeMillis(),
                finishedAtMillis = System.currentTimeMillis(),
                durationMinutes = timerMinutes,
                correctAnswers = timedCorrectAnswers,
                answerCount = timedAnswerCount,
            )
            timerHistory = listOf(historyEntry) + timerHistory
            viewModelScope.launch(Dispatchers.IO) {
                database.saveTimerCompletion(
                    finishedAtMillis = historyEntry.finishedAtMillis,
                    durationMinutes = timerMinutes,
                    correctAnswers = timedCorrectAnswers,
                    answerCount = timedAnswerCount,
                )
            }
        }
    }

    private fun pauseTimerActivity() {
        if (!timerIsArmed) return
        consumeActiveTimerTime(SystemClock.elapsedRealtime())
        activeUntilElapsedMillis = 0L
        timerJob?.cancel()
        timerJob = null
    }

    private fun updateDisplayedTimerSeconds() {
        remainingTimerSeconds = ((remainingTimerMillis + 999L) / 1000L).toInt()
    }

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

    private companion object {
        const val ACTIVE_INPUT_TIMEOUT_SECONDS = 30
        const val TIMER_TICK_MILLIS = 250L
        const val CORRECT_FLASH_MILLIS = 600L

        fun defaultDrafts(): List<CardDraft> = listOf(CardDraft(key = 0L))
    }
}
