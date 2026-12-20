package app.chesstier.lessons.firststeps

import app.chesstier.chess.ChessGame
import app.chesstier.lessons.LessonProgress
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FirstStepsTest {
    @Test fun everyPieceHasADemoAndAThreeStarChallengeThatCanBeWon() {
        for (piece in FirstPiece.entries) {
            assertEquals(2, piece.demoStars.size, "$piece demo")
            assertEquals(3, piece.challengeStars.size, "$piece challenge")
            for (run in listOf(StarRun.demo(piece), StarRun.challenge(piece))) assertTrue(solvable(run, 6), "$piece cannot be finished")
        }
    }

    private fun solvable(run: StarRun, depth: Int): Boolean =
        run.done || (depth > 0 && run.reach.any { solvable(run.moveTo(it)!!, depth - 1) })

    @Test fun movesFollowTheRules() {
        assertEquals(14, FirstPiece.ROOK.reach("d4").size)
        assertEquals(13, FirstPiece.BISHOP.reach("d4").size)
        assertEquals(27, FirstPiece.QUEEN.reach("d4").size)
        assertEquals(8, FirstPiece.KNIGHT.reach("d4").size)
        assertEquals(8, FirstPiece.KING.reach("e4").size)
        assertEquals(setOf("d3", "d4"), FirstPiece.PAWN.reach("d2"))
        assertEquals(setOf("d5"), FirstPiece.PAWN.reach("d4"))
    }

    @Test fun starsOnTheWayAreCollected() {
        val run = StarRun.demo(FirstPiece.PAWN).moveTo("d4")!!
        assertTrue(run.done)
        assertEquals(1, run.moves)
        assertNull(StarRun.demo(FirstPiece.ROOK).moveTo("e5"))
    }

    @Test fun pieceValuesAreRight() {
        assertEquals(listOf(5, 3, 9, 3, null, 1), FirstPiece.entries.map { it.points })
    }

    @Test fun captureLessonAnswerIsTheQueenAndHintsClimb() {
        val p = CapturePuzzle.LESSON
        assertEquals("d4d8", p.best)
        assertEquals(mapOf("d8" to 9, "b4" to 3, "g4" to 1), p.values)
        assertEquals(listOf("d5", "d6", "d7"), p.path)
    }

    @Test fun everyPositionHasExactlyOneMostValuableCapture() {
        for (p in CapturePuzzle.TEST + CapturePuzzle.LESSON) {
            val game = ChessGame.fromFen(p.fen)
            val values = game.legalMoves().mapNotNull { m -> game.pieceAt(m.to)?.let { m.from + m.to to CapturePuzzle.pointsOf(it) } }
            val top = values.maxOf { it.second }
            assertEquals(1, values.count { it.second == top }, p.fen)
            assertTrue(values.size >= 2, "needs a real choice: ${p.fen}")
        }
    }

    @Test fun flowWalksTheTenSteps() {
        var f = FirstStepsFlow().start()
        assertEquals(1, f.step)
        f = f.next()
        assertEquals(2, f.step)
        repeat(SetupGroup.entries.size) { f = f.next() } // locked until the group is placed
        assertEquals(0, f.placed)
        f = placeAll(f)
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR", f.placement)
        f = f.next()
        assertEquals(FirstStepsStage.PIECE, f.stage)
        val seen = mutableListOf<FirstPiece>()
        while (f.stage == FirstStepsStage.PIECE) {
            seen += f.piece
            assertEquals(3 + seen.size - 1, f.step)
            f = f.next() // to the challenge
            assertFalse(f.canContinue)
            assertEquals(f, f.next(), "locked until the stars are taken")
            f = winChallenge(f).next()
        }
        assertEquals(FirstPiece.entries.toList(), seen.toList())
        assertEquals(FirstStepsStage.VALUES, f.stage)
        assertEquals(9, f.step)
        f = f.next()
        assertEquals(10, f.step)
        assertEquals(f, f.next())
        f = f.capture("d4", "d8")
        assertTrue(f.canContinue)
        assertEquals(FirstStepsStage.FINISH, f.next().stage)
    }

    /** Drops every tray piece of every group on its own square, then takes the last "Continuar". */
    private fun placeAll(start: FirstStepsFlow): FirstStepsFlow {
        var f = start
        for (g in SetupGroup.entries) {
            for ((sq, letter) in g.pieceMap) f = f.dropPiece(letter, sq)
            f = f.next()
        }
        assertEquals(SetupGroup.entries.size, f.placed)
        return f
    }

    @Test fun startPositionIsEmptyWithIndicatorsAndATrayPerGroup() {
        val f = FirstStepsFlow().start().next()
        assertEquals("8/8/8/8/8/8/8/8", f.placement)
        assertEquals(16, f.nextSquares.size)
        assertEquals(mapOf('P' to 8, 'p' to 8), f.tray)
        assertFalse(f.canContinue)
    }

    @Test fun aWrongSquareKeepsThePieceInTheTrayWithAHintAndBlocksAdvance() {
        var f = FirstStepsFlow().start().next()
        f = f.dropPiece('P', "e4")
        assertEquals(SetupHint.PAWN, f.setupHint)
        assertEquals(8, f.tray['P'])
        f = f.dropPiece('P', "e7")
        assertEquals(SetupHint.SIDE, f.setupHint)
        assertEquals("8/8/8/8/8/8/8/8", f.placement)
        assertEquals(f, f.next())
    }

    @Test fun aRightDropSnapsInAndTheGroupOnlyAdvancesWhenComplete() {
        var f = FirstStepsFlow().start().next()
        for ((sq, letter) in SetupGroup.PAWNS.pieceMap.entries.drop(1)) f = f.dropPiece(letter, sq)
        assertFalse(f.canContinue)
        val (sq, letter) = SetupGroup.PAWNS.pieceMap.entries.first()
        f = f.dropPiece(letter, sq)
        assertNull(f.setupHint)
        assertTrue(f.canContinue)
        assertEquals(1, f.next().placed)
        assertEquals(mapOf('R' to 2, 'r' to 2), f.next().tray)
    }

    @Test fun aPieceOfTheGroupGoesOnEitherOfItsSquares() {
        var f = FirstStepsFlow().start().next()
        for ((sq, letter) in SetupGroup.PAWNS.pieceMap) f = f.dropPiece(letter, sq)
        f = f.next()
        f = f.dropPiece('R', "h1").dropPiece('R', "h1")
        assertEquals(1, f.tray['R'])
        assertEquals(SetupHint.ROOK, f.setupHint)
    }

    private fun winChallenge(start: FirstStepsFlow): FirstStepsFlow {
        var f = start
        while (f.run?.done != true) f = f.tapSquare(f.run!!.reach.first { f.run!!.moveTo(it)!!.remaining.size < f.run!!.remaining.size })
        return f
    }

    @Test fun wrongCaptureDoesNotUnlockAndHintsStopAtTwo() {
        var f = FirstStepsFlow(stage = FirstStepsStage.CAPTURE)
        f = f.capture("d4", "g4")
        assertEquals(CaptureOutcome.WRONG, f.outcome)
        assertFalse(f.canContinue)
        f = f.hint().hint().hint()
        assertEquals(2, f.hints)
        assertFalse(f.hintsLeft)
    }

    @Test fun valueCardsCompareInPairs() {
        var f = FirstStepsFlow(stage = FirstStepsStage.VALUES)
        f = f.compare(FirstPiece.ROOK).compare(FirstPiece.KNIGHT)
        assertEquals(listOf(FirstPiece.ROOK, FirstPiece.KNIGHT), f.compared)
        assertEquals(listOf(FirstPiece.PAWN), f.compare(FirstPiece.PAWN).compared)
    }

    @Test fun testPassesOnlyWithThreeRightAnswersAndFailsOnTheFirstMiss() {
        var f = FirstStepsFlow().startTest()
        for (p in CapturePuzzle.TEST) {
            assertFalse(f.testPassed)
            f = f.capture(p.from, p.target)
        }
        assertTrue(f.testPassed)
        val miss = FirstStepsFlow().startTest().capture("e4", "g5")
        assertTrue(miss.testFailed)
        assertEquals(FirstStepsStage.BOARD, miss.restartFromBoard().stage)
    }

    @Test fun finishingStopOneCompletesOnlyTheFirstStop() {
        assertEquals(LessonProgress(firstSteps = true), LessonProgress().completeFirstSteps())
        assertNotNull(LessonProgress())
        assertNull(LessonProgress(3).completeFirstSteps())
        assertNull(LessonProgress(firstSteps = true).completeFirstSteps())
    }

    @Test fun sarahsLessonsStayLockedUntilFirstStepsAreDone() {
        val sarah = app.chesstier.lessons.TutorLessons.SARAH
        assertEquals(app.chesstier.lessons.LessonState.LOCKED, LessonProgress().stateOf(sarah, 1))
        assertEquals(app.chesstier.lessons.LessonState.CURRENT, LessonProgress(firstSteps = true).stateOf(sarah, 1))
        assertEquals(app.chesstier.lessons.LessonState.DONE, LessonProgress(2).stateOf(sarah, 1))
        assertTrue(LessonProgress(1).firstStepsDone, "saves from before the card count as done")
    }

    @Test fun tappingAComparedCardAgainTakesItBackOut() {
        val both = FirstStepsFlow(stage = FirstStepsStage.VALUES).compare(FirstPiece.ROOK).compare(FirstPiece.KNIGHT)
        assertEquals(listOf(FirstPiece.KNIGHT), both.compare(FirstPiece.ROOK).compared)
        assertEquals(emptyList(), FirstStepsFlow(stage = FirstStepsStage.VALUES).compare(FirstPiece.ROOK).compare(FirstPiece.ROOK).compared)
    }

    @Test fun compareIsIgnoredOutsideTheValuesScreen() {
        val f = FirstStepsFlow(stage = FirstStepsStage.BOARD)
        assertEquals(f, f.compare(FirstPiece.ROOK))
    }

    @Test fun captureIsIgnoredOutsideTheCaptureAndTestScreens() {
        for (stage in FirstStepsStage.entries - setOf(FirstStepsStage.CAPTURE, FirstStepsStage.TEST)) {
            val f = FirstStepsFlow(stage = stage)
            assertEquals(f, f.capture("d4", "d8"), "$stage")
            assertEquals(f, f.capture("d4", "g4"), "$stage")
        }
    }

    @Test fun challengeHintOnlyShowsOnAChallengeThatIsNotDone() {
        val challenge = FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, run = StarRun.challenge(FirstPiece.ROOK))
        assertFalse(challenge.challengeHint)
        assertTrue(challenge.showChallengeHint().challengeHint)
        val demo = FirstStepsFlow(stage = FirstStepsStage.PIECE, run = StarRun.demo(FirstPiece.ROOK))
        assertEquals(demo, demo.showChallengeHint())
        val done = challenge.let { var f = it; while (f.run?.done != true) f = f.tapSquare(f.run!!.reach.first { r -> f.run!!.moveTo(r)!!.remaining.size < f.run!!.remaining.size }); f }
        assertEquals(done, done.showChallengeHint())
    }

    @Test fun testPositionOneIsTheBoardPlateWithTheBishopOnG5() {
        val p = CapturePuzzle.TEST[0]
        assertEquals("6k1/pp6/3p1q2/6b1/4N3/8/PP6/4K3", p.placement)
        assertEquals("e4f6", p.best)
        assertEquals(mapOf("f6" to 9, "g5" to 3, "d6" to 1), p.values)
    }

    /** AC-AUL-44 (#956): a try at a square the piece cannot reach is an error the teacher answers; a good move or a hint clears it. */
    @Test fun ac_aul_44_challengeMissCountsSquaresThePieceCannotReachAndIsClearedByAGoodMoveOrAHint() {
        val rook = FirstStepsFlow(stage = FirstStepsStage.CHALLENGE, run = StarRun.challenge(FirstPiece.ROOK))
        assertEquals(0, rook.challengeMisses)
        val once = rook.missSquare("b7")
        val twice = once.missSquare("c8")
        assertEquals(listOf(1, 2), listOf(once.challengeMisses, twice.challengeMisses))
        assertEquals(rook.run, twice.run, "a miss does not move the piece")
        assertEquals(0, twice.showChallengeHint().challengeMisses)
        assertEquals(0, twice.tapSquare("a2").challengeMisses)
        assertEquals(0, twice.restartChallenge().challengeMisses)
        assertEquals(0, rook.missSquare("a2").challengeMisses, "a square the piece reaches is not a miss")
    }
}
