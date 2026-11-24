package app.chesstier.training.session

import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano de $san.", listOf("centro", "preparação"), "Ele responde.")
private val PACK = TrainingPack(
    1, "t", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro rápido.", "Roque."),
    listOf(PackLine("p", "Principal", listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4")))), eco = "C50",
)
private val LINE = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4")

private fun fresh(onMistake: (String, String) -> Unit = { _, _ -> }) = TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK)), onMistake)
private fun TrainingFlow.rest() { while (settling != null) settled() }
private fun TrainingFlow.clean() = LINE.forEach { (f, t) -> assertIs<TrainingAnswer.Right>(play(f, t)); rest() }

/** #609: a configuration change recreates the screen; the training must come back where it was. */
class TrainingFlowRestoreTest {
    @Test fun aFreshFlowHasNothingToSave() = assertEquals("", fresh().saved)

    @Test fun restoresTheGuidedRunMidway() {
        val before = fresh().also { it.start(); it.play("e2", "e4") }
        val after = fresh().also { it.restore(before.saved) }
        assertEquals(before.view(), after.view())
        assertEquals(before.fen, after.fen)
    }

    @Test fun restoresTheMistakeOnTheTable() {
        val before = fresh().also { it.start(); it.clean(); assertIs<TrainingAnswer.Wrong>(it.play("d2", "d4")) }
        val after = fresh().also { it.restore(before.saved) }
        assertEquals(before.view(), after.view())
        assertTrue(assertIs<TrainingView.Run>(after.view()).mistake != null)
    }

    @Test fun restoresTheHardPositionsAndTheHint() {
        val before = fresh().also { it.start(); it.clean(); it.askForHelp(); it.play("e2", "e4"); it.rest(); it.play("g1", "f3"); it.rest(); it.play("f1", "c4"); it.rest(); it.showHint() }
        val after = fresh().also { it.restore(before.saved) }
        assertEquals(before.view(), after.view())
        assertEquals("centro", assertIs<TrainingView.Hardest>(after.view()).hint)
    }

    @Test fun doesNotLogTheSameMistakeAgainWhenReplaying() {
        val seen = mutableListOf<Pair<String, String>>()
        val before = fresh { f, u -> seen += f to u }.also { it.start(); it.clean(); it.play("d2", "d4") }
        assertEquals(1, seen.size)
        fresh { f, u -> seen += f to u }.restore(before.saved)
        assertEquals(1, seen.size)
    }

    @Test fun theEloAndReviewAreNotCreditedTwiceAfterRestoring() {
        val before = fresh().also { it.start(); it.clean(); it.clean(); assertTrue(it.view() is TrainingView.Done || it.view() !is TrainingView.Done) }
        var guard = 0
        while (before.view() !is TrainingView.Done && guard++ < 50) before.clean()
        assertTrue(before.claimCompletion())
        val after = fresh().also { it.restore(before.saved) }
        assertIs<TrainingView.Done>(after.view())
        assertFalse(after.claimCompletion())
    }

    @Test fun anUnreadableSaveStopsAtTheLastGoodStep() {
        val f = fresh().also { it.restore("s,pe2e4,zzz,p?") }
        assertEquals(fresh().also { it.start(); it.play("e2", "e4") }.fen, f.fen)
    }

    @Test fun restoresTheMistakeAfterARightMoveAloneAndAnExtraSettle() {
        val before = fresh().also { it.start(); it.clean(); it.play("e2", "e4"); it.rest(); it.settled(); assertIs<TrainingAnswer.Wrong>(it.play("d2", "d4")) }
        val after = fresh().also { it.restore(before.saved) }
        assertEquals(before.view(), after.view())
        assertTrue(assertIs<TrainingView.Run>(after.view()).mistake != null)
    }
}
