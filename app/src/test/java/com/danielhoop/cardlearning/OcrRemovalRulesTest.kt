package com.danielhoop.cardlearning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OcrRemovalRulesTest {
    @Test fun rulesApplyTheirOwnRegexAndCaseOptions() {
        val group = LearningGroup(1, "Words", listOf(
            OcrRemovalRule("(note)", matchCase = true),
            OcrRemovalRule("\\(pl\\.[^)]*\\)", regex = true),
            OcrRemovalRule("example"),
        ))
        assertEquals("Tooth (NOTE)", cleanOcr("Tooth (NOTE) (PL. teeth) Example (note)", group))
    }

    @Test fun literalRulesTreatRegexCharactersAsText() {
        val group = LearningGroup(1, "Words", listOf(OcrRemovalRule("a.b", matchCase = true)))
        assertEquals("axb", cleanOcr("a.b axb", group))
    }

    @Test fun wrappedCellLinesAreJoinedBeforeMatchingTheTableRow() {
        val lines = listOf(
            OcrLine("fühlen, spüren,", x = 100f, y = 100f, height = 20f),
            OcrLine("feel", x = 1000f, y = 110f, height = 20f),
            OcrLine("sich anfühlen", x = 102f, y = 126f, height = 20f),
            OcrLine("Jahrmarkt, Chilbi", x = 100f, y = 200f, height = 20f),
            OcrLine("loud noise", x = 1000f, y = 200f, height = 20f),
        )

        val rows = tableRows(mergeWrappedLines(lines))

        assertTrue(rows.contains("fühlen, spüren, sich anfühlen" to "feel"))
        assertTrue(rows.contains("Jahrmarkt, Chilbi" to "loud noise"))
    }

    @Test fun remainingOcrLineBreaksBecomeSpaces() {
        assertEquals("mildes oder scharfes Curry", cleanOcr("mildes oder\nscharfes Curry", null))
    }

    @Test fun rowMatchingDoesNotShiftWhenMultipleSkewsMatchEquallyManyRows() {
        val questions = (0..4).map { OcrLine("q$it", 100f, 100f + it * 100, 20f) }
        val answers = (0..3).map { OcrLine("a$it", 1100f, 100f + it * 100, 20f) }
        assertEquals((0..3).map { "q$it" to "a$it" }, tableRows(questions + answers))
    }

    @Test fun rowMatchingStillHandlesTiltedRows() {
        val questions = (0..4).map { OcrLine("q$it", 100f, 100f + it * 100, 20f) }
        val answers = (0..4).map { OcrLine("a$it", 1100f, 140f + it * 100, 20f) }
        assertEquals((0..4).map { "q$it" to "a$it" }, tableRows(questions + answers))
    }

    @Test fun nearbyLinesWithSeparateMatchesStaySeparate() {
        val questions = listOf(
            OcrLine("Sinn", 100f, 90f, 20f),
            OcrLine("Sehen", 100f, 130f, 20f),
            OcrLine("Hören", 100f, 200f, 20f),
        )
        val answers = listOf(
            OcrLine("sense", 1100f, 95f, 20f),
            OcrLine("see", 1100f, 125f, 20f),
            OcrLine("hear", 1100f, 200f, 20f),
        )
        assertEquals(listOf("Sinn" to "sense", "Sehen" to "see", "Hören" to "hear"),
            tableRows(mergeWrappedLines(questions + answers), straightened = true))
    }

    @Test fun straightenedTableDoesNotUseFooterToShiftAllAnswers() {
        val questions = (0..4).map { OcrLine("q$it", 100f, 100f + it * 100, 20f) }
        val answers = (1..4).map { OcrLine("a$it", 1100f, 100f + it * 100, 20f) }
        val footer = OcrLine("footer", 1100f, 600f, 20f)
        assertEquals((1..4).map { "q$it" to "a$it" },
            tableRows(questions + answers + footer, straightened = true))
    }
}
