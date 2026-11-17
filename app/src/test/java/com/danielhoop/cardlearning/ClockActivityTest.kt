package com.danielhoop.cardlearning

import org.junit.Assert.assertEquals
import org.junit.Test

class ClockActivityTest {
    @Test fun countsOnlyTheActiveWindowInTestMode() {
        assertEquals(2000L, activeClockElapsed(3000, 1000, 5000, false))
        assertEquals(4000L, activeClockElapsed(9000, 1000, 5000, false))
        assertEquals(0L, activeClockElapsed(9000, 5000, 5000, false))
    }

    @Test fun learnModeNeverAccumulatesTime() {
        assertEquals(0L, activeClockElapsed(3000, 1000, 5000, true))
    }
}
