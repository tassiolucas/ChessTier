package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-TRE-34: os tempos das Táticas saem como minutos e segundos. */
class TacticsClockTest {
    @Test fun secondsReadAsMinutesAndTwoDigitSeconds() {
        assertEquals("3:00", clockOf(180)); assertEquals("0:05", clockOf(5)); assertEquals("1:09", clockOf(69))
        assertEquals("12:34", clockOf(754)); assertEquals("0:00", clockOf(0)); assertEquals("0:00", clockOf(-3))
    }
}
