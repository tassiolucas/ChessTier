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
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachMode
import app.chesstier.review.GameReview
import app.chesstier.review.KeyMoment
import app.chesstier.engine.ChessEngine
import app.chesstier.engine.EngineAnalysis
import app.chesstier.engine.EngineSettings
import app.chesstier.game.GameLoop
import app.chesstier.game.GameOutcome
import app.chesstier.game.PlayerColor
import app.chesstier.coach.CoachPhase
import app.chesstier.insight.Concept
import app.chesstier.insight.ConceptHit
import app.chesstier.insight.MoveInsight
import app.chesstier.insight.PieceType
import app.chesstier.review.KeyMomentPicker
import app.chesstier.review.PostGameSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Análise sintética: só importam ply, quem jogou e as chances de vitória. */
private fun ma(
    ply: Int, san: String, winBefore: Double, winAfter: Double, best: String? = null,
    fen: String = ChessGame.STARTING_FEN, uci: String = "e2e4", bestUci: String = "d2d4",
): MoveAnalysis {
    val pa = PositionAnalysis(ChessGame.STARTING_FEN, listOf(Line(Eval(cp = 0), listOf("e2e4"))), 10)
    return MoveAnalysis(
        ply = ply, fenBefore = fen, fenAfter = fen, uci = uci, san = san,
        mover = if (ply % 2 == 1) Side.WHITE else Side.BLACK, before = pa, after = pa,
        winPctBefore = winBefore, winPctAfter = winAfter,
        quality = if (winBefore - winAfter >= 30) MoveQuality.BLUNDER else MoveQuality.GOOD,
        bestUci = best?.let { bestUci }, bestSan = best,
    )
}

