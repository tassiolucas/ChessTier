package app.chesstier.training.session

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.training.pack.PackIntro
import app.chesstier.training.pack.PackLine
import app.chesstier.training.pack.PackMove
import app.chesstier.training.pack.PackPhase
import app.chesstier.training.pack.PackSide
import app.chesstier.training.pack.TrainingPack
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun stu(san: String) = PackMove(san, "Porque $san ajuda o plano da linha.", "Plano de $san.", listOf("centro"), "Ele responde com calma.")
private fun opp(san: String) = PackMove(san)

/** White student: e4 (s) e5 (o) Nf3 (s) Nc6 (o) Bc4 (s). */
private val MAIN = listOf(stu("e4"), opp("e5"), stu("Nf3"), opp("Nc6"), stu("Bc4"))
private val MAIN_UCI = listOf("e2e4", "g1f3", "f1c4")
private const val STARTING_PLACEMENT = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
private fun mv(uci: String) = Move.fromUci(uci)!!

private fun pack(
    lines: List<PackLine> = listOf(PackLine("principal", "Linha principal", MAIN)),
    side: PackSide = PackSide.WHITE, phase: PackPhase = PackPhase.OPENING,
) = TrainingPack(1, "t", "Italiana", phase, 800, 1400, side, PackIntro("Centro e desenvolvimento rápido.", "Roque curto."), lines, eco = "C50")

private fun session(p: TrainingPack = pack()) = assertNotNull(TrainingSession.of(p))

private fun TrainingSession.cleanRun() = MAIN_UCI.forEach { assertIs<TrainingAnswer.Right>(play(mv(it))) }
private fun TrainingSession.toAlone() = also { acknowledgeIntro(); cleanRun() }
private fun TrainingSession.toRepeat() = also { toAlone(); cleanRun() }
private fun TrainingSession.toPile() = also { toRepeat(); cleanRun() }
private fun TrainingSession.answerCard() = assertIs<TrainingAnswer.Right>(play(assertNotNull(lineMove)))

class TrainingSessionTest {
    @Test fun startsOnTheIntroWithThePacksWhyAndPlan() {
        val s = session()
        assertEquals(TrainingStage.INTRO, s.stage)
        assertEquals("Roque curto.", s.intro?.plan)
        assertNull(s.lineMove)
        assertIs<TrainingAnswer.NotNow>(s.play(mv("e2e4")))
        s.acknowledgeIntro()
        assertEquals(TrainingStage.GUIDED, s.stage)
    }

    @Test fun guidedShowsTheArrowAndTheWhyOfTheExpectedMove() {
        val s = session().also { it.acknowledgeIntro() }
        assertEquals("e2" to "e4", s.hintArrow)
        assertEquals("Porque e4 ajuda o plano da linha.", s.currentWhy?.why)
        assertEquals("Ele responde com calma.", s.currentWhy?.reply)
        val right = assertIs<TrainingAnswer.Right>(s.play(mv("e2e4")))
        assertEquals("e5", right.opponentReply)
        assertEquals(1, s.progress.done); assertEquals(3, s.progress.total)
    }

    @Test fun guidedWrongMoveGivesTheDifference() {
        val s = session().also { it.acknowledgeIntro() }
        val w = assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertEquals("d4", w.difference.playedSan); assertEquals("e4", w.difference.expectedSan)
        assertEquals("Porque e4 ajuda o plano da linha.", w.difference.lineWhy)
        assertEquals(("d2" to "d4"), w.playedArrow); assertEquals(("e2" to "e4"), w.expectedArrow)
        assertEquals(0, s.unaidedErrors)
    }

    @Test fun aloneHasNoArrowUntilAMistakeOrAskingForHelp() {
        val s = session().toAlone()
        assertEquals(TrainingStage.ALONE, s.stage); assertNull(s.hintArrow)
        assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertEquals("e2" to "e4", s.hintArrow); assertEquals(1, s.unaidedErrors)
        assertIs<TrainingAnswer.Right>(s.play(mv("e2e4")))
        assertNull(s.hintArrow)
        val help = s.askForHelp(); assertEquals("Nf3", help?.san)
        assertEquals("g1" to "f3", s.hintArrow)
    }

    @Test fun aCleanAloneRunSkipsTheHardOnesAndGoesToRepeat() {
        val s = session().toAlone().also { it.cleanRun() }
        assertEquals(TrainingStage.REPEAT, s.stage)
    }

    @Test fun hardOnesRevisitOnlyTheMovesThatWentWrongAndRepeatFollows() {
        val s = session().also { it.toAlone() }
        s.play(mv("e2e4")); s.play(mv("a2a3")) // Nf3 missed
        s.play(mv("g1f3")); s.play(mv("f1c4"))
        assertEquals(TrainingStage.HARDEST, s.stage)
        assertEquals(listOf("Nf3"), s.hardSans)
        assertEquals(ChessGame.fromFen(s.fen).positionKey(), ChessGame.fromFen("rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2").positionKey())
        assertNull(s.hintArrow)
        assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertIs<TrainingAnswer.Right>(s.play(mv("g1f3")))
        assertEquals(TrainingStage.REPEAT, s.stage)
    }

