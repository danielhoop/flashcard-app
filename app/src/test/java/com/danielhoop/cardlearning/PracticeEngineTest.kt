package com.danielhoop.cardlearning

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PracticeEngineTest {
    private val cards = (1L..10L).map { id ->
        LearningCard(id, "Question $id", "Answer $id")
    }

    @Test
    fun normalizationKeepsOnlyRequestedCharacters() {
        assertEquals(
            "hello 42's",
            PracticeEngine.normalizeAnswer("  HELLO, 42's! ", true, true),
        )
        assertEquals("HELLO42", PracticeEngine.normalizeAnswer("HELLO-42", false, true))
        assertEquals("hello", PracticeEngine.normalizeAnswer("(! hello !)", true, true))
        assertEquals("hello!", PracticeEngine.normalizeAnswer(" Hello! ", true, false))
    }

    @Test
    fun zeroToleranceRequiresExactNormalizedAnswer() {
        assertTrue(PracticeEngine.isCorrect("Hello!", "hello", true, true, 0))
        assertFalse(PracticeEngine.isCorrect("Hello!", "hello", true, false, 0))
        assertFalse(PracticeEngine.isCorrect("Hello", "Hella", false, true, 0))
    }

    @Test
    fun toleranceUsesIntegerPercentageOfOriginalNormalizedLength() {
        assertTrue(PracticeEngine.isCorrect("abcdefghij", "abcdefghiX", false, true, 10))
        assertFalse(PracticeEngine.isCorrect("abcdefghij", "abcdefghXX", false, true, 10))
    }

    @Test
    fun levenshteinDistanceHandlesInsertDeleteAndReplace() {
        assertEquals(3, PracticeEngine.levenshteinDistance("kitten", "sitting"))
    }

    @Test
    fun firstRoundContainsEachCardExactlyOnce() {
        val round = PracticeEngine.firstRound(cards, Random(1))
        assertEquals(10, round.size)
        assertEquals(cards.map { it.id }.toSet(), round.map { it.id }.toSet())
    }

    @Test
    fun reviewRoundRepeatsWrongCardsThreeTimesAndKeepsOriginalLength() {
        val round = PracticeEngine.reviewRound(cards, setOf(3L, 7L), random = Random(2))
        assertEquals(cards.size, round.size)
        assertEquals(DEFAULT_REPEAT_MISTAKES_COUNT, round.count { it.id == 3L })
        assertEquals(DEFAULT_REPEAT_MISTAKES_COUNT, round.count { it.id == 7L })
        assertTrue(round.zipWithNext().all { (first, second) -> first.id != second.id })
    }

    @Test
    fun reviewRoundDoesNotRepeatBoundaryCard() {
        repeat(30) { seed ->
            val round = PracticeEngine.reviewRound(
                cards,
                setOf(3L, 7L),
                previousCardId = 3L,
                random = Random(seed),
            )
            assertTrue(round.first().id != 3L)
        }
    }

    @Test
    fun reviewRoundUsesConfiguredRepeatCount() {
        val round = PracticeEngine.reviewRound(
            cards = cards,
            wrongCardIds = setOf(3L, 7L),
            repeat = 2,
            random = Random(3),
        )

        assertEquals(2, round.count { it.id == 3L })
        assertEquals(2, round.count { it.id == 7L })
    }

    @Test
    fun reviewRoundWithZeroRepeatsKeepsOneOfEachCard() {
        val round = PracticeEngine.reviewRound(
            cards = cards,
            wrongCardIds = setOf(3L, 7L),
            repeat = 0,
            random = Random(4),
        )

        assertEquals(cards.map { it.id }.toSet(), round.map { it.id }.toSet())
    }
}
