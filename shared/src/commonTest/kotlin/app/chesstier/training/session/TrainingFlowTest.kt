package app.chesstier.training.session

import app.chesstier.chess.Move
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
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano de $san.", listOf("centro", "preparação"), "Ele responde.")
private val MOVES = listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4"))
private val LINE = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4")
private val PACK = TrainingPack(1, "t", "Italiana", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Centro rápido.", "Roque."), listOf(PackLine("p", "Principal", MOVES)), eco = "C50")

private fun flow() = TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK)))
private fun TrainingFlow.rest() { while (settling != null) settled() }
private fun TrainingFlow.clean() = LINE.forEach { (f, t) -> assertIs<TrainingAnswer.Right>(play(f, t)); rest() }

class TrainingFlowTest {
    /** AC-TRE-26 (#963): combo do treino sobe a cada lance certo e quebra no erro. */
    @Test fun comboClimbsWithRightMovesAndBreaksOnAMistake() {
        val f = flow().also { it.start() }
        assertEquals(0, f.combo.streak)
        f.play("e2", "e4"); f.rest(); f.play("g1", "f3"); f.rest()
        assertEquals("x2", f.combo.label)
        assertIs<TrainingAnswer.Wrong>(f.play("a2", "a3"))
        assertEquals(0, f.combo.streak); assertEquals(2, f.combo.best)
    }

    @Test fun introCountsTheStudentMovesAndTagsTheLine() {
        val v = assertIs<TrainingView.Intro>(flow().view())
        assertEquals(3, v.moves); assertEquals(listOf("centro", "preparação"), v.tags); assertEquals("Centro rápido.", v.why)
    }

    /** AC-ACA-21 (#979): jogar antes de ler. O Guiado desenha só a seta; o porquê vem depois do lance certo. */
    @Test fun guidedDrawsTheGreenArrowButHoldsTheWhyUntilTheMoveIsPlayed() {
        val f = flow().also { it.start() }
        val v = assertIs<TrainingView.Run>(f.view())
        assertEquals(RunPhase.GUIDED, v.phase); assertEquals(1, v.step); assertEquals(3, v.total)
        assertEquals(listOf(TrainingArrow("e2", "e4", TrainingArrowKind.RIGHT)), v.arrows)
        assertNull(v.why); assertNull(v.learned)
    }

    @Test fun aloneHidesTheLineUntilAMistakeThenDrawsBothArrows() {
        val f = flow().also { it.start(); it.clean() }
        val calm = assertIs<TrainingView.Run>(f.view())
        assertEquals(RunPhase.ALONE, calm.phase); assertTrue(calm.arrows.isEmpty()); assertNull(calm.why); assertNull(calm.mistake)
        assertIs<TrainingAnswer.Wrong>(f.play("d2", "d4"))
        val v = assertIs<TrainingView.Run>(f.view())
        assertEquals(listOf(TrainingArrowKind.WRONG, TrainingArrowKind.RIGHT), v.arrows.map { it.kind })
        assertEquals("d4", v.mistake?.playedSan); assertEquals("e4", v.mistake?.expectedSan)
        f.tryAgain()
        assertTrue(assertIs<TrainingView.Run>(f.view()).arrows.isEmpty())
    }

    @Test fun seeTheMoveRevealsArrowAndWhyAndMarksTheMoveAsHard() {
        val f = flow().also { it.start(); it.clean() }
        f.askForHelp()
        val v = assertIs<TrainingView.Run>(f.view())
        assertEquals(1, v.arrows.size); assertEquals("e4", v.why?.san)
        f.play("e2", "e4"); f.rest(); f.play("g1", "f3"); f.rest(); f.play("f1", "c4"); f.rest()
        val hard = assertIs<TrainingView.Hardest>(f.view())
        assertEquals(1, hard.total); assertNull(hard.hint)
        f.showHint()
        assertEquals("centro", assertIs<TrainingView.Hardest>(f.view()).hint)
    }

    @Test fun theBoardOnlyLetsTheStudentMoveItsOwnPiecesToLegalSquares() {
        val f = flow()
        assertFalse(f.canPick("e2")) // intro
        f.start()
        assertTrue(f.canPick("e2")); assertFalse(f.canPick("e7")); assertEquals(setOf("e3", "e4"), f.targets("e2"))
    }

    @Test fun eloBarKeepsTheGainInsideTheBand() {
        val a = EloBar.of(612, 624)
        assertEquals(0.12f, a.before, 0.001f); assertEquals(0.12f, a.gain, 0.001f)
        val b = EloBar.of(695, 710)
        assertEquals(0.95f, b.before, 0.001f); assertEquals(0.05f, b.gain, 0.001f)
    }

    @Test fun illegalMoveChangesNothing() {
        val f = flow().also { it.start() }
        assertEquals(TrainingAnswer.Illegal, f.play("e2", "e5"))
        assertEquals(1, assertIs<TrainingView.Run>(f.view()).step)
    }

    @Test fun aMissedCardShowsTheBackAndStillWaitsForTheStudentsMove() {
        val f = flow().also { it.start(); it.clean(); it.clean(); it.clean() }
        val front = assertIs<TrainingView.Card>(f.view())
        assertNull(front.back); assertTrue(f.acceptsMoves); assertEquals(3, front.counts.values.sum())
        assertIs<TrainingAnswer.Wrong>(f.play("a2", "a3"))
        val shown = assertIs<TrainingView.Card>(f.view())
        val back = assertNotNull(shown.back)
        assertEquals("e4", back.why.san); assertEquals("Ele responde.", back.why.reply); assertEquals("e2" to "e4", back.arrow)
        assertTrue(f.acceptsMoves); assertEquals(front.fen, shown.fen) // same card, the board did not move
        assertIs<TrainingAnswer.Wrong>(f.play("a2", "a3"))
        assertEquals(front.fen, assertIs<TrainingView.Card>(f.view()).fen)
        assertIs<TrainingAnswer.Right>(f.play("e2", "e4")); f.rest()
        assertNull(assertIs<TrainingView.Card>(f.view()).back)
    }

    @Test fun helpOnACardShowsTheBackAndTheEndIsClaimedOnce() {
        val f = flow().also { it.start(); it.clean(); it.clean(); it.clean() }
        val fen = f.fen
        f.askForHelp()
        assertNotNull(assertIs<TrainingView.Card>(f.view()).back)
        assertEquals(fen, f.fen) // "Pedir ajuda" never plays the move
        var guard = 0
        while (f.stage == TrainingStage.PILE && guard++ < 40) {
            // the card on the table is one of the line positions: try each line move until the card accepts it
            LINE.none { (a, b) -> f.play(a, b) is TrainingAnswer.Right }.let { assertFalse(it) }
            f.rest()
        }
        assertIs<TrainingView.Done>(f.view())
        assertTrue(f.claimCompletion()); assertFalse(f.claimCompletion())
    }
}
