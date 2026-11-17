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
}
