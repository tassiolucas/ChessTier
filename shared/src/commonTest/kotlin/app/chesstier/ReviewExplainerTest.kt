package app.chesstier

import app.chesstier.analysis.Eval
import app.chesstier.analysis.Line
import app.chesstier.analysis.MoveAnalysis
import app.chesstier.analysis.MoveQuality
import app.chesstier.analysis.PositionAnalysis
import app.chesstier.analysis.Side
import app.chesstier.coach.director.ArrowStyle
import app.chesstier.coach.director.Intent
import app.chesstier.review.KeyMoment
import app.chesstier.review.KeyMomentPicker
import app.chesstier.review.MissedChance
import app.chesstier.review.ChanceGain
import app.chesstier.review.MissedChanceNote
import app.chesstier.review.ReviewExplainer
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

private const val FORK_FEN = "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1"
private const val PIN_FEN = "4k3/8/2n5/8/8/8/8/4KB2 w - - 0 1"
private const val HANG_FEN = "4k3/8/8/8/4n3/2N5/8/4K3 w - - 0 1"

private fun moment(
    fen: String, uci: String, byPlayer: Boolean, before: Double, after: Double,
    bestUci: String? = null, bestPv: List<String> = emptyList(), bestMate: Int? = null,
    punish: List<String> = emptyList(), concepts: List<String> = emptyList(), missed: List<String> = emptyList(),
) = KeyMoment(
    3, "x", uci, byPlayer, fen, bestUci = bestUci, bestSan = null, quality = "BLUNDER", playerWinBefore = before, playerWinAfter = after,
    conceptIds = concepts, missedIds = missed, bestPv = bestPv, bestMate = bestMate, punishPv = punish,
)

class ReviewExplainerTest {
    private fun parts(m: KeyMoment) = ReviewExplainer.explain(m).specs.map { it.intent to it.detail }

    @Test fun costlyMoveGetsSceneWhyAndLesson() {
        val m = moment(FORK_FEN, "e1d1", true, 60.0, 20.0, "b5c7", listOf("b5c7", "e8d7"))
        assertEquals(
            listOf(Intent.REVIEW_SCENE to "player_costly", Intent.REVIEW_WHY to "garfo", Intent.REVIEW_LESSON to "11"),
            parts(m),
        )
    }

    @Test fun eachMotifMapsToItsWhyAndLesson() {
        fun why(fen: String, pv: List<String>, mate: Int? = null) =
            ReviewExplainer.explain(moment(fen, "e1d1", true, 60.0, 20.0, pv.first(), pv, mate)).specs.drop(1).map { it.detail }
        assertEquals(listOf("cravada", "11"), why(PIN_FEN, listOf("f1b5", "e8d7")))
        assertEquals(listOf("espeto", "11"), why("4q3/8/8/4k3/8/8/8/R6K w - - 0 1", listOf("a1e1", "e5d6")))
        assertEquals(listOf("descoberto", "11"), why("4k3/6q1/8/8/3N4/8/1B6/4K3 w - - 0 1", listOf("d4b5", "g7g1")))
        assertEquals(listOf("captura", "1"), why(HANG_FEN, listOf("c3e4", "e8d7")))
        assertEquals(listOf("mate2", "2"), why(FORK_FEN, listOf("b5c7", "e8d7", "c7a8"), mate = 2))
    }

    @Test fun motifBeyondTheFirstTwoPliesIsNotSpoken() {
        // D7: o motor só joga a cravada no 3º meio-lance; o porquê cai na fala geral.
        val m = moment(PIN_FEN, "e1d1", true, 60.0, 20.0, "e1d2", listOf("e1d2", "e8d7", "f1b5"))
        assertEquals(listOf(Intent.REVIEW_SCENE, Intent.REVIEW_WHY, Intent.REVIEW_LESSON), ReviewExplainer.explain(m).specs.map { it.intent })
        assertEquals("geral", ReviewExplainer.explain(m).specs[1].detail)
    }

    @Test fun opponentMoveWithoutClearMotifHasNoSpokenWhy() {
        val strong = moment(PIN_FEN, "e1d1", false, 60.0, 20.0, "e1d2", listOf("e1d2", "e8d7", "f1b5"))
        assertEquals(listOf(Intent.REVIEW_SCENE, Intent.REVIEW_LESSON), ReviewExplainer.explain(strong).specs.map { it.intent })
        val slip = moment(FORK_FEN, "e1d1", false, 40.0, 80.0, "b5c7", listOf("b5c7", "e8d7"))
        assertEquals(listOf(Intent.REVIEW_SCENE, Intent.REVIEW_LESSON), ReviewExplainer.explain(slip).specs.map { it.intent })
    }

