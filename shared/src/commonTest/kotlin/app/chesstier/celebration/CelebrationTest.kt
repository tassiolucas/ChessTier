package app.chesstier.celebration

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CelebrationTest {
    @Test fun startsWithNothingShown() {
        val f = celebrationFrame(CelebrationKind.TRAINING, 0, false, 3)
        assertEquals(0f, f.count); assertEquals(0f, f.bar); assertEquals(listOf(0f, 0f, 0f), f.cards)
        assertEquals(612, f.eloShown(612, 620))
        assertFalse(f.done)
    }

    @Test fun eloCountsToTheGainAndBarFillsTogether() {
        val half = celebrationFrame(CelebrationKind.TRAINING, 800, false, 3)
        assertTrue(half.count in 0.1f..0.9f); assertEquals(half.count, half.bar)
        val end = celebrationFrame(CelebrationKind.TRAINING, 2_000, false, 3)
        assertEquals(620, end.eloShown(612, 620)); assertTrue(end.done)
    }

    @Test fun cardsComeInSequence() {
        val f = celebrationFrame(CelebrationKind.TRAINING, 1_300, false, 3)
        assertTrue(f.cards[0] > f.cards[1] && f.cards[1] >= f.cards[2])
    }

    @Test fun popOvershootsThenSettles() {
        val peak = (0L..300L step 10).maxOf { celebrationFrame(CelebrationKind.TRAINING, it, false, 0).titleScale }
        assertTrue(peak > 1f)
        assertEquals(1f, celebrationFrame(CelebrationKind.TRAINING, 400, false, 0).titleScale)
    }

    @Test fun reducedMotionShowsTheFinalFrameAtOnce() {
        val f = celebrationFrame(CelebrationKind.EXAM, 0, true, 3)
        assertTrue(f.done); assertEquals(1f, f.titleScale); assertEquals(620, f.eloShown(612, 620))
    }

    @Test fun examIsBiggerAndLongerThanTraining() {
        assertTrue(CelebrationKind.EXAM.intensity > CelebrationKind.TRAINING.intensity)
        assertTrue(CelebrationKind.EXAM.totalMs > CelebrationKind.TRAINING.totalMs)
        assertEquals(CelebrationKind.TRAINING.totalMs, 2_000)
        assertEquals(CelebrationKind.LESSON.intensity, CelebrationKind.TRAINING.intensity)
    }

    @Test fun soundRespectsMuteAndBackground() {
        assertTrue(shouldPlayCelebrationSound(appMuted = false, inForeground = true))
        assertFalse(shouldPlayCelebrationSound(appMuted = true, inForeground = true))
        assertFalse(shouldPlayCelebrationSound(appMuted = false, inForeground = false))
        assertFalse(shouldPlayCelebrationSound(appMuted = true, inForeground = false))
    }
}
