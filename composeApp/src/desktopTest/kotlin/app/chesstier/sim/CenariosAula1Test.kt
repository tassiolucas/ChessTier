package app.chesstier.sim

import app.chesstier.lessons.firststeps.CapturePuzzle
import app.chesstier.lessons.firststeps.FirstPiece
import app.chesstier.lessons.firststeps.FirstStepsFlow
import app.chesstier.lessons.firststeps.FirstStepsStage
import app.chesstier.lessons.firststeps.SetupGroup
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** #477: scenario through lição 1 as a player who never played: only taps, no shortcuts. */
class CenariosAula1Test {
    private fun FirstStepsFlow.takeAllStars(): FirstStepsFlow {
        var f = this
        while (f.run?.done != true) f = f.tapSquare(f.run!!.reach.first { f.run!!.moveTo(it)!!.remaining.size < f.run!!.remaining.size })
        return f
    }

    @Test fun beginnerWalksTheWholeLesson() {
        var f = FirstStepsFlow().next().nameSquare("e4").next()
        // #527: the starting position is built by dropping every piece on its square, group by group.
        SetupGroup.entries.forEach { g -> g.pieceMap.forEach { (sq, letter) -> f = f.dropPiece(letter, sq) }; f = f.next() }
        f = f.next()
        repeat(FirstPiece.entries.size) { f = f.next().takeAllStars().next() }
        assertEquals(FirstStepsStage.VALUES, f.stage)
        f = f.compare(FirstPiece.ROOK).compare(FirstPiece.KNIGHT).next().hint().hint()
        f = f.capture("d4", "g4")
        assertTrue(!f.canContinue)
        f = f.capture("d4", "d8")
        assertEquals(FirstStepsStage.FINISH, f.next().stage)
    }

    @Test fun skipTestPassesWithThreeRightAnswers() {
        var f = FirstStepsFlow().startTest()
        CapturePuzzle.TEST.forEach { f = f.capture(it.from, it.target) }
        assertTrue(f.testPassed)
    }
}