    @Test fun askingForHelpMarksTheMoveAsHard() {
        val s = session().toAlone()
        s.askForHelp(); s.play(mv("e2e4")); s.play(mv("g1f3")); s.play(mv("f1c4"))
        assertEquals(TrainingStage.HARDEST, s.stage); assertEquals(listOf("e4"), s.hardSans)
    }

    @Test fun mistakeInTheHardestKeepsThePositionUntilTheLineMoveIsPlayed() {
        val s = session().toAlone()
        s.askForHelp(); s.play(mv("e2e4")); s.askForHelp(); s.play(mv("g1f3")); s.play(mv("f1c4"))
        assertEquals(TrainingStage.HARDEST, s.stage); assertEquals(listOf("e4", "Nf3"), s.hardSans)
        assertEquals("e2" to "e4", s.lineMove?.let { it.from to it.to })
        assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertEquals("e2" to "e4", s.lineMove?.let { it.from to it.to }) // same position: nothing moved on
        assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertEquals(TrainingProgress(0, 2), s.progress)
        s.play(mv("e2e4"))
        assertEquals("g1" to "f3", s.lineMove?.let { it.from to it.to })
        assertEquals(TrainingProgress(1, 2), s.progress)
        s.play(mv("g1f3"))
        assertEquals(TrainingStage.REPEAT, s.stage)
    }

    @Test fun helpInTheHardestRevealsButWaitsForTheStudent() {
        val s = session().toAlone()
        s.askForHelp(); s.play(mv("e2e4")); s.play(mv("g1f3")); s.play(mv("f1c4"))
        assertEquals(TrainingStage.HARDEST, s.stage)
        assertNotNull(s.askForHelp())
        assertEquals(TrainingStage.HARDEST, s.stage); assertEquals(TrainingProgress(0, 1), s.progress)
        assertNotNull(s.hintArrow)
        s.play(mv("e2e4"))
        assertEquals(TrainingStage.REPEAT, s.stage)
    }

    @Test fun repeatNeedsACleanRunAndMistakesRestartIt() {
        val s = session().toRepeat()
        s.play(mv("e2e4")); s.play(mv("a2a3")); s.play(mv("g1f3")); s.play(mv("f1c4"))
        assertEquals(TrainingStage.REPEAT, s.stage)
        s.cleanRun()
        assertEquals(TrainingStage.PILE, s.stage)
    }

    @Test fun pileStartsWithEveryCardInThePile() {
        val s = session().toPile()
        assertEquals(mapOf(PileSlot.IN_PILE to 3, PileSlot.COMING_BACK to 0, PileSlot.IN_HEAD to 0), s.pileCounts)
        assertEquals("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1", s.fen)
    }

    @Test fun rightCardsGoToTheHeadAndTheEndComesWhenAllAreThere() {
        val s = session().toPile()
        s.answerCard(); assertEquals(1, s.pileCounts[PileSlot.IN_HEAD])
        s.answerCard(); s.answerCard()
        assertEquals(TrainingStage.DONE, s.stage)
        assertTrue(s.claimCompletion()); assertTrue(!s.claimCompletion())
    }

    @Test fun wrongCardGoesToComingBackButStillWaitsForTheLineMove() {
        val s = session().toPile()
        val w = assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertEquals("e4", w.difference.expectedSan)
        assertEquals(PileSlot.COMING_BACK, s.currentSlot)
        assertEquals(mapOf(PileSlot.IN_PILE to 2, PileSlot.COMING_BACK to 1, PileSlot.IN_HEAD to 0), s.pileCounts)
        assertEquals(1, s.unaidedErrors)
        // the card did not move on by itself, and the wrong move again does not advance either
        assertEquals(mv("e2e4"), s.lineMove)
        assertIs<TrainingAnswer.Wrong>(s.play(mv("d2d4")))
        assertEquals(mv("e2e4"), s.lineMove); assertEquals(1, s.unaidedErrors)
        assertEquals(STARTING_PLACEMENT, s.fen.substringBefore(' '))
        // only the line's move advances; the card is not "Na cabeça": it is back soon
        assertIs<TrainingAnswer.Right>(s.play(mv("e2e4")))
        assertEquals(mapOf(PileSlot.IN_PILE to 2, PileSlot.COMING_BACK to 1, PileSlot.IN_HEAD to 0), s.pileCounts)
        s.answerCard(); s.answerCard() // 2 fresh cards, then the missed one is back
        assertEquals(PileSlot.COMING_BACK, s.currentSlot)
        s.answerCard()
        assertEquals(TrainingStage.DONE, s.stage)
    }