    @Test fun opponentStrongMoveWithConfirmedMotifExplainsIt() {
        val m = moment(FORK_FEN, "b5c7", false, 60.0, 20.0, "b5c7", listOf("b5c7", "e8d7"))
        assertEquals(listOf("opp_strong", "garfo", "11"), ReviewExplainer.explain(m).specs.map { it.detail })
    }

    @Test fun goodMoveWithoutMotifSkipsTheWhy() {
        val m = moment(PIN_FEN, "e1d2", true, 50.0, 70.0, "e1d2", listOf("e1d2", "e8d7"))
        assertEquals(listOf(Intent.REVIEW_SCENE, Intent.REVIEW_LESSON), ReviewExplainer.explain(m).specs.map { it.intent })
    }

    @Test fun hangingPlayedMoveExplainsTheLooseNiece() {
        val m = moment(PIN_FEN, "f1d3", true, 60.0, 20.0, "e1d2", listOf("e1d2", "e8d7"), concepts = listOf("hangs_piece"))
        assertEquals("solta", ReviewExplainer.explain(m).specs[1].detail)
    }

    @Test fun detailHasArrowsEngineLineAndPunishment() {
        val m = moment(FORK_FEN, "e1d1", true, 60.0, 20.0, "b5c7", listOf("b5c7", "e8d7"), punish = listOf("a8a1", "d1c2"))
        val d = ReviewExplainer.explain(m).detail
        assertEquals(listOf(ArrowStyle.PLAYED, ArrowStyle.BEST), d.arrows.map { it.style })
        assertEquals("c7", d.arrows.last().to)
        assertEquals(listOf("Nc7+", "Kd7"), d.engineLine)
        assertEquals(listOf("Ra1+", "Kc2"), d.punishLine)
        assertEquals(60.0 to 20.0, d.winBefore to d.winAfter)
    }

    @Test fun engineLineStopsAtFiveAndAtAnIllegalMove() {
        val long = listOf("e1e2", "e8e7", "e2e3", "e7e6", "e3e4", "e6e5")
        val d = ReviewExplainer.explain(moment("4k3/8/8/8/8/8/8/4K3 w - - 0 1", "e1d1", true, 50.0, 20.0, "e1e2", long)).detail
        assertEquals(5, d.engineLine.size)
        val bad = ReviewExplainer.explain(moment(FORK_FEN, "e1d1", true, 50.0, 20.0, "b5c7", listOf("b5c7", "a1a1"))).detail
        assertEquals(listOf("Nc7+"), bad.engineLine)
    }

    @Test fun playedBestMoveHasOnlyTheAmberArrowAndNoPunishment() {
        val d = ReviewExplainer.explain(moment(FORK_FEN, "b5c7", true, 50.0, 80.0, "b5c7", listOf("b5c7"))).detail
        assertEquals(listOf(ArrowStyle.PLAYED), d.arrows.map { it.style })
        assertEquals(emptyList(), d.punishLine)
    }

    @Test fun pickerRecordsTheEnginePvAndPunishmentOfThePlayerMove() {
        val before = PositionAnalysis(FORK_FEN, listOf(Line(Eval(mate = 2), listOf("b5c7", "e8d7"))), 10)
        val after = PositionAnalysis(FORK_FEN, listOf(Line(Eval(cp = -300), listOf("a8a1", "d1c2", "a1a2", "x"))), 10)
        val a = MoveAnalysis(1, FORK_FEN, FORK_FEN, "e1d1", "Kd1", Side.WHITE, before, after, 80.0, 20.0, MoveQuality.BLUNDER, "b5c7", "Nc7+")
        val m = KeyMomentPicker.pick(listOf(a), emptyList(), Side.WHITE).single()
        assertEquals(listOf("b5c7", "e8d7"), m.bestPv)
        assertEquals(2, m.bestMate)
        assertEquals(listOf("a8a1", "d1c2", "a1a2"), m.punishPv)
    }

