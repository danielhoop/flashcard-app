package com.danielhoop.cardlearning

data class LearningCard(
    val id: Long,
    val question: String,
    val answer: String,
)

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
    val showCorrectResult: Boolean,
    val cards: List<LearningCard>,
    val lastErrorCount: Int?,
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
)

enum class AppScreen { HOME, CREATE_SET, PRACTICE, RESULTS }

enum class AnswerFeedback { NONE, CORRECT, WRONG }
