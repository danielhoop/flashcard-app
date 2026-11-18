package com.danielhoop.cardlearning

data class LearningCard(
    val id: Long,
    val question: String,
    val answer: String,
)

data class LearningGroup(
    val id: Long,
    val name: String,
    val ocrRules: List<OcrRemovalRule> = emptyList(),
    val setSortMode: Int = 0,
)

data class OcrRemovalRule(val text: String = "", val regex: Boolean = false, val matchCase: Boolean = false)

data class LearningSet(
    val id: Long,
    val name: String,
    val questionLanguageTag: String,
    val questionTtsEngine: String,
    val answerLanguageTag: String,
    val answerTtsEngine: String,
    val tolerancePercent: Int,
    val ignoreCase: Boolean,
    val stripNonAlphanumeric: Boolean,
    val swapQuestionAndAnswer: Boolean,
    val cards: List<LearningCard>,
    val lastErrorCount: Int?,
    val learnMode: Boolean = false,
    val manualPosition: Int = 0,
)

data class LanguageOption(
    val enginePackage: String,
    val languageTag: String,
    val label: String,
)

data class CardDraft(
    val key: Long,
    val question: String = "",
    val answer: String = "",
)

data class TimerHistoryEntry(
    val id: Long,
    val finishedAtMillis: Long,
    val durationMinutes: Int,
    val correctAnswers: Int,
    val answerCount: Int,
    val elapsedMillis: Long = durationMinutes * 60_000L,
)

data class ClockProgress(val minutes: Int, val remainingMillis: Long, val elapsedMillis: Long, val mode: Int, val answerCount: Int, val correctAnswers: Int)

internal fun activeClockElapsed(now: Long, lastTick: Long, activeUntil: Long, learnMode: Boolean): Long =
    if (learnMode || activeUntil <= lastTick) 0L else (minOf(now, activeUntil) - lastTick).coerceAtLeast(0L)

data class PracticeSettings(
    val showCorrectResult: Boolean,
    val repeatSetWhenNoMistakes: Boolean,
    val repeatMistakesCount: Int,
    val defaultQuestionLanguageTag: String,
    val defaultQuestionTtsEngine: String,
    val defaultAnswerLanguageTag: String,
    val defaultAnswerTtsEngine: String,
)

data class SetHistoryEntry(
    val id: Long,
    val finishedAtMillis: Long,
    val setName: String,
    val rightAttempts: Int,
    val wrongAttempts: Int,
)

enum class AppScreen {
    HOME, CREATE_GROUP, GROUP_SETTINGS, GROUP_SETS, CREATE_SET, SETTINGS, PRACTICE, RESULTS, HISTORY,
}

enum class AnswerFeedback { NONE, CORRECT, WRONG }
