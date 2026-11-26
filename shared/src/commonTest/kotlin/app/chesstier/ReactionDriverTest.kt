package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.Side
import app.chesstier.coach.CoachPhase
import app.chesstier.coach.reaction.Expression
import app.chesstier.coach.reaction.ReactionDriver
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** O relojoeiro (#622): publica a expressão quando ela muda e volta ao neutro sozinho, sem o chamador consultar. */
@OptIn(ExperimentalCoroutinesApi::class)
class ReactionDriverTest {
    private fun blunder() = MoveInsight(
        ply = 7, mover = Side.WHITE, isPlayer = true, piece = PieceType.KNIGHT, from = "g1", to = "f3", san = "Nf3",
        quality = MoveQuality.BLUNDER, concepts = emptyList(), missed = emptyList(), refutation = null, phase = CoachPhase.MIDDLEGAME,
    )

    @Test
    fun publishesTheReactionAndReturnsToNeutralByItself() = runTest {
        val seen = mutableListOf<Expression>()
        val driver = ReactionDriver(TimeSource { testScheduler.currentTime }, scope = TestScope(testScheduler), publish = { seen += it })
        driver.onMove(blunder())
        runCurrent()
        assertEquals(listOf(Expression.WORRIED), seen)
        advanceTimeBy(10_000)
        assertEquals(listOf(Expression.WORRIED, Expression.NEUTRAL), seen)
    }

    /** #647: when the panel opens the face is already out of "pensando": opening the panel waits for the published face, no runCurrent in between. */
    @Test
    fun theFaceLeavesThinkingBeforeTheTeachingPanelOpens() = runTest {
        val seen = mutableListOf<Expression>()
        val driver = ReactionDriver(TimeSource { testScheduler.currentTime }, scope = TestScope(testScheduler), publish = { seen += it })
        driver.onThinking(true)
        runCurrent()
        assertEquals(Expression.THINKING, seen.last())
        driver.onTeaching(true) // returns only when the pause is applied: the caller opens the panel right after
        assertEquals(Expression.NEUTRAL, seen.last(), "first frame of the panel: $seen")
    }

    @Test
    fun thinkingThatEndsBeforeTheMinimumHoldIsReleasedByTheTicker() = runTest {
        val seen = mutableListOf<Expression>()
        val driver = ReactionDriver(TimeSource { testScheduler.currentTime }, scope = TestScope(testScheduler), publish = { seen += it })
        driver.onThinking(true)
        runCurrent()
        advanceTimeBy(500)
        driver.onThinking(false)
        runCurrent()
        assertEquals(listOf(Expression.THINKING), seen) // 500 ms: ainda dentro do 1,2 s mínimo
        advanceTimeBy(1_000)
        assertEquals(listOf(Expression.THINKING, Expression.NEUTRAL), seen) // o relojoeiro solta o rosto sozinho
    }
}
