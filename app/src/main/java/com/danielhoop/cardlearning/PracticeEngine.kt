package com.danielhoop.cardlearning

import kotlin.math.min
import kotlin.random.Random

const val DEFAULT_REPEAT_MISTAKES_COUNT = 3
const val MIN_REPEAT_MISTAKES_COUNT = 0
const val MAX_REPEAT_MISTAKES_COUNT = 5

/** Pure practice logic, kept independent of Android so it can be unit tested. */
object PracticeEngine {
    private val unwantedCharacters = Regex("""[^a-zA-Z0-9 '\s]""")

    fun normalizeAnswer(
        answer: String,
        ignoreCase: Boolean,
        stripNonAlphanumeric: Boolean,
    ): String {
        val trimmed = answer.trim()
        val caseAdjusted = if (ignoreCase) trimmed.lowercase() else trimmed
        return if (stripNonAlphanumeric) {
            caseAdjusted.replace(unwantedCharacters, "").trim()
        } else {
            caseAdjusted
        }
    }

    fun isCorrect(
        expected: String,
        actual: String,
        ignoreCase: Boolean,
        stripNonAlphanumeric: Boolean,
        tolerancePercent: Int,
    ): Boolean {
        require(tolerancePercent in 0..100)
        val normalizedExpected = normalizeAnswer(expected, ignoreCase, stripNonAlphanumeric)
        val normalizedActual = normalizeAnswer(actual, ignoreCase, stripNonAlphanumeric)
        if (tolerancePercent == 0) return normalizedExpected == normalizedActual
        val maximumDistance = normalizedExpected.length * tolerancePercent / 100
        return levenshteinDistance(normalizedExpected, normalizedActual) <= maximumDistance
    }

    fun levenshteinDistance(first: String, second: String): Int {
        if (first == second) return 0
        if (first.isEmpty()) return second.length
        if (second.isEmpty()) return first.length

        var previous = IntArray(second.length + 1) { it }
        var current = IntArray(second.length + 1)
        first.forEachIndexed { firstIndex, firstCharacter ->
            current[0] = firstIndex + 1
            second.forEachIndexed { secondIndex, secondCharacter ->
                val insertion = current[secondIndex] + 1
                val deletion = previous[secondIndex + 1] + 1
                val substitution = previous[secondIndex] +
                    if (firstCharacter == secondCharacter) 0 else 1
                current[secondIndex + 1] = minOf(insertion, deletion, substitution)
            }
            val swap = previous
            previous = current
            current = swap
        }
        return previous[second.length]
    }

    fun firstRound(cards: List<LearningCard>, random: Random = Random.Default): List<LearningCard> =
        cards.shuffled(random)

    /**
     * Builds a same-sized review round. Wrong cards are repeated the requested number of times where the
     * set size permits it, displacing randomly chosen cards that were answered correctly.
     */
    fun reviewRound(
        cards: List<LearningCard>,
        wrongCardIds: Set<Long>,
        previousCardId: Long? = null,
        random: Random = Random.Default,
        repeat: Int = DEFAULT_REPEAT_MISTAKES_COUNT,
    ): List<LearningCard> {
        require(repeat in MIN_REPEAT_MISTAKES_COUNT..MAX_REPEAT_MISTAKES_COUNT)
        if (cards.isEmpty()) return emptyList()
        if (cards.size == 1) return cards

        val safeRepeat = min(repeat, (cards.size + 1) / 2)
        if (safeRepeat == 0) {
            return arrangeWithoutAdjacentDuplicates(
                cards = cards.shuffled(random),
                previousCardId = previousCardId,
                fallback = cards,
                random = random,
            )
        }
        val maximumImportantCards = cards.size / safeRepeat
        val important = cards
            .filter { it.id in wrongCardIds }
            .shuffled(random)
            .take(maximumImportantCards)
        val repeatedImportant = important.flatMap { card -> List(safeRepeat) { card } }
        val remainingCount = cards.size - repeatedImportant.size
        val otherPool = cards.filterNot { candidate -> important.any { it.id == candidate.id } }
            .ifEmpty { cards }
        val otherCards = buildList {
            while (size < remainingCount) {
                otherPool.shuffled(random).forEach { card ->
                    if (size < remainingCount) add(card)
                }
            }
        }
        return arrangeWithoutAdjacentDuplicates(
            cards = repeatedImportant + otherCards,
            previousCardId = previousCardId,
            fallback = cards,
            random = random,
        )
    }

    private fun arrangeWithoutAdjacentDuplicates(
        cards: List<LearningCard>,
        previousCardId: Long?,
        fallback: List<LearningCard>,
        random: Random,
    ): List<LearningCard> {
        val firstCandidates = cards.distinctBy { it.id }
            .filter { it.id != previousCardId }
            .shuffled(random)
        firstCandidates.forEach { first ->
            tryArrange(cards, first, random)?.let { return it }
        }

        val allowed = fallback.distinctBy { it.id }
        if (allowed.size == 1) return List(cards.size) { allowed.first() }
        val first = allowed.filter { it.id != previousCardId }.random(random)
        val cycle = listOf(first) + allowed.filter { it.id != first.id }.shuffled(random)
        return List(cards.size) { index -> cycle[index % cycle.size] }
    }

    private fun tryArrange(
        cards: List<LearningCard>,
        first: LearningCard,
        random: Random,
    ): List<LearningCard>? {
        val byId = cards.associateBy { it.id }
        val remaining = cards.groupingBy { it.id }.eachCount().toMutableMap()
        val result = mutableListOf<LearningCard>()

        fun append(id: Long) {
            result += byId.getValue(id)
            val count = remaining.getValue(id) - 1
            if (count == 0) remaining.remove(id) else remaining[id] = count
        }

        append(first.id)
        while (remaining.isNotEmpty()) {
            val candidates = remaining.filterKeys { it != result.last().id }
            if (candidates.isEmpty()) return null
            val largestCount = candidates.maxOf { it.value }
            append(candidates.filterValues { it == largestCount }.keys.random(random))
        }
        return result
    }
}