private const val AFTER_E3_E5 = "rnbqkbnr/pppp1ppp/8/4p3/8/4P3/PPPP1PPP/RNBQKBNR w KQkq - 0 2"
private const val AFTER_F3_E5 = "rnbqkbnr/pppp1ppp/8/4p3/8/5P2/PPPPP1PP/RNBQKBNR w KQkq - 0 2"
private const val AFTER_G4 = "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 2"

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
        ma(9, "Qg4??", 80.0, 30.0, best = "Nf3", fen = AFTER_E3_E5, uci = "d1g4", bestUci = "g1f3"), // jogador erra: cai 50
        ma(10, "Bxg4", 70.0, 72.0),
    )

    @Test
    fun picksOnlyThePlayersBiggestSwingsInOrder() {
        // AC-REV-11: o erro do adversário (ply 6, que subiu ~43 para o jogador) não é lance-chave; só o lance do jogador entra.
        val moments = KeyMomentPicker.pick(game, emptyList(), Side.WHITE, n = 3)
        assertEquals(listOf(9), moments.map { it.ply }, "só lance do jogador com variação ≥ 8 p.p.")
        assertTrue(moments.first { it.ply == 9 }.delta < -40)
    }

    @Test
    fun opponentMistakeIsNeverAKeyMomentOfTheirs() {
        // AC-REV-11: com o jogador de brancas ou de pretas, nenhum lance-chave é do adversário.
        for (side in listOf(Side.WHITE, Side.BLACK)) {
            val moments = KeyMomentPicker.pick(game, emptyList(), side)
            assertTrue(moments.isNotEmpty(), "$side: partida com variação grande tem lance-chave")
            assertTrue(moments.all { it.byPlayer }, "$side: lance do adversário virou lance-chave: ${moments.filterNot { it.byPlayer }.map { it.ply }}")
        }
    }

    private fun opponentSlipInsight() = MoveInsight(
        ply = 2, mover = Side.BLACK, isPlayer = false, piece = PieceType.BISHOP, from = "c8", to = "g4", san = "Bg4",
        quality = MoveQuality.BLUNDER, concepts = listOf(ConceptHit(Concept.HANGS_PIECE, listOf("g4"), listOf(PieceType.BISHOP))),
        missed = emptyList(), refutation = null, phase = CoachPhase.OPENING,
    )

    @Test
    fun missedChanceLandsOnThePlayersNextMoveNotOnTheOpponents() {
        // AC-REV-11: o adversário solta o bispo (ply 2); o jogador não aproveita (ply 3 perde chance e não joga o melhor).
        val played = listOf(
            ma(1, "e4", 50.0, 50.0),
            ma(2, "Bg4", 50.0, 10.0, uci = "c8g4"),                       // adversário erra: +40 para o jogador
            ma(3, "a3", 90.0, 55.0, best = "Nxg4", uci = "a2a3", bestUci = "f3g4"), // jogador deixa passar
        )
        val moments = KeyMomentPicker.pick(played, listOf(opponentSlipInsight()), Side.WHITE)
        assertEquals(listOf(3), moments.map { it.ply }, "só o lance do jogador; o erro do adversário não é lance-chave")
        val chance = assertNotNull(moments.single().missedChance, "o lance seguinte do jogador carrega a chance perdida")
        assertEquals("Bg4", chance.oppSan)
        assertEquals("c8g4", chance.oppUci)
        assertEquals("BISHOP", chance.loosePiece)
    }

    @Test
    fun takenChanceIsNotMissed() {
        // AC-REV-11: se o jogador aproveita o erro (joga o melhor), não há chance perdida.
        val played = listOf(
            ma(1, "e4", 50.0, 50.0),
            ma(2, "Bg4", 50.0, 10.0, uci = "c8g4"),
            ma(3, "Nxg4", 90.0, 97.0, uci = "f3g4"),
        )
        val moments = KeyMomentPicker.pick(played, listOf(opponentSlipInsight()), Side.WHITE)
        assertTrue(moments.all { it.byPlayer })
        assertTrue(moments.all { it.missedChance == null }, "aproveitou o erro: ${moments.map { it.missedChance }}")
    }

    @Test
    fun gameWithOnlyOpponentMistakesStillHasSeizedChanceMoments() {
        // AC-REV-12 (#831): 1.e4 f6 2.d4 g5 3.Dh5#: o jogador nunca erra nem muda a chance, mas puniu os erros do adversário.
        val played = listOf(
            ma(1, "e4", 50.0, 50.0),
            ma(2, "f6", 50.0, 20.0, uci = "f7f6"),                        // adversário erra: +30 para o jogador
            ma(3, "d4", 80.0, 80.0, uci = "d2d4"),                        // jogador mantém, sem perder chance
            ma(4, "g5", 80.0, 5.0, uci = "g7g5"),                         // adversário erra de novo
            ma(5, "Qh5#", 95.0, 100.0, uci = "d1h5"),
        )
        val moments = KeyMomentPicker.pick(played, emptyList(), Side.WHITE)
        assertTrue(moments.isNotEmpty(), "partida só com erro do adversário precisa de revisão")
        assertTrue(moments.all { it.byPlayer })
        val seized = moments.filter { it.seizedChance != null }
        assertEquals(listOf(3, 5), seized.map { it.ply })
        assertEquals("f6", seized.first().seizedChance!!.oppSan)
        assertTrue(moments.all { it.missedChance == null })
    }

    @Test
    fun cleanGameWithNothingHappeningStaysWithoutMoments() {
        val played = listOf(ma(1, "e4", 50.0, 50.0), ma(2, "e5", 50.0, 50.0), ma(3, "Nf3", 50.0, 50.0))
        assertTrue(KeyMomentPicker.pick(played, emptyList(), Side.WHITE).isEmpty())
    }

    @Test
    fun opponentSlipFollowedByAMissedChanceStillCountsWhenSmall() {
        // AC-REV-11: o lance perdido pode ser pequeno (< 8 p.p.): a chance perdida entra mesmo assim, é a lição do pedido.
        val played = listOf(
            ma(1, "e4", 50.0, 50.0),
            ma(2, "Bg4", 50.0, 20.0, uci = "c8g4"),
            ma(3, "a3", 80.0, 74.0, best = "Nxg4", uci = "a2a3", bestUci = "f3g4"),
        )
        val moment = KeyMomentPicker.pick(played, listOf(opponentSlipInsight()), Side.WHITE).single()
        assertEquals(3, moment.ply)
        assertNotNull(moment.missedChance)
    }

    @Test
    fun summarySpecsCarryTheFactsAndTheWriterWritesTheText() {
        val moments = KeyMomentPicker.pick(game, emptyList(), Side.WHITE)
        val turning = assertNotNull(KeyMomentPicker.turningPoint(moments))
        assertEquals(9, turning.ply)
        val specs = PostGameSummary.specs(0.0, "xeque-mate", moments, emptyList())
        assertEquals(listOf(Intent.REVIEW_RESULT, Intent.REVIEW_TURNING), specs.map { it.intent })
        assertEquals("derrota", specs[0].detail)
        assertEquals("por xeque-mate", specs[0].facts["motivo"])
        assertEquals("player", specs[1].detail)
        assertEquals("o lance da dama para g4", specs[1].facts["lance"], "sem a marca ?? e sem o número falado como dígito")
        assertEquals("no seu quinto lance", specs[1].facts["numero"])
        val moment = KeyMomentPicker.specFor(moments.first { it.ply == 9 })
        assertEquals("player_costly", moment.detail)
        assertEquals("cavalo para f3", moment.facts["melhor"])
    }

    @Test
    fun momentSpecPicksTheKeyBySituation() {
        fun km(byPlayer: Boolean, before: Double, after: Double, best: String? = null, missed: List<String> = emptyList(), concepts: List<String> = emptyList()) =
            KeyMoment(3, "Qh5", "d1h5", byPlayer, ChessGame.STARTING_FEN, bestUci = best?.let { "g1f3" }, bestSan = best, quality = "GOOD", playerWinBefore = before, playerWinAfter = after, conceptIds = concepts, missedIds = missed)
        assertEquals("player_gain", KeyMomentPicker.specFor(km(true, 50.0, 70.0)).detail)
        assertEquals("player_missed", KeyMomentPicker.specFor(km(true, 50.0, 20.0, "Nf3", missed = listOf("fork"))).detail)
        assertEquals("player_costly", KeyMomentPicker.specFor(km(true, 50.0, 20.0, "Nf3")).detail)
        assertEquals("player_worse", KeyMomentPicker.specFor(km(true, 50.0, 20.0)).detail)
        assertEquals("opp_slip", KeyMomentPicker.specFor(km(false, 50.0, 80.0)).detail)
        assertEquals("opp_strong", KeyMomentPicker.specFor(km(false, 50.0, 20.0)).detail)
    }

    @Test
    fun shortGameKeepsThePlayersDecisiveMoveBelowTheThreshold() {
        // Mate do louco: nenhum lance chega a 8 p.p. de variação; o lance decisivo do jogador entra, o do adversário (Qh4#) não (AC-REV-11).
        val short = listOf(
            ma(1, "f3", 50.0, 47.0),
            ma(2, "e5", 53.0, 51.0),
            ma(3, "g4", 49.0, 44.0, fen = AFTER_F3_E5, uci = "g2g4"),
            ma(4, "Qh4#", 56.0, 100.0, fen = AFTER_G4, uci = "d8h4"),
        )
        val moments = KeyMomentPicker.pick(short, emptyList(), Side.WHITE)
        assertEquals(listOf(3), moments.map { it.ply }, "só o lance decisivo do jogador")
        // Mesmo formatador do diretor e da linha do tempo: número do lance, não do meio-lance.
        assertEquals(listOf("2. g4"), moments.map { it.label })
        assertEquals("o lance do peão para g4", KeyMomentPicker.specFor(moments[0]).facts["lance"])
        assertEquals("no seu segundo lance", KeyMomentPicker.specFor(moments[0]).facts["numero"])
        assertTrue(short[2].summary().startsWith("2. g4 "), short[2].summary())
        assertTrue(short[3].summary().startsWith("2...Qh4# "), short[3].summary())
    }

    @Test
    fun gameWithNoSwingAtAllHasNoMoments() {
        val flat = listOf(ma(1, "e4", 50.0, 50.0), ma(2, "e5", 50.0, 50.0))
        assertEquals(emptyList(), KeyMomentPicker.pick(flat, emptyList(), Side.WHITE))
    }

    @Test
    fun reviewArrowsUseDistinctColorsForPlayedAndBestMove() {
        val moment = KeyMoment(9, "Qg4", "d1g4", true, AFTER_E3_E5, bestUci = "g1f3", bestSan = "Nf3", quality = "BLUNDER", playerWinBefore = 80.0, playerWinAfter = 30.0)
        val arrows = TrainingFacade.ReviewState(GameReview("", listOf(moment)), 0, PlayerColor.WHITE).arrows
        assertEquals(listOf(ArrowStyle.PLAYED, ArrowStyle.BEST), arrows.map { it.style })
        // O lance bom do jogador também é "jogado": nunca a cor do melhor lance.
        val good = moment.copy(playerWinAfter = 95.0, bestUci = null)
        assertEquals(listOf(ArrowStyle.PLAYED), TrainingFacade.ReviewState(GameReview("", listOf(good)), 0, PlayerColor.WHITE).arrows.map { it.style })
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
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine()).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        facade.setTeachMode(TeachMode.NEVER)
        facade.startGame(PlayerColor.WHITE)
        facade.simulateUci("f2f3")
        facade.simulateUci("g2g4") // ...Qh4#
        assertFalse(facade.gameActive.value)
        val review = assertNotNull(facade.lastReview.value)
        assertTrue(review.summary.isNotBlank(), "o resumo sai pelo redator")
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

        // AC-REV-11: lance-chave do adversário que veio salvo de uma versão antiga não abre na revisão.
        assertTrue(review.moments.all { it.byPlayer }, "lance-chave do adversário na partida nova: ${review.moments.filterNot { it.byPlayer }.map { it.ply }}")
        val legacyOpponent = review.moments.first().copy(ply = 4, byPlayer = false)
        assertTrue(facade.openReview(record.copy(keyMoments = review.moments + legacyOpponent)))
        assertTrue(assertNotNull(facade.review.value).review.moments.all { it.byPlayer })
        facade.closeReview()
        assertFalse(facade.openReview(record.copy(keyMoments = listOf(legacyOpponent))), "só lance do adversário: nada para rever")
        // AC-REV-12 (#831): a tela usa isto para avisar "partida limpa" em vez de um toque sem efeito.
        assertTrue(facade.hasReviewMoments(record))
        assertFalse(facade.hasReviewMoments(record.copy(keyMoments = emptyList())))
        assertFalse(facade.hasReviewMoments(record.copy(keyMoments = listOf(legacyOpponent))))

    }

    @Test
    fun flagFallEndsTheGameWithTheTimeReasonAndSavesTheReview() = runTest {
        withContext(Dispatchers.Default) {
            val store = app.chesstier.data.InMemoryKeyValueStore()
            // Branca (a jogadora) com 300 ms no relogio, na vez dela: a bandeira cai sem lance.
            app.chesstier.data.SessionRepository(store).save(
                app.chesstier.data.ActiveGameSession(movesUci = listOf("e2e4", "e7e5"), clockWhiteMs = 300, clockBlackMs = 500_000),
            )
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(),
                sessions = app.chesstier.data.SessionRepository(store),
            ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
            facade.setTeachMode(TeachMode.NEVER)
            facade.restoreLastSession()
            assertTrue(facade.gameActive.value)
            withTimeout(10_000) { while (!facade.checkFlag()) kotlinx.coroutines.delay(5) }
            assertEquals(GameOutcome("0-1", GameLoop.TIME_REASON), facade.gameOver.value)
            // A revisao e gravada com o desfecho por tempo (o texto vem do redator; o motivo vai como fato, ver abaixo).
            assertNotNull(withTimeout(10_000) { facade.lastReview.first { it != null } })
            assertEquals("0-1", withTimeout(10_000) { facade.recentGames.first { it.isNotEmpty() } }.first().result)
        }
    }

    /** #177 critério 3 (sem AC no livro de aceite): o TEXTO da revisão de uma partida perdida por tempo diz que foi por tempo. */
    @Test
    fun reviewTextOfAGameLostOnTimeSaysItWasOnTime() = runTest {
        withContext(Dispatchers.Default) {
            val store = app.chesstier.data.InMemoryKeyValueStore()
            app.chesstier.data.SessionRepository(store).save(
                app.chesstier.data.ActiveGameSession(movesUci = listOf("e2e4", "e7e5"), clockWhiteMs = 300, clockBlackMs = 500_000),
            )
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(),
                sessions = app.chesstier.data.SessionRepository(store),
            ).also { it.assumePresented("sarah") }
            facade.setTeachMode(TeachMode.NEVER)
            facade.restoreLastSession()
            withTimeout(10_000) { while (!facade.checkFlag()) kotlinx.coroutines.delay(5) }
            val review = withTimeout(10_000) { facade.lastReview.first { it != null } }!!
            assertTrue(Regex("tempo", RegexOption.IGNORE_CASE).containsMatchIn(review.summary), review.summary)
            val saved = withTimeout(10_000) { facade.recentGames.first { it.isNotEmpty() } }.first()
            assertTrue("tempo" in saved.summary.lowercase(), saved.summary)
        }
    }

    /**
     * AC-PAR-05 (#177, QA do emulador em 4321930b): partida perdida por tempo sem nenhum lance do jogador não tem o que revisar,
     * mas a revisão (Início e fim de partida) nunca a chama de "limpa": diz que foi por tempo.
     */
    @Test
    fun acPar05AGameLostOnTimeWithNothingToReviewSaysTimeNotClean() = runTest {
        withContext(Dispatchers.Default) {
            val store = app.chesstier.data.InMemoryKeyValueStore()
            app.chesstier.data.SessionRepository(store).save(
                app.chesstier.data.ActiveGameSession(movesUci = emptyList(), clockWhiteMs = 300, clockBlackMs = 500_000),
            )
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(),
                sessions = app.chesstier.data.SessionRepository(store),
            ).also { it.assumePresented("sarah") }
            facade.setTeachMode(TeachMode.NEVER)
            facade.restoreLastSession()
            withTimeout(10_000) { while (!facade.checkFlag()) kotlinx.coroutines.delay(5) }
            withTimeout(10_000) { facade.lastReview.first { it != null } }
            val saved = withTimeout(10_000) { facade.recentGames.first { it.isNotEmpty() } }.first()
            assertEquals("0-1", saved.result)
            assertFalse(facade.hasReviewMoments(saved))
            val fromSaved = facade.reviewTimeNote(saved)
            assertTrue(fromSaved != null && "tempo" in fromSaved, "partida salva: $fromSaved")
            val fromLast = facade.reviewTimeNote()
            assertTrue(fromLast != null && "tempo" in fromLast, "última partida: $fromLast")
        }
    }

    /**
     * AC-PAR-05 (#177, QA qabox-1 em 383ae697): partida perdida por tempo COM lance-chave. A revisão aberta do histórico
     * (a tela de revisão) mostra "Partida encerrada · 0-1 · tempo esgotado", e o Início também avisa que foi por tempo.
     */
    @Test
    fun acPar05AGameLostOnTimeWithKeyMomentSaysTimeInTheOpenReviewAndOnHome() = runTest {
        withContext(Dispatchers.Default) {
            val store = app.chesstier.data.InMemoryKeyValueStore()
            app.chesstier.data.SessionRepository(store).save(
                app.chesstier.data.ActiveGameSession(movesUci = listOf("e2e4", "e7e5"), clockWhiteMs = 300, clockBlackMs = 500_000),
            )
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(),
                sessions = app.chesstier.data.SessionRepository(store),
            ).also { it.assumePresented("sarah") }
            facade.setTeachMode(TeachMode.NEVER)
            facade.restoreLastSession()
            withTimeout(10_000) { while (!facade.checkFlag()) kotlinx.coroutines.delay(5) }
            val saved = withTimeout(10_000) { facade.recentGames.first { it.isNotEmpty() } }.first()
            assertEquals("0-1", saved.result)
            // O caminho do QA: a partida salva tem lance-chave do jogador; "Revisar partidas" abre a revisão dela.
            val moment = app.chesstier.review.KeyMoment(
                ply = 1, san = "e4", uci = "e2e4", byPlayer = true, fenBefore = ChessGame.STARTING_FEN, bestUci = "d2d4", bestSan = "d4",
                quality = "MISTAKE", playerWinBefore = 50.0, playerWinAfter = 30.0,
            )
            val withMoment = saved.copy(keyMoments = listOf(moment))
            assertTrue(facade.openReview(withMoment))
            assertEquals(GameOutcome("0-1", GameLoop.TIME_REASON), facade.review.value?.outcome)
            val note = facade.reviewTimeNote(withMoment)
            assertTrue(note != null && "perdeu por tempo" in note, "Início: $note")
        }
    }

    /** AC-PAR-05: partida que acabou de outro jeito e não tem lance a revisar continua "limpa" (sem nota de tempo). */
    @Test
    fun acPar05AGameNotEndedOnTimeHasNoTimeNote() {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine())
        assertEquals(null, facade.reviewTimeNote(app.chesstier.data.GameRecord(id = "x", result = "1-0")))
        assertEquals(null, facade.reviewTimeNote())
    }

    @Test
    fun timeNoteCoversLossWinAndInsufficientMaterialAndIgnoresOtherReasons() {
        assertTrue("perdeu por tempo" in PostGameSummary.timeNote(0.0, GameLoop.TIME_REASON)!!)
        assertTrue("venceu por tempo" in PostGameSummary.timeNote(1.0, GameLoop.TIME_REASON)!!)
        assertTrue("empate" in PostGameSummary.timeNote(0.5, GameLoop.TIME_REASON + ", material insuficiente")!!)
        assertEquals(null, PostGameSummary.timeNote(0.0, "xeque-mate"))
    }

    @Test
    fun summarySpecCarriesTheTimeReasonAsAFact() {
        val specs = PostGameSummary.specs(0.0, GameLoop.TIME_REASON, emptyList(), emptyList())
        assertTrue(specs.any { "tempo esgotado" in it.facts.values.joinToString() }, specs.toString())
    }

    @Test
    fun reopeningFromHistorySpeaksSceneWhyAndLessonFromTheCatalogOnACleanFeed() = runTest {
        withContext(Dispatchers.Default) {
            val catalog = app.chesstier.coach.writer.EventCatalog.parse(
                """{"eventos":[{"id":"REV.cena.custou.1","texto":"Esse lance custou caro."},{"id":"REV.porque.geral.1","texto":"O melhor era mais firme."},{"id":"REV.licao.4","texto":"Para levar daqui: olhe a minha resposta."}]}""",
            )
            val facade = TrainingFacade(
                random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(),
                writer = app.chesstier.coach.writer.CatalogWriter(catalog, Random(1)),
            ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
            val moment = KeyMoment(9, "Qg4", "d1g4", true, AFTER_E3_E5, bestUci = "g1f3", bestSan = "Nf3", quality = "BLUNDER", playerWinBefore = 80.0, playerWinAfter = 30.0)
            val record = app.chesstier.data.GameRecord(id = "g", result = "0-1", keyMoments = listOf(moment))
            assertTrue(facade.openReview(record))
            val script = withTimeout(10_000) { facade.reviewScript.first { it.size == 3 } }
            assertEquals(listOf("Esse lance custou caro.", "O melhor era mais firme.", "Para levar daqui: olhe a minha resposta."), script)
            withTimeout(10_000) { facade.coachFeed.first { it.size == 3 } } // o balão entra quando a fala da vez chega, não quando entra na fila
            assertEquals(script.reversed(), facade.coachFeed.value, "o feed começa limpo e só tem as três falas da revisão")
            facade.closeReview()
            assertEquals(emptyList(), facade.reviewScript.value)
        }
    }

    @Test
    fun tutorWithoutCatalogReviewsInSilenceAndKeepsTheDetail() = runTest {
        withContext(Dispatchers.Default) {
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine()).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
            val moment = KeyMoment(9, "Qg4", "d1g4", true, AFTER_E3_E5, bestUci = "g1f3", bestSan = "Nf3", quality = "BLUNDER", playerWinBefore = 80.0, playerWinAfter = 30.0, bestPv = listOf("g1f3", "b8c6"))
            assertTrue(facade.openReview(app.chesstier.data.GameRecord(id = "g", result = "0-1", keyMoments = listOf(moment))))
            assertEquals(emptyList(), facade.reviewScript.value)
            assertEquals(listOf("Nf3", "Nc6"), facade.review.value!!.detail.engineLine)
        }
    }

    @Test
    fun oldGameWithoutKeyMomentsHasNoReviewAndLeavesTheFeedAlone() = runTest {
        val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine()).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        val feedBefore = facade.coachFeed.value
        val old = app.chesstier.data.GameRecord(id = "old", playedAt = "2026-01-01T00:00:00Z", result = "0-1", pgn = "1. f3 e5 2. g4 Qh4#", userColor = "white", engineElo = 1200)
        assertFalse(facade.openReview(old))
        assertEquals(null, facade.review.value)
        assertEquals(feedBefore, facade.coachFeed.value)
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
                val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Pastor(), analyst = MaterialAnalysisEngine(), progress = repo).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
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
            val facade = TrainingFacade(random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(), progress = repo).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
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

