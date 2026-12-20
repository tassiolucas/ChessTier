package app.chesstier.stars

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** AC-TRE-26 (#963): combo de acertos seguidos sobe a cada acerto e quebra com erro. */
class ComboTest {
    @Test fun startsEmptyAndHidden() {
        val c = Combo()
        assertEquals(0, c.streak); assertFalse(c.visible); assertNull(c.label)
    }

    @Test fun firstHitIsNotYetACombo() {
        val c = Combo().hit()
        assertEquals(1, c.streak); assertFalse(c.visible)
    }

    @Test fun climbsWithEveryHit() {
        val c = Combo().hit().hit().hit()
        assertEquals(3, c.streak); assertTrue(c.visible); assertEquals("x3", c.label)
        assertEquals("x2", Combo().hit().hit().label)
    }

    @Test fun mistakeBreaksItAndKeepsTheBest() {
        val broken = Combo().hit().hit().hit().miss()
        assertEquals(0, broken.streak); assertFalse(broken.visible); assertEquals(3, broken.best)
        assertEquals(1, broken.hit().streak)
        assertEquals(3, broken.hit().hit().best)
    }

    @Test fun breakingWhileHiddenChangesNothing() = assertEquals(Combo(), Combo().miss())

    @Test fun hitReportsWhetherTheComboGrewAlive() {
        assertFalse(Combo().hit().visible)
        assertTrue(Combo().hit().hit().visible)
    }

    @Test fun toneRisesWithTheStreakAndCaps() {
        val f = (1..12).map { ComboTone.frequencyHz(it) }
        assertTrue(f.zipWithNext().take(6).all { (a, b) -> b > a }, "sobe de tom: $f")
        assertEquals(f[10], f[11], "teto no topo para não ficar agudo demais")
        assertEquals(523.25, ComboTone.frequencyHz(1), 0.01)
        assertEquals(1046.5, ComboTone.frequencyHz(ComboTone.TOP_STREAK), 0.5)
    }

    @Test fun toneIsAValidShortWav() {
        val wav = ComboTone.wav(3)
        assertEquals("RIFF", wav.decodeToString(0, 4)); assertEquals("WAVE", wav.decodeToString(8, 12))
        assertTrue(wav.size in 2_000..40_000, "clipe curto: ${wav.size} bytes")
        assertTrue(!wav.contentEquals(ComboTone.wav(6)))
    }
}
