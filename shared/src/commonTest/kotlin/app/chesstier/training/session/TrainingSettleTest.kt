package app.chesstier.training.session

import app.chesstier.chess.ChessGame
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

private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano.", listOf("centro"), "Ele responde.")
private fun pack(side: PackSide, moves: List<PackMove>) =
    TrainingPack(1, "t", "Linha", PackPhase.OPENING, 800, 1400, side, PackIntro("Por quê.", null), listOf(PackLine("p", "Principal", moves)), eco = "C50")

private val WHITE = pack(PackSide.WHITE, listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4")))
private val BLACK = pack(PackSide.BLACK, listOf(PackMove("e4"), stu("e5"), PackMove("Nf3"), stu("Nc6")))
private fun flow(p: TrainingPack) = TrainingFlow(p, assertNotNull(TrainingSession.of(p)))
private val LINE = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4")

class TrainingSettleTest {
    @Test fun theStudentsMoveShowsFirstThenTheOpponentAnswersThenTheInstructionComes() {
        val f = flow(WHITE).also { it.start() }
        assertFalse(f.view() is TrainingView.Settling) // nothing to animate when the line starts with the student
        assertIs<TrainingAnswer.Right>(f.play("e2", "e4"))
        val settling = assertIs<TrainingView.Settling>(f.view())
        val s = settling.settle
        assertFalse(settling.fadesToNext)
        assertEquals(listOf("e2" to "e4", "e7" to "e5"), s.frames.map { it.moved })
        assertEquals(SettleTiming.BEFORE_REPLY_MS, s.frames[0].holdMs)
        assertFalse(s.completed)
        assertFalse(f.acceptsMoves) // no instruction and no move until the board is at rest
        f.settled()
        val run = assertIs<TrainingView.Run>(f.view())
        assertEquals(s.lastFen, run.fen) // the next position is the last frame: no cut
        assertTrue(f.acceptsMoves)
    }

    @Test fun theLastMoveOfAPhaseHoldsLongAndTheNextPhaseFadesIn() {
        val f = flow(WHITE).also { it.start() }
        LINE.dropLast(1).forEach { (a, b) -> f.play(a, b); f.settled() }
        f.play("f1", "c4")
        val settling = assertIs<TrainingView.Settling>(f.view())
        val s = settling.settle
        assertTrue(s.completed); assertTrue(settling.fadesToNext) // the new phase starts from the initial position: a visible transition, not one move
        assertEquals("f1" to "c4", s.frames.last().moved)
        assertEquals(SettleTiming.COMPLETED_MS, s.frames.last().holdMs)
        f.settled()
        assertEquals(RunPhase.ALONE, assertIs<TrainingView.Run>(f.view()).phase)
    }

    @Test fun reduceMotionKeepsOnlyTheFinalPositionWithoutWaiting() {
        val f = flow(WHITE).also { it.start(); it.play("e2", "e4") }
        val s = assertIs<TrainingView.Settling>(f.view()).settle.forMotion(true)
        assertEquals(1, s.frames.size); assertEquals(0L, s.frames.single().holdMs)
        assertEquals(f.settling?.lastFen, s.lastFen)
    }

    @Test fun aLineOfTheOtherSideStartsFromTheStartPositionAndPlaysTheFirstMove() {
        val f = flow(BLACK)
        assertEquals(ChessGame.STARTING_FEN, assertIs<TrainingView.Intro>(f.view()).fen)
        f.start()
        val s = assertIs<TrainingView.Settling>(f.view()).settle
        assertEquals(ChessGame.STARTING_FEN, s.frames.first().fen); assertNull(s.frames.first().moved)
        assertEquals("e2" to "e4", s.frames.last().moved)
        f.settled()
        val run = assertIs<TrainingView.Run>(f.view())
        assertEquals(s.lastFen, run.fen)
        assertFalse(f.acceptsMoves.not())
    }

    @Test fun aWrongMoveSettlesNothing() {
        val f = flow(WHITE).also { it.start() }
        assertIs<TrainingAnswer.Wrong>(f.play("d2", "d4"))
        assertNull(f.settling)
    }
}
