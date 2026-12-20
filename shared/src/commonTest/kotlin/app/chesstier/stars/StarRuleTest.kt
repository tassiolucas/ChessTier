package app.chesstier.stars

import kotlin.test.Test
import kotlin.test.assertEquals

/** AC-AUL-45 (#963): 1 = concluiu, 2 = sem dica, 3 = sem dica e sem erro (e no tempo, onde há relógio). */
class StarRuleTest {
    @Test fun finishingIsOneStar() = assertEquals(1, StarRule.of(hintsUsed = 2, mistakes = 3))

    @Test fun anyHintCapsAtOneStarEvenWithoutMistakes() = assertEquals(1, StarRule.of(hintsUsed = 1, mistakes = 0))

    @Test fun noHintButMistakesIsTwoStars() = assertEquals(2, StarRule.of(hintsUsed = 0, mistakes = 1))

    @Test fun noHintNoMistakeIsThreeStars() = assertEquals(3, StarRule.of(hintsUsed = 0, mistakes = 0))

    @Test fun clockMissedKeepsThreeAwayButNotTwo() {
        assertEquals(2, StarRule.of(hintsUsed = 0, mistakes = 0, withinTime = false))
        assertEquals(1, StarRule.of(hintsUsed = 1, mistakes = 0, withinTime = false))
    }

    @Test fun runSumsHelpAndMistakesAcrossPositions() {
        val run = StarRun().afterPosition(hints = 0, mistakes = 0).afterPosition(hints = 0, mistakes = 1).afterPosition(hints = 0, mistakes = 0)
        assertEquals(2, run.stars)
        assertEquals(1, run.afterPosition(hints = 1, mistakes = 0).stars)
        assertEquals(3, StarRun().afterPosition(0, 0).afterPosition(0, 0).stars)
    }
}
