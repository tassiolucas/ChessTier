package app.chesstier.academy.tactics

import kotlin.test.Test
import kotlin.test.assertEquals

class TacticsLevelTest {
    @Test fun bandsFollowTheAcademySpec() {
        assertEquals(1, TacticsLevel.of(999))
        assertEquals(2, TacticsLevel.of(1000))
        assertEquals(2, TacticsLevel.of(1499))
        assertEquals(3, TacticsLevel.of(1500))
        assertEquals(3, TacticsLevel.of(1999))
        assertEquals(4, TacticsLevel.of(2000))
    }
}