    @Test fun missedChanceShowsWhatTheOpponentLeftAndTheMoveThatWon() {
        // AC-REV-11: "aqui o bispo dele ficou solto; dava para ganhar com Nxe4", e as setas continuam só as do jogador.
        val m = moment(HANG_FEN, "e1d1", true, 90.0, 55.0, "c3e4", listOf("c3e4", "e8d7"))
            .copy(bestSan = "Nxe4", missedChance = MissedChance("Bg4", "c8g4", "BISHOP"))
        val d = ReviewExplainer.explain(m).detail
        assertEquals(MissedChanceNote("o bispo", "Nxe4", ChanceGain.MATERIAL), d.missedChance)
        assertEquals(listOf("e1" to "d1", "c3" to "e4"), d.arrows.map { it.from to it.to }, "só o lance do jogador e o melhor para ele")
        assertEquals(listOf(ArrowStyle.PLAYED, ArrowStyle.BEST), d.arrows.map { it.style })
        assertTrue(d.arrows.none { it.from == "c8" || it.to == "g4" }, "nenhuma seta do lance do adversário")
    }

    @Test fun noMissedChanceNoteWhenThePlayerTookTheChance() {
        val m = moment(HANG_FEN, "c3e4", true, 90.0, 97.0, "c3e4", listOf("c3e4"))
        assertNull(ReviewExplainer.explain(m).detail.missedChance)
    }

    @Test fun missedChanceWithoutALoosePieceStillNamesTheWinningMove() {
        val m = moment(HANG_FEN, "e1d1", true, 90.0, 55.0, "c3e4", listOf("c3e4"))
            .copy(bestSan = "Nxe4", missedChance = MissedChance("Bg4", "c8g4"))
        assertEquals(MissedChanceNote(null, "Nxe4", ChanceGain.MATERIAL), ReviewExplainer.explain(m).detail.missedChance)
    }

    @Test fun missedChanceSaysTheOpponentLeftAMateWhenTheBestMoveMated() {
        // AC-REV-12 (#831): a análise já sabe do mate (bestMate); o texto diz isso em vez do genérico.
        val m = moment(HANG_FEN, "e1d1", true, 90.0, 55.0, "c3e4", listOf("c3e4"))
            .copy(bestSan = "Qh5#", bestMate = 1, missedChance = MissedChance("g5", "g7g5"))
        assertEquals(MissedChanceNote(null, "Qh5#", ChanceGain.MATE), ReviewExplainer.explain(m).detail.missedChance)
    }

    @Test fun seizedChanceNamesWhatTheOpponentLeftAndTheMoveThatPunishedIt() {
        val m = moment(HANG_FEN, "c3e4", true, 90.0, 97.0, "c3e4", listOf("c3e4"))
            .copy(san = "Nxe4", seizedChance = MissedChance("Bg4", "c8g4", "BISHOP"))
        val d = ReviewExplainer.explain(m).detail
        assertEquals(MissedChanceNote("o bispo", "Nxe4", ChanceGain.MATERIAL), d.seizedChance)
        assertNull(d.missedChance)
    }

    @Test fun seizedMateIsNamedAsMate() {
        val m = moment(HANG_FEN, "c3e4", true, 95.0, 100.0, "c3e4", listOf("c3e4"))
            .copy(san = "Qh5#", seizedChance = MissedChance("g5", "g7g5"))
        assertEquals(MissedChanceNote(null, "Qh5#", ChanceGain.MATE), ReviewExplainer.explain(m).detail.seizedChance)
    }

    @Test fun seizedMomentUsesTheGainSceneEvenWhenTheWinChanceDidNotMove() {
        val m = moment(HANG_FEN, "c3e4", true, 80.0, 80.0, "c3e4", listOf("c3e4")).copy(seizedChance = MissedChance("f6", "f7f6"))
        assertEquals("player_gain", KeyMomentPicker.specFor(m).detail)
    }

    @Test fun oldSavedMomentsWithoutTheNewFieldsStillLoad() {
        val old = """{"ply":3,"san":"Qh5","uci":"d1h5","byPlayer":true,"fenBefore":"${ChessGameStart.FEN}","quality":"GOOD","playerWinBefore":50.0,"playerWinAfter":40.0}"""
        val m = Json.decodeFromString(KeyMoment.serializer(), old)
        assertEquals(emptyList(), m.bestPv)
        assertNull(m.bestMate)
        assertNull(m.missedChance)
        assertTrue(ReviewExplainer.explain(m).specs.isNotEmpty())
    }
}

private object ChessGameStart { const val FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1" }
