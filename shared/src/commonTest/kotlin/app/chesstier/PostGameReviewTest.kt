package app.chesstier

import kotlin.random.Random
import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MaterialAnalysisEngine
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.board.MockChessnutBoard
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.director.TeachMode
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.PlayerColor
import app.chesstier.review.KeyMomentPicker
import app.chesstier.review.PostGameSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Análise sintética: só importam ply, quem jogou e as chances de vitória. */
private fun ma(ply: Int, san: String, winBefore: Double, winAfter: Double, best: String? = null): MoveAnalysis {
    val pa = PositionAnalysis(ChessGame.STARTING_FEN, listOf(Line(Eval(cp = 0), listOf("e2e4"))), 10)
    return MoveAnalysis(
        ply = ply, fenBefore = ChessGame.STARTING_FEN, fenAfter = ChessGame.STARTING_FEN, uci = "e2e4", san = san,
        mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK, before = pa, after = pa,
        winPctBefore = winBefore, winPctAfter = winAfter,
        quality = if (winBefore - winAfter >= 30) MoveQuality.BLUNDER else MoveQuality.GOOD,
        bestUci = best?.let { "d2d4" }, bestSan = best,
    )
}

class KeyMomentPickerTest {
    private val game = listOf(
        ma(1, "e4", 50.0, 52.0),
        ma(2, "e5", 48.0, 47.0),
        ma(3, "Qh5", 53.0, 50.0),
        ma(4, "Nc6", 50.0, 50.0),
        ma(5, "Bc4", 50.0, 52.0),
        ma(6, "Nf6??", 48.0, 5.0),   // oponente (pretas) erra: jogador sobe ~43
        ma(7, "Qxf7#", 95.0, 100.0),
        ma(8, "a6", 50.0, 50.0),
        ma(9, "Qg4??", 80.0, 30.0, best = "Nf3"), // jogador erra: cai 50
        ma(10, "Bxg4", 70.0, 72.0),
    )

    @Test
    fun picksBiggestSwingsWithoutNeighboursInOrder() {
        val moments = KeyMomentPicker.pick(game, emptyList(), Side.WHITE, n = 3)
        assertEquals(listOf(6, 9), moments.map { it.ply }, "só os lances com variação ≥ 8 p.p., sem vizinhos")
        assertTrue(moments.first { it.ply == 6 }.delta > 40)
        assertTrue(moments.first { it.ply == 9 }.delta < -40)
    }

    @Test
    fun summaryCitesTheTurningPoint() {
        val moments = KeyMomentPicker.pick(game, emptyList(), Side.WHITE)
        val turning = assertNotNull(KeyMomentPicker.turningPoint(moments))
        assertEquals(9, turning.ply)
        val text = PostGameSummary.write(0.0, "xeque-mate", moments, emptyList())
        assertTrue(text.contains("5. Qg4??") && text.contains("Nf3 era melhor"), text)
        assertTrue(text.split(". ").size in 2..6)
        assertTrue(moments.first { it.ply == 9 }.line.contains("Nf3"))
    }
}

private class Mater : ChessEngine {
    private val q = ArrayDeque(listOf("e7e5", "d8h4"))
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class FacadeReviewTest {
    @Test
    fun finishedGameIsSummarizedSavedAndReviewable() = runTest {
        // Tempo real: o fim de partida espera as análises com timeout, que o tempo virtual pularia.
        withContext(Dispatchers.Default) { finishedGameScenario() }
    }

    private suspend fun finishedGameScenario() {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine())
        facade.setTeachMode(TeachMode.NEVER)
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("f2f3")
        facade.simulateUci("g2g4") // ...Qh4#
        assertFalse(facade.gameActive.value)
        val review = assertNotNull(facade.lastReview.value)
        assertTrue(review.summary.startsWith("Dessa vez a partida foi minha"), review.summary)
        assertTrue(review.moments.any { it.ply == 4 || it.ply == 3 }, "lances: ${review.moments.map { it.ply }}")
        val record = facade.recentGames.value.first()
        assertEquals(review.summary, record.summary)
        assertEquals(review.moments, record.keyMoments)
        assertTrue(record.analysisJson.startsWith("["))

        assertTrue(facade.openReview(record))
        val state = assertNotNull(facade.review.value)
        assertEquals(0, state.index)
        assertTrue(state.arrows.isNotEmpty())
        assertEquals(ChessGame.fromFen(state.moment.fenBefore).placement, state.placement)
        facade.reviewStep(+1)
        facade.closeReview()
        assertEquals(null, facade.review.value)
    }
}

