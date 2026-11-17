package app.chesstier

import app.chesstier.ui.BoardInteraction
import app.chesstier.ui.boardInput
import app.chesstier.ui.swapInteraction
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** #64: during "sit in my seat" the board takes the opponent's move on screen and hands it to the facade. */
class SwapInteractionTest {
    // After 1.e3 e6 2.Qh5 a6 3.Qxh7??: Black to move, Rxh7 wins the queen.
    private val fen = "rnbqkbnr/1ppp1ppQ/p3p3/8/8/4P3/PPPP1PPP/RNB1KBNR b KQkq - 0 3"

    @Test
    fun movesOfTheSideToMoveAreOffered() {
        val input = assertNotNull(swapInteraction(fen, onMove = {}, onPromotion = { _, _, _ -> }))
        assertTrue(input.canPick("h8"))
        assertTrue("h7" in input.targetsFrom("h8"))
        assertFalse(input.canPick("e3"))
    }

    @Test
    fun aMoveOnTheBoardReachesTheFacadeAsUci() {
        val sent = mutableListOf<String>()
        val input = assertNotNull(swapInteraction(fen, onMove = { sent += it }, onPromotion = { _, _, _ -> }))
        input.onMove("h8", "h7")
        assertEquals(listOf("h8h7"), sent)
    }

    @Test
    fun badFenOffersNothing() {
        assertNull(swapInteraction("not a fen", onMove = {}, onPromotion = { _, _, _ -> }))
    }

    private val play = BoardInteraction({ true }, { emptySet() }, { _, _ -> })
    private val swap = BoardInteraction({ true }, { emptySet() }, { _, _ -> })

    @Test
    fun theChallengeBoardWorksWhileTheTeachingMomentIsStillOpen() {
        assertEquals(swap, boardInput(play, swap, swapOpen = true, teaching = true, reviewing = false, askingThreat = false))
    }

    @Test
    fun teachingReviewAndThreatQuestionStillSilenceTheBoardWithoutTheChallenge() {
        assertNull(boardInput(play, swap, swapOpen = false, teaching = true, reviewing = false, askingThreat = false))
        assertNull(boardInput(play, swap, swapOpen = false, teaching = false, reviewing = true, askingThreat = false))
        assertNull(boardInput(play, swap, swapOpen = false, teaching = false, reviewing = false, askingThreat = true))
        assertEquals(play, boardInput(play, swap, swapOpen = false, teaching = false, reviewing = false, askingThreat = false))
    }
}
