package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import app.chesstier.coach.CoachVoice
import app.chesstier.coach.director.CoachFrequency
import app.chesstier.coach.director.CommentaryDirector
import app.chesstier.coach.director.CommentaryEvent
import app.chesstier.coach.director.Intent
import app.chesstier.coach.director.TeachMode
import app.chesstier.coach.director.UtteranceSpec
import app.chesstier.insight.Concept
import app.chesstier.insight.InsightBuilder
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * AC-TUT-11 (decisão do Tássio, Mesa 30/11, issue #758): nos finais de rei e peão o tutor fala a REGRA DO QUADRADO
 * primeiro e só depois, se ainda fizer sentido, o aviso do peão passado na 7ª. Posições reais de rei e peão passam
 * pelo [InsightBuilder] e pelo [CommentaryDirector]; sem o diretor ordenado, o peão (P2, 60) vence o quadrado (P1, 55).
 */
class KingPawnCommentaryOrderTest {
    private fun director() = CommentaryDirector(CoachVoice(), random = Random(1)).also {
        it.frequency = CoachFrequency.MANY
        it.teachMode = TeachMode.ALWAYS
    }

    /** Joga [whiteMoves] (brancas) a partir de [fen], com um lance qualquer do rei preto entre eles, e devolve a fala de cada lance branco. */
    private fun speeches(fen: String, whiteMoves: List<Pair<String, String?>>, firstPly: Int): List<UtteranceSpec?> {
        val game = ChessGame.fromFen(fen)
        val d = director()
        return whiteMoves.mapIndexed { n, (white, black) ->
            val insight = InsightBuilder.build(game.fen(), white, ply = firstPly + 2 * n)
            game.applyMove(Move.fromUci(white)!!)
            black?.let { game.applyMove(Move.fromUci(it)!!) }
            d.onMove(insight, analysed = false)
        }
    }

    @Test fun squareRuleSpeaksBeforeThePassedPawnWarning() {
        // Rei preto em a8, fora do quadrado do peão f5: f6 é a regra do quadrado e também peão passado na 6ª.
        val said = speeches("k7/8/8/4KP2/8/8/8/8 w - - 0 50", listOf("f5f6" to "a8b7", "f6f7" to null), firstPly = 101)
        val first = assertNotNull(said[0], "o lance que cria a regra do quadrado tem de falar")
        assertEquals(CommentaryEvent.P1, first.event, "AC-TUT-11: quadrado primeiro")
        assertEquals(Concept.SQUARE_RULE, first.focus?.concept)
        assertEquals(Intent.EXPLAIN_CONCEPT, first.intent)
    }

    @Test fun passedPawnWarningOnTheSeventhComesAfterTheSquareRule() {
        val said = speeches("k7/8/8/4KP2/8/8/8/8 w - - 0 50", listOf("f5f6" to "a8b7", "f6f7" to null), firstPly = 101)
        val second = assertNotNull(said[1], "depois do quadrado, o peão na 7ª ainda merece o aviso")
        assertEquals(CommentaryEvent.P2, second.event)
        assertEquals(Intent.PASSED_PAWN, second.intent)
    }

    @Test fun pawnAloneWithoutSquareRuleKeepsTheOldPassedPawnWarning() {
        // Rei preto em g8 já dentro do quadrado: não há regra do quadrado, o aviso do peão fala como antes.
        val said = speeches("6k1/8/8/4KP2/8/8/8/8 w - - 0 50", listOf("f5f6" to null), firstPly = 101)
        assertEquals(Intent.PASSED_PAWN, said[0]?.intent)
        assertNull(said[0]?.focus?.takeIf { it.concept == Concept.SQUARE_RULE })
        assertTrue(said.size == 1)
    }
}
