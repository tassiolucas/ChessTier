package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.replayMoves
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.coach.reaction.Expression
import app.chesstier.coach.reaction.ReactionDriver
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.MoveInsight
import app.chesstier.coach.writer.VoiceClip
import app.chesstier.coach.writer.VoiceLine
import app.chesstier.platform.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.TestCoroutineScheduler
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Cenários do #622 pelo relojoeiro, com lances de posições reais (achados do QA no PR #624). */
@OptIn(ExperimentalCoroutinesApi::class)
class ReactionScenarioTest {
    private fun real(line: String, quality: MoveQuality = MoveQuality.GOOD, isPlayer: Boolean = true): MoveInsight {
        val moves = line.split(' ')
        val before = requireNotNull(replayMoves(moves.dropLast(1))) { "linha ilegal: $line" }.game.fen()
        return InsightBuilder.build(before, moves.last(), isPlayer = isPlayer, quality = quality, movesUci = moves)
    }

    private class Harness(scheduler: TestCoroutineScheduler) {
        val seen = mutableListOf<Expression>()
        val driver = ReactionDriver(TimeSource { scheduler.currentTime }, scope = TestScope(scheduler), publish = { seen += it })
        val last get() = seen.lastOrNull() ?: Expression.NEUTRAL
    }

    private fun spec(i: MoveInsight, intent: Intent = Intent.WARN, event: CommentaryEvent? = null) =
        UtteranceSpec(intent, insight = i, event = event)

    @Test
    fun theGraveErrorBeatsTheEngineThinkingDuringTheWholeComment() = runTest {
        val h = Harness(testScheduler)
        // 4.Bxf7+?? (bispo de graça): o motor já pensa quando a análise e a fala chegam, segundos depois do lance.
        val blunder = real("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 c4f7", MoveQuality.BLUNDER)
        h.driver.onThinking(true)
        h.driver.onMove(blunder)
        runCurrent()
        advanceTimeBy(4_000) // análise + voz demoram mais que a reação do lance
        h.driver.onUtterance(spec(blunder), null)
        runCurrent()
        assertEquals(Expression.WORRIED, h.last)
        advanceTimeBy(4_000) // o comentário e a revisão ainda falam
        assertEquals(Expression.WORRIED, h.last)
        advanceTimeBy(5_000) // acabou, o motor ainda pensa
        assertEquals(Expression.THINKING, h.last)
    }

    /**
     * #647: fluxo do momento de ensino. O jogador joga g4?? (mate em 1), o motor "pensa" (a vez é da Sarah), a análise e a fala TEACH
     * chegam segundos depois (a tag de voz é "thoughtful") e o painel fica aberto até o jogador responder: o motor está parado.
     */
    @Test
    fun theTeachingMomentKeepsTheWorryAndNeverShowsThinkingWhileOpen() = runTest {
        val h = Harness(testScheduler)
        val blunder = real("f2f3 e7e5 g2g4", MoveQuality.BLUNDER)
        val teach = spec(blunder, Intent.TEACH)
        val line = VoiceLine(listOf(VoiceClip("ENSINO.erro.1", "Posso te mostrar uma coisa?", tag = "thoughtful")))
        h.driver.onThinking(true)
        h.driver.onMove(blunder)
        runCurrent()
        assertEquals(Expression.WORRIED, h.last)
        advanceTimeBy(3_000) // análise + voz
        h.driver.onUtterance(teach, line)
        h.driver.onTeaching(true) // o painel abre; o relógio e o motor pausam
        runCurrent()
        assertEquals(Expression.WORRIED, h.last)
        advanceTimeBy(4_000) // o comentário ainda fala
        assertEquals(Expression.WORRIED, h.last)
        advanceTimeBy(30_000) // o jogador lê o painel
        assertTrue(Expression.THINKING !in h.seen.drop(1), "pensando durante o painel: ${h.seen}")
        h.driver.onTeaching(false)
        runCurrent()
        advanceTimeBy(2_000) // seguiu jogando: o motor volta a pensar
        assertEquals(Expression.THINKING, h.last)
    }

    @Test
    fun theUndoIsWelcomingEvenAfterAGraveError() = runTest {
        val h = Harness(testScheduler)
        val blunder = real("e2e4 e7e5 g1f3 b8c6 f1c4 g8f6 c4f7", MoveQuality.BLUNDER)
        h.driver.onMove(blunder)
        runCurrent()
        advanceTimeBy(3_000)
        h.driver.onUtterance(UtteranceSpec(Intent.TAKEBACK), null)
        runCurrent()
        assertEquals(Expression.WELCOMING, h.last)
    }

    @Test
    fun theTacticOfThePlayerIsSurpriseThenCelebration() = runTest {
        val h = Harness(testScheduler)
        // Mate do pastor: 4.Qxf7# (a tática mais forte do jogador, T1).
        val fork = real("e2e4 e7e5 d1h5 b8c6 f1c4 g8f6 h5f7")
        assertTrue(fork.concepts.any { it.concept == Concept.CHECKMATE }, "mate: ${fork.concepts.map { it.concept }}")
        val director = CommentaryDirector(CoachVoice(), random = Random(1))
        val said = assertNotNull(director.onMove(fork, analysed = true))
        assertEquals(CommentaryEvent.T1, said.event)
        h.driver.onUtterance(said, null)
        runCurrent()
        assertEquals(Expression.SURPRISED, h.last)
        advanceTimeBy(1_300)
        assertEquals(Expression.CELEBRATING, h.last)
    }

    @Test
    fun theLoosePieceTakenByThePlayerMakesHerAngry() = runTest {
        val h = Harness(testScheduler)
        // 1.e4 Nf6 2.Nc3 Nxe4?? 3.Nxe4: a Sarah (pretas) deixou o cavalo solto e o jogador pegou.
        val taken = real("e2e4 g8f6 b1c3 f6e4 c3e4")
        assertTrue(taken.concepts.any { it.concept == Concept.CAPTURES_HANGING })
        h.driver.onMove(taken)
        runCurrent()
        assertEquals(Expression.ANGRY, h.last)
        advanceTimeBy(10_000)
        assertEquals(Expression.NEUTRAL, h.last)
    }
}