/** Fechar a revisão ("Fechar") ou sair da tela (Voltar → dispose) para a fala atual e descarta cena → porquê → lição que esperavam (relógio virtual). */
@kotlin.OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class FacadeReviewSpeechStopTest {
    /** Relógio virtual próprio da voz: o do runTest avançaria sozinho enquanto o teste espera a fachada (que roda no Default). */
    private class TimedEngine(val clock: kotlinx.coroutines.test.TestCoroutineScheduler, private val scope: kotlinx.coroutines.CoroutineScope) : app.chesstier.speech.SpeechEngine {
        override val available = true
        val events = mutableListOf<String>()
        private var job: kotlinx.coroutines.Job? = null
        override fun audioState(text: String, ids: List<String>, owner: String?) = app.chesstier.speech.AudioState.READY
        override fun speak(text: String, voice: app.chesstier.speech.VoiceSpec, onDone: () -> Unit) {
            events += "play@${clock.currentTime}"
            job = scope.launch { kotlinx.coroutines.delay(LINE_MS); events += "end@${clock.currentTime}"; onDone() }
        }
        override fun stop() { job?.cancel(); events += "stop@${clock.currentTime}" }
    }

    /** Partida terminada e revisão aberta; a fala da cena já tocou e as outras esperam na fila. */
    private suspend fun openedReview(engine: TimedEngine, voiceScope: kotlinx.coroutines.CoroutineScope): TrainingFacade {
        val speech = app.chesstier.speech.SpeechQueue(engine, voiceScope)
        val catalog = app.chesstier.coach.writer.EventCatalog.parse(
            """{"eventos":[{"id":"REV.cena.custou.1","texto":"Esse lance custou caro."},{"id":"REV.porque.geral.1","texto":"O melhor era mais firme."},{"id":"REV.licao.4","texto":"Para levar daqui: olhe a minha resposta."}]}""",
        )
        val facade = TrainingFacade(
            random = Random(1), board = MockChessnutBoard(), engine = Mater(), analyst = MaterialAnalysisEngine(), speech = speech,
            writer = app.chesstier.coach.writer.CatalogWriter(catalog, Random(1)),
        ).also { it.assumePresented("sarah") } // AC-VOZ-16: Sarah já apresentada nas Lições
        val moment = KeyMoment(9, "Qg4", "d1g4", true, AFTER_E3_E5, bestUci = "g1f3", bestSan = "Nf3", quality = "BLUNDER", playerWinBefore = 80.0, playerWinAfter = 30.0)
        withContext(Dispatchers.Default) {
            assertTrue(facade.openReview(app.chesstier.data.GameRecord(id = "g", result = "0-1", keyMoments = listOf(moment))))
            withTimeout(10_000) { facade.reviewScript.first { it.size == 3 } }
        }
        engine.clock.runCurrent()
        assertEquals(listOf("play@0"), engine.events.take(1), "só a cena toca; porquê e lição esperam: ${engine.events}")
        return facade
    }

    @Test
    fun closingTheReviewStopsTheCurrentLineAndDropsTheRest() = runTest {
        val clock = kotlinx.coroutines.test.TestCoroutineScheduler()
        val voiceScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.test.StandardTestDispatcher(clock))
        val engine = TimedEngine(clock, voiceScope)
        val facade = openedReview(engine, voiceScope)
        val feedBefore = facade.coachFeed.value
        engine.clock.advanceTimeBy(1_000); engine.clock.runCurrent()
        facade.closeReview(); engine.clock.runCurrent()
        engine.clock.advanceTimeBy(LINE_MS * 10); engine.clock.runCurrent()
        assertEquals(listOf("play@0", "stop@1000"), engine.events)
        assertFalse(facade.speaking.value)
        assertEquals(null, facade.review.value)
        assertEquals(feedBefore, facade.coachFeed.value, "a sequência descartada não entra no balão depois de fechar")
    }

    @Test
    fun leavingTheScreenBetweenLinesNeverPlaysThePendingOnes() = runTest {
        val clock = kotlinx.coroutines.test.TestCoroutineScheduler()
        val voiceScope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.test.StandardTestDispatcher(clock))
        val engine = TimedEngine(clock, voiceScope)
        val facade = openedReview(engine, voiceScope)
        engine.clock.advanceTimeBy(LINE_MS + 500); engine.clock.runCurrent() // a cena acabou, o porquê já toca
        assertEquals(listOf("play@0", "end@$LINE_MS", "play@$LINE_MS"), engine.events)
        facade.closeReview() // o dispose da tela chama o mesmo caminho
        facade.closeReview() // e é idempotente
        engine.clock.runCurrent()
        engine.clock.advanceTimeBy(LINE_MS * 10); engine.clock.runCurrent()
        assertEquals(listOf("play@0", "end@$LINE_MS", "play@$LINE_MS", "stop@${LINE_MS + 500}"), engine.events)
        assertFalse(facade.speaking.value)
    }

    private companion object { const val LINE_MS = 3_000L }
}