    @Test fun askingForHelpOnACardRevealsMoveAndWhyAndWaitsForTheStudent() {
        val s = session().toPile()
        val back = assertNotNull(s.askForHelp())
        assertEquals("e4", back.san); assertEquals("Porque e4 ajuda o plano da linha.", back.why)
        assertEquals("Plano de e4.", back.plan); assertEquals(listOf("centro"), back.tags); assertEquals("Ele responde com calma.", back.reply)
        assertEquals(1, s.pileCounts[PileSlot.COMING_BACK])
        assertEquals(1, s.unaidedErrors)
        assertEquals(TrainingStage.PILE, s.stage); assertEquals(mv("e2e4"), s.lineMove)
        assertEquals(STARTING_PLACEMENT, s.fen.substringBefore(' ')) // nothing was played for the student
        s.askForHelp(); assertEquals(1, s.unaidedErrors)
        assertIs<TrainingAnswer.Wrong>(s.play(mv("a2a3")))
        assertEquals(mv("e2e4"), s.lineMove)
        assertIs<TrainingAnswer.Right>(s.play(mv("e2e4")))
        assertEquals(0, s.pileCounts[PileSlot.IN_HEAD])
    }

    @Test fun cardsAcceptAnyAnswerOfLinesSharingThePosition() {
        val alt = PackLine("alt", "Outra", listOf(stu("d4"), opp("d5"), stu("c4")))
        val s = session(pack(lines = listOf(PackLine("principal", "Linha principal", MAIN), alt))).toPile()
        assertEquals(4, s.pileCounts.values.sum())
        assertIs<TrainingAnswer.Right>(s.play(mv("d2d4"))) // alternative at the start position
    }

    @Test fun cardWithTwoAnswersExplainsThePlayedMoveNotTheFirst() {
        val alt = PackLine("alt", "Outra", listOf(stu("d4"), opp("d5"), stu("c4")))
        val s = session(pack(lines = listOf(PackLine("principal", "Linha principal", MAIN), alt))).toPile()
        // the card on the table is the start position (line order): e4 is the main line, d4 the alternative
        val right = assertIs<TrainingAnswer.Right>(s.play(mv("d2d4")))
        assertEquals("d4", right.why.san)
        assertEquals("Porque d4 ajuda o plano da linha.", right.why.why)
        assertEquals("Plano de d4.", right.why.plan)
    }

    @Test fun askingForHelpOnACardWithTwoAnswersShowsTheMainLineAndItsWhy() {
        val alt = PackLine("alt", "Outra", listOf(stu("d4"), opp("d5"), stu("c4")))
        val s = session(pack(lines = listOf(PackLine("principal", "Linha principal", MAIN), alt))).toPile()
        assertEquals(mv("e2e4"), s.lineMove)
        val why = assertNotNull(s.askForHelp())
        assertEquals("e4", why.san)
        assertEquals("Porque e4 ajuda o plano da linha.", why.why)
    }

    @Test fun startingSlotsSkipCardsAlreadyInTheHead() {
        val key = ChessGame.fromFen(ChessGame.STARTING_FEN).positionKey()
        val s = assertNotNull(TrainingSession.of(pack(), startSlots = mapOf(key to PileSlot.IN_HEAD))).toPile()
        assertEquals(2, s.cardsInPlay); assertEquals(1, s.pileCounts[PileSlot.IN_HEAD])
    }

    @Test fun blackStudentGetsTheOpeningMoveAutomatically() {
        val line = PackLine("p", "Principal", listOf(opp("e4"), stu("e5"), opp("Nf3"), stu("Nc6")))
        val s = session(pack(lines = listOf(line), side = PackSide.BLACK)).also { it.acknowledgeIntro() }
        assertEquals("e5", s.lineMove?.let { ChessGame.fromFen(s.fen).san(it) })
        assertEquals("e2" to "e4", s.lastOpponentMove)
    }

    @Test fun middlegameThemeStartsFromItsFen() {
        val fen = "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 3 3"
        val line = PackLine("tema", "Tema", listOf(stu("Nf6"), opp("Ng5")), startFen = fen)
        val p = pack(lines = listOf(line), side = PackSide.BLACK, phase = PackPhase.MIDDLEGAME)
        val s = session(p).also { it.acknowledgeIntro() }
        assertEquals(fen, s.fen)
        assertEquals("g8" to "f6", s.hintArrow)
        assertEquals(TrainingTrack.MIDDLEGAME, TrainingTrack.of(p.phase))
    }

    @Test fun illegalMoveChangesNothing() {
        val s = session().also { it.acknowledgeIntro() }
        assertIs<TrainingAnswer.Illegal>(s.play(Move("e2", "e5")))
        assertEquals(0, s.progress.done)
    }

    @Test fun packWithAnIllegalMoveCannotBeTrained() {
        assertNull(TrainingSession.of(pack(lines = listOf(PackLine("x", "X", listOf(stu("e5")))))))
    }

    @Test fun tracksMapToTheR2Folders() {
        assertEquals(listOf("openings", "middlegame", "endgames"), TrainingTrack.entries.map { it.folder })
        assertEquals(TrainingTrack.ENDGAMES, TrainingTrack.of(PackPhase.ENDGAME))
    }
}