private class Pastor : ChessEngine {
    private val q = ArrayDeque(listOf("e7e5", "b8c6", "g8f6"))
    override suspend fun start(settings: EngineSettings) {}
    override suspend fun stop() {}
    override suspend fun bestMove(game: ChessGame): Move = Move.fromUci(q.removeFirst())!!
    override suspend fun analyse(game: ChessGame, depth: Int) = EngineAnalysis(null, emptyList())
}

class FacadeGameOverMemoryTest {
    private suspend fun playPastor(facade: TrainingFacade) {
        facade.startGame(PlayerColor.WHITE)
        listOf("e2e4", "d1h5", "f1c4", "h5f7").forEach { facade.simulateUci(it) }
    }

    @Test
    fun gameOverFeedsStatsAndProfileWithTheRecurringMistake() = runTest {
        withContext(Dispatchers.Default) {
            val repo = app.chesstier.data.LocalProgressRepository(app.chesstier.data.InMemoryKeyValueStore())
            repeat(2) {
                val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Pastor(), analyst = MaterialAnalysisEngine(), progress = repo)
                facade.setTeachMode(TeachMode.NEVER)
                playPastor(facade)
                assertFalse(facade.gameActive.value)
            }
            val stats = repo.getStats()
            assertEquals(2, stats.conceptStats["early_queen"]?.totalMisses)
            assertTrue("early_queen" in repo.getProfile().recurringMistakes, "perfil: ${repo.getProfile().recurringMistakes}")
        }
    }

    @Test
    fun gameOverSpeaksTheImprovementWhenTheMistakeStaysAway() = runTest {
        withContext(Dispatchers.Default) {
            val repo = app.chesstier.data.LocalProgressRepository(app.chesstier.data.InMemoryKeyValueStore())
            fun hit(c: app.chesstier.insight.Concept) = app.chesstier.insight.MoveInsight(
                3, Side.WHITE, true, app.chesstier.insight.PieceType.QUEEN, "d1", "h5", "Qh5", MoveQuality.GOOD,
                listOf(app.chesstier.insight.ConceptHit(c, listOf("h5"))), emptyList(), null, app.chesstier.coach.CoachPhase.OPENING,
            )
            var stats = app.chesstier.memory.PlayerStats()
            repeat(2) { stats = app.chesstier.memory.StatsUpdater.apply(stats, listOf(hit(app.chesstier.insight.Concept.EARLY_QUEEN)), null, 0.0).stats }
            repeat(2) { stats = app.chesstier.memory.StatsUpdater.apply(stats, listOf(hit(app.chesstier.insight.Concept.CASTLES)), null, 0.0).stats }
            repo.saveStats(stats)
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(), progress = repo)
            facade.setTeachMode(TeachMode.NEVER)
            val spoken = kotlinx.coroutines.channels.Channel<app.chesstier.coach.director.UtteranceSpec>(kotlinx.coroutines.channels.Channel.UNLIMITED)
            // UNDISPATCHED: a inscrição no fluxo já está ativa antes de qualquer lance ou game_over.
            val job = kotlinx.coroutines.CoroutineScope(Dispatchers.Default).launch(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) {
                facade.utterances.collect { spoken.trySend(it) }
            }
            facade.startGame(PlayerColor.WHITE)
            facade.simulateUci("f2f3")
            facade.simulateUci("g2g4") // ...Qh4#
            var improvement: app.chesstier.coach.director.UtteranceSpec? = null
            kotlinx.coroutines.withTimeout(10_000) {
                while (true) {
                    val next = spoken.receive()
                    if (next.intent == app.chesstier.coach.director.Intent.IMPROVEMENT) { improvement = next; break }
                }
            }
            job.cancel()
            assertEquals(app.chesstier.insight.Concept.EARLY_QUEEN, improvement?.focus?.concept)
        }
    }
}
