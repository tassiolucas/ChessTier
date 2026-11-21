package app.chesstier.training.session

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

private fun stu(san: String) = PackMove(san, "Porque $san ajuda.", "Plano.", listOf("centro"), "Ele responde.")
private val PACK = TrainingPack(
    1, "t", "Linha", PackPhase.OPENING, 800, 1400, PackSide.WHITE, PackIntro("Por quê.", null),
    listOf(PackLine("p", "Principal", listOf(stu("e4"), PackMove("e5"), stu("Nf3"), PackMove("Nc6"), stu("Bc4")))), eco = "C50",
)
private val LINE = listOf("e2" to "e4", "g1" to "f3", "f1" to "c4")

/** The flow on the first card of the pile: three cards, every one in "No monte". */
private fun onPile(): TrainingFlow {
    val f = TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK))).also { it.start() }
    repeat(3) { LINE.forEach { (a, b) -> f.play(a, b); while (f.settling != null) f.settled() } }
    assertIs<TrainingView.Card>(f.view())
    return f
}

class CardMotionTest {
    @Test fun pileDrawsOneLayerPerCardUpToAMaximum() {
        assertEquals(listOf(0, 1, 2, 3, 4, 4, 4), listOf(0, 1, 2, 3, 4, 5, 40).map(PileLayers::of))
        assertEquals(0, PileLayers.of(-1))
    }

    @Test fun theMainPileCountsTheCardsBehindTheOneOnTheTable() {
        val f = onPile()
        assertEquals(2, assertIs<TrainingView.Card>(f.view()).behind)
        f.play("e2", "e4"); f.settled()
        assertEquals(1, assertIs<TrainingView.Card>(f.view()).behind)
    }

    @Test fun aSolvedCardFliesOutAndTheCountersAlreadyShowItInTheHead() {
        val f = onPile()
        f.play("e2", "e4")
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(CardExit.SOLVED, s.settle.exit)
        assertEquals(1, s.counts[PileSlot.IN_HEAD]); assertEquals(2, s.queued)
    }

    @Test fun aCardSolvedAfterAMissStillGoesBackToTheBottom() {
        val f = onPile()
        f.play("d2", "d4")
        assertNotNull(assertIs<TrainingView.Card>(f.view()).back) // the back shows, the front never did
        f.play("e2", "e4")
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(CardExit.SENT_BACK, s.settle.exit)
        assertEquals(1, s.counts[PileSlot.COMING_BACK]); assertEquals(0, s.counts[PileSlot.IN_HEAD])
    }

    @Test fun aCardSolvedAfterAMissStillShowsTheCheckAndTheGreenFrame() {
        val f = onPile()
        f.play("d2", "d4"); f.play("e2", "e4")
        val exit = assertNotNull(assertIs<TrainingView.Settling>(f.view()).settle.exit)
        assertEquals(CardExit.SENT_BACK, exit)
        assertEquals(ExitLook(check = true, greenFrame = true, behindStack = true), exit.look)
    }

    @Test fun aSolvedCardShowsTheCheckAndFliesOverTheTable() {
        val f = onPile(); f.play("e2", "e4")
        val exit = assertNotNull(assertIs<TrainingView.Settling>(f.view()).settle.exit)
        assertEquals(ExitLook(check = true, greenFrame = true, behindStack = false), exit.look)
    }

    @Test fun theBackOnlyAppearsAfterAMissOrHelp() {
        val f = onPile()
        assertNull(assertIs<TrainingView.Card>(f.view()).back)
        f.askForHelp()
        val back = assertNotNull(assertIs<TrainingView.Card>(f.view()).back)
        assertEquals("e4", back.why.san)
        assertEquals(true, f.acceptsMoves) // still needs the right move to go on
    }

    @Test fun reducedMotionKeepsTheExit() {
        val f = onPile(); f.play("e2", "e4")
        assertEquals(CardExit.SOLVED, assertIs<TrainingView.Settling>(f.view()).settle.forMotion(true).exit)
    }

    @Test fun runsHaveNoExit() {
        val f = TrainingFlow(PACK, assertNotNull(TrainingSession.of(PACK))).also { it.start() }
        f.play("e2", "e4")
        assertNull(assertIs<TrainingView.Settling>(f.view()).settle.exit)
    }
}

class UpcomingCardsTest {
    @Test fun theTableCardHasTheNextTwoLoadedUnderIt() {
        val v = assertIs<TrainingView.Card>(onPile().view())
        assertEquals(2, v.upcoming.size)
        assertEquals(v.behind, v.upcoming.size) // three cards: two behind, both loaded
        assertEquals(2, v.upcoming.map { it.fen }.distinct().size)
    }

    @Test fun afterASolveTheNextIsOnTopOfTheFollowingAndThePileShrinks() {
        val f = onPile()
        val before = assertIs<TrainingView.Card>(f.view()).upcoming
        f.play("e2", "e4")
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(before, s.upcoming) // top = next, then the following
        assertEquals(2, s.queued)
        f.settled()
        val now = assertIs<TrainingView.Card>(f.view())
        assertEquals(before.drop(1), now.upcoming)
        assertEquals(before.first().fen, now.fen)
    }

    @Test fun aMissedCardGoesToTheBottomAndTheNextIsAlreadyUnder() {
        val f = onPile()
        val before = assertIs<TrainingView.Card>(f.view()).upcoming
        f.play("d2", "d4"); f.play("e2", "e4")
        val s = assertIs<TrainingView.Settling>(f.view())
        assertEquals(CardExit.SENT_BACK, s.settle.exit)
        assertEquals(before.first().fen, s.upcoming.first().fen)
    }

    @Test fun lastCardHasNothingUnder() {
        val f = onPile()
        repeat(2) { assertIs<TrainingView.Card>(f.view()); f.play(if (it == 0) "e2" else "g1", if (it == 0) "e4" else "f3"); f.settled() }
        assertEquals(emptyList(), assertIs<TrainingView.Card>(f.view()).upcoming)
    }
}
