package app.chesstier.academy.openings

import app.chesstier.chess.Move
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun ficha(pgn: String, variations: List<FichaLine> = emptyList(), side: FichaSide = FichaSide.WHITE) =
    Ficha("t", "C50", "Italiana", side, 1, 2, pgn, "why", listOf("p"), listOf("p"), "s", variations)

private const val MAIN = "e4 e5 Nf3 Nc6 Bc4"
private val MAIN_UCI = listOf("e2e4", "g1f3", "f1c4")
private fun mv(uci: String) = Move(uci.substring(0, 2), uci.substring(2, 4))

class LineDrillTest {
    private fun drill(variations: List<FichaLine> = emptyList()) =
        assertNotNull(LineDrill.of(ficha(MAIN, variations), Random(1))).also { it.start() }

    private fun LineDrill.cleanRun() = MAIN_UCI.forEach { assertEquals(DrillStep.Right, play(mv(it))) }
    private fun LineDrill.answerCard() = assertEquals(DrillStep.Right, play(assertNotNull(lineMove)))
    private fun LineDrill.toCards(): LineDrill { repeat(5) { cleanRun() }; return this }

    @Test fun guidedRunShowsAnArrowToTheLineMove() {
        val d = drill()
        assertEquals(DrillStage.GUIDED, d.stage)
        assertEquals("e2" to "e4", d.hintArrow)
    }

    @Test fun cleanRunsWalkGuidedThenArrowsThenThreeBlindRuns() {
        val d = drill()
        d.cleanRun(); assertEquals(DrillStage.ARROWS, d.stage); assertEquals("e2" to "e4", d.hintArrow)
        d.cleanRun(); assertEquals(DrillStage.LINEAR, d.stage); assertNull(d.hintArrow); assertEquals(3, d.linearRunsLeft)
        d.cleanRun(); assertEquals(2, d.linearRunsLeft)
        d.cleanRun(); d.cleanRun()
        assertEquals(DrillStage.CARDS, d.stage)
    }

    @Test fun wrongMoveShowsTheArrowAndAnErrorRunRestartsTheStage() {
        val d = drill().also { it.cleanRun(); it.cleanRun() }
        assertEquals(DrillStep.Wrong("e4"), d.play(mv("d2d4")))
        assertEquals("e2" to "e4", d.hintArrow)
        MAIN_UCI.forEach { d.play(mv(it)) } // finishes with an error: does not count
        assertEquals(DrillStage.LINEAR, d.stage)
        assertEquals(3, d.linearRunsLeft)
        assertNull(d.hintArrow)
        assertEquals(1, d.unaidedErrors)
    }

    @Test fun cardsGoGreenOneByOne() {
        val d = drill().toCards()
        assertEquals(3, d.cardsTotal)
        d.answerCard(); assertEquals(1, d.cardsGreen)
        d.answerCard(); d.answerCard()
        assertEquals(DrillStage.DONE, d.stage)
    }

    @Test fun wrongCardTurnsRedAndComesBackUntilGreen() {
        val d = drill().toCards()
        val first = d.fen
        assertTrue(d.play(mv("a2a3")) is DrillStep.Wrong)
        assertTrue(d.cardRed)
        assertEquals(0, d.cardsGreen)
        d.answerCard() // the next card is the second position
        assertEquals(1, d.cardsGreen)
        d.answerCard() // third
        assertEquals(first, d.fen) // the red card is back
        assertTrue(!d.cardRed)
        d.answerCard()
        assertEquals(DrillStage.DONE, d.stage)
        assertEquals(1, d.unaidedErrors)
    }

    @Test fun variationsFeedARandomCardPhaseAfterTheLineCards() {
        val d = drill(listOf(FichaLine("v", "e4 e5 Nf3 Nf6 Nxe5", "idea"))).toCards()
        repeat(3) { d.answerCard() }
        assertEquals(DrillStage.RANDOM_CARDS, d.stage)
        assertEquals(4, d.cardsTotal)
        repeat(4) { d.answerCard() }
        assertEquals(DrillStage.DONE, d.stage)
    }

    @Test fun blackPlayerStartsAfterTheAppOpens() {
        val d = assertNotNull(LineDrill.of(ficha(MAIN, side = FichaSide.BLACK), Random(1))).also { it.start() }
        assertEquals("e7" to "e5", d.hintArrow)
    }

    @Test fun unplayableFichaGivesNoDrill() {
        assertNull(LineDrill.of(ficha("e4 e4"), Random(1)))
    }

    @Test fun completionCanBeClaimedOnlyOnceAndOnlyWhenDone() {
        val d = drill()
        assertEquals(false, d.claimCompletion())
        d.toCards()
        assertEquals(false, d.claimCompletion())
        repeat(3) { d.answerCard() }
        assertEquals(DrillStage.DONE, d.stage)
        assertEquals(true, d.claimCompletion())
        assertEquals(false, d.claimCompletion())
    }

    @Test fun cardsLeftCountsDownAndWrongCardStaysInThePile() {
        val d = drill().toCards()
        assertEquals(3, d.cardsLeft)
        d.play(mv("a2a3")); assertEquals(3, d.cardsLeft)
        d.answerCard(); assertEquals(2, d.cardsLeft)
    }
}
