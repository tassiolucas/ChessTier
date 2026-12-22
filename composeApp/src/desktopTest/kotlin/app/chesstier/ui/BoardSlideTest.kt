package app.chesstier.ui

import app.chesstier.MoveHighlight
import kotlin.test.Test
import kotlin.test.assertEquals

class BoardSlideTest {
    private val start = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR"
    private val afterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR"
    private val afterE5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR"

    private fun grid(placement: String): List<List<Char?>> =
        placement.split('/').map { row -> row.flatMap { c -> if (c.isDigit()) List(c.digitToInt()) { null } else listOf(c) } }

    @Test
    fun opponentReplyIsPlannedAsASlideFromOriginToDestination() {
        val (slides, fades) = diffMoves(grid(afterE4), grid(afterE5))
        assertEquals(listOf(Slide('p', "e7", "e5")), slides)
        assertEquals(emptyList(), fades)
    }

    @Test
    fun firstFrameOfANewMoveStartsAtTheOrigin() {
        val plan = Any()
        // The plan exists but its animation has not started: the old progress (1f) must not leak.
        assertEquals(0f, slideProgressFor(plan, started = null, value = 1f))
        assertEquals(0f, slideProgressFor(plan, started = Any(), value = 1f))
    }

    @Test
    fun runningAnimationReportsItsProgress() {
        val plan = Any()
        assertEquals(0.4f, slideProgressFor(plan, started = plan, value = 0.4f))
    }

    // AC-ANI-08 (#924): highlight and arrows share the guard of the slide, so a new move never flashes the old final value.
    @Test
    fun highlightOfANewMoveStartsInvisibleUntilItsAnimationStarts() {
        val highlight = MoveHighlight("b2", "b3", awaitingBoard = false)
        assertEquals(0f, animationProgressFor(highlight, started = null, value = 1f))
        assertEquals(0f, animationProgressFor(highlight, started = MoveHighlight("e2", "e3", awaitingBoard = false), value = 1f))
    }

    @Test
    fun equalHighlightRebuiltByRecompositionKeepsItsProgress() {
        val started = MoveHighlight("b2", "b3", awaitingBoard = false)
        assertEquals(0.6f, animationProgressFor(MoveHighlight("b2", "b3", awaitingBoard = false), started, value = 0.6f))
    }
}
