package app.chesstier

import app.chesstier.analysis.MoveQuality
import app.chesstier.chess.ChessGame
import app.chesstier.chess.EngineWork
import app.chesstier.chess.Move
import app.chesstier.insight.Concept
import app.chesstier.insight.Concept.*
import app.chesstier.insight.InsightBuilder
import app.chesstier.insight.PIN_RECOGNITION
import app.chesstier.insight.PieceType
import app.chesstier.chess.replayMoves
import app.chesstier.insight.hangingCapture
import app.chesstier.insight.see
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SeeTest {
    @Test
    fun pawnTakesPawnDefendedByQueenIsEven() {
        val g = ChessGame.fromFen("rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2")
        assertEquals(0, see(g, Move("e4", "d5")))
    }

    @Test
    fun undefendedKnightWinsItsValue() {
        val g = ChessGame.fromFen("rnbqkb1r/pppppppp/8/8/4n3/2N5/PPPP1PPP/R1BQKBNR w KQkq - 0 3")
        assertEquals(300, see(g, Move("c3", "e4")))
    }

    @Test
    fun queenTakingDefendedPawnLosesTheQueen() {
        val g = ChessGame.fromFen("4k3/8/2p5/3p4/8/8/8/3QK3 w - - 0 1")
        assertEquals(100 - 900, see(g, Move("d1", "d5")))
    }

    @Test
    fun xrayRecaptureIsCounted() {
        // Torres dobradas na coluna d contra peão defendido por uma torre: ganha o peão.
        val g = ChessGame.fromFen("3rk3/8/8/3p4/8/8/3R4/3RK3 w - - 0 1")
        assertEquals(100, see(g, Move("d2", "d5")))
    }

    @Test
    fun hangingCaptureFindsTheLoosePiece() {
        val g = ChessGame.fromFen("rnbqkbnr/ppp1pppp/8/3p4/4P1Q1/8/PPPP1PPP/RNB1KBNR b KQkq - 1 2")
        assertEquals(Move("c8", "g4"), hangingCapture(g, "g4"))
        assertNull(hangingCapture(g, "e4"))
    }
}

class DetectorsTest {
    private fun hits(
        fen: String,
        uci: String,
        quality: MoveQuality = MoveQuality.GOOD,
        moves: List<String>? = null,
    ): Set<Concept> = InsightBuilder.build(fen, uci, quality = quality, movesUci = moves).concepts.map { it.concept }.toSet()

    private fun yes(concept: Concept, fen: String, uci: String, quality: MoveQuality = MoveQuality.GOOD, moves: List<String>? = null) {
        val found = hits(fen, uci, quality, moves)
        assertTrue(concept in found, "$concept esperado em $uci ($fen); veio $found")
    }

    private fun no(concept: Concept, fen: String, uci: String, quality: MoveQuality = MoveQuality.GOOD, moves: List<String>? = null) {
        val found = hits(fen, uci, quality, moves)
        assertFalse(concept in found, "$concept não esperado em $uci ($fen); veio $found")
    }

    /** O conceito aparece com exatamente estas casas e peças (e detalhe, quando informado). */
    private fun hit(
        concept: Concept,
        fen: String,
        uci: String,
        squares: List<String>,
        pieces: List<PieceType>,
        detail: String? = null,
        quality: MoveQuality = MoveQuality.GOOD,
        moves: List<String>? = null,
    ) {
        val found = InsightBuilder.build(fen, uci, quality = quality, movesUci = moves).concepts.filter { it.concept == concept }
        assertEquals(1, found.size, "$concept esperado uma vez em $uci ($fen); veio $found")
        assertEquals(squares, found.single().squares, "casas de $concept em $uci")
        assertEquals(pieces, found.single().pieces, "peças de $concept em $uci")
        if (detail != null) assertEquals(detail, found.single().detail, "detalhe de $concept em $uci")
    }

    private val start = ChessGame.STARTING_FEN
    private val afterE4 = "rnbqkbnr/pppppppp/8/8/4P3/8/PPPP1PPP/RNBQKBNR b KQkq - 0 1"
    private val afterE4E5 = "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2"
    private val afterE4D5 = "rnbqkbnr/ppp1pppp/8/3p4/4P3/8/PPPP1PPP/RNBQKBNR w KQkq d6 0 2"
    private val queenOnG4 = "rnbqkbnr/ppp1pppp/8/3p4/4P1Q1/8/PPPP1PPP/RNB1KBNR b KQkq - 1 2"
    private val looseKnight = "rnbqkb1r/pppppppp/8/8/4n3/2N5/PPPP1PPP/R1BQKBNR w KQkq - 0 3"

    @Test fun developsMinor() {
        hit(DEVELOPS_MINOR, start, "g1f3", listOf("f3"), listOf(PieceType.KNIGHT))
        hit(DEVELOPS_MINOR, afterE4E5, "f1c4", listOf("c4"), listOf(PieceType.BISHOP))
        no(DEVELOPS_MINOR, start, "a2a3")
    }

    @Test fun controlsCenter() {
        hit(CONTROLS_CENTER, start, "e2e4", listOf("e4", "d5"), listOf(PieceType.PAWN))
        hit(CONTROLS_CENTER, start, "g1f3", listOf("d4", "e5"), listOf(PieceType.KNIGHT))
        no(CONTROLS_CENTER, start, "h2h3")
    }

    @Test fun castles() {
        val fen = "r3k2r/pppqbppp/2np1n2/4p3/2B1P3/2NP1N2/PPPQ1PPP/R3K2R w KQkq - 0 8"
        hit(CASTLES, fen, "e1g1", listOf("g1"), listOf(PieceType.KING), detail = "curto")
        hit(CASTLES, fen, "e1c1", listOf("c1"), listOf(PieceType.KING), detail = "longo")
        hit(CASTLES, fen.replace(" w ", " b "), "e8g8", listOf("g8"), listOf(PieceType.KING), detail = "curto")
        no(CASTLES, fen, "e1f1")
    }

    @Test fun earlyQueen() {
        hit(EARLY_QUEEN, afterE4E5, "d1h5", listOf("h5"), listOf(PieceType.QUEEN))
        yes(EARLY_QUEEN, "rnbqkbnr/pppp1ppp/4p3/8/3PP3/8/PPP2PPP/RNBQKBNR b KQkq - 0 2", "d8g5")
        no(EARLY_QUEEN, afterE4E5.replace(" 0 2", " 0 10"), "d1h5")
    }

    @Test fun samePieceTwice() {
        hit(SAME_PIECE_TWICE, "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", "f3g5", listOf("f3", "g5"), listOf(PieceType.KNIGHT),
            moves = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f3g5"))
        hit(SAME_PIECE_TWICE, "rnbqkb1r/ppp1pppp/5n2/3p4/3P1B2/8/PPP1PPPP/RN1QKBNR w KQkq - 2 3", "f4g5", listOf("f4", "g5"), listOf(PieceType.BISHOP),
            moves = listOf("d2d4", "d7d5", "c1f4", "g8f6", "f4g5"))
        no(SAME_PIECE_TWICE, "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", "b1c3",
            moves = listOf("e2e4", "e7e5", "g1f3", "b8c6", "b1c3"))
    }

    @Test fun bookOpening() {
        hit(BOOK_OPENING, start, "e2e4", listOf("e4"), emptyList(), moves = listOf("e2e4"))
        val italian = listOf("e2e4", "e7e5", "g1f3", "b8c6", "f1c4")
        val insight = InsightBuilder.build("r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", "f1c4", movesUci = italian)
        assertEquals("Italiana", insight.concepts.first { it.concept == BOOK_OPENING }.detail)
        no(BOOK_OPENING, start, "a2a3", moves = listOf("a2a3"))
    }

    @Test fun genericOpeningNameIsNotSpokenYet() {
        // 1.e4 e5: ainda é só "Aberta" — está no livro, mas sem nome para anunciar.
        val open = InsightBuilder.build(afterE4, "e7e5", movesUci = listOf("e2e4", "e7e5")).concepts.first { it.concept == BOOK_OPENING }
        assertNull(open.detail)
        // A mesma coisa quando a linha sai do livro ainda dentro da Aberta.
        val offBook = InsightBuilder.build(after("e2e4 e7e5 g1f3 b8c6"), "a2a3", movesUci = "e2e4 e7e5 g1f3 b8c6 a2a3".split(' '))
        assertNull(offBook.concepts.firstOrNull { it.concept == BOOK_OPENING }?.detail)
        // Assim que a linha se define, o nome específico aparece.
        hit(BOOK_OPENING, after("e2e4 e7e5 g1f3 b8c6"), "f1b5", listOf("b5"), emptyList(), detail = "Espanhola", moves = "e2e4 e7e5 g1f3 b8c6 f1b5".split(' '))
    }

    @Test fun capturesHanging() {
        hit(CAPTURES_HANGING, looseKnight, "c3e4", listOf("e4"), listOf(PieceType.KNIGHT))
        hit(CAPTURES_HANGING, queenOnG4, "c8g4", listOf("g4"), listOf(PieceType.QUEEN))
        no(CAPTURES_HANGING, afterE4D5, "e4d5") // peão defendido pela dama
    }

    /** Posição (FEN) depois de [line] (lances em UCI, separados por espaço), a partir da inicial. */
    private fun after(line: String): String = requireNotNull(replayMoves(line.split(' '))) { "linha ilegal: $line" }.game.fen()

    /** O lance final de [line] é jogado na posição anterior, com o histórico completo. */
    private fun playLast(line: String, quality: MoveQuality = MoveQuality.GOOD): Set<Concept> {
        val moves = line.split(' ')
        return hits(after(moves.dropLast(1).joinToString(" ")), moves.last(), quality, moves)
    }

    @Test fun recaptureIsATradeNotAHangingPiece() {
        // Jogador de pretas: 1.e4 d5 2.exd5 Qxd5 (peão por peão).
        assertFalse(CAPTURES_HANGING in playLast("e2e4 d7d5 e4d5 d8d5"))
        // Jogador de brancas: 1.e4 c5 2.d4 cxd4 3.Qxd4 (peão por peão).
        assertFalse(CAPTURES_HANGING in playLast("e2e4 c7c5 d2d4 c5d4 d1d4"))
        // Peça por peça: 4.Nc3 Nxc3 5.dxc3 (o cavalo em c3 está sem defesa, mas acabou de capturar).
        assertFalse(CAPTURES_HANGING in playLast("e2e4 e7e5 g1f3 g8f6 f3e5 f6e4 b1c3 e4c3 d2c3"))
        // Cadeia longa: 3.d4 exd4 4.Nxd4 Nxd4 5.Qxd4 (tudo igual no fim).
        assertFalse(CAPTURES_HANGING in playLast("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 c6d4 d1d4"))
    }

    @Test fun recaptureStillCountsWhenThePieceWasGivenAwayForLittle() {
        // 2.dxe5 Bb4+ 3.c3 Bxc3+ 4.Nxc3: o bispo levou só um peão e foi capturado de graça.
        assertTrue(CAPTURES_HANGING in playLast("d2d4 e7e5 d4e5 f8b4 c2c3 b4c3 b1c3"))
    }

    @Test fun looseCaptureIsStillDetectedWithHistory() {
        // 1.e4 d5 2.Qg4?? Bxg4: a dama estava solta e ninguém tinha capturado ali.
        assertTrue(CAPTURES_HANGING in playLast("e2e4 d7d5 d1g4 c8g4"))
        // Capturas antes em outras casas não contam: 2.exd5 Qxd5 3.Qg4?? Bxg4.
        assertTrue(CAPTURES_HANGING in playLast("e2e4 d7d5 e4d5 d8d5 d1g4 c8g4"))
    }

    @Test fun tradingRecapturedPieceIsNotHangsPiece() {
        // Brancas: 4.Bg5 Be7 5.Bxf6 Bxf6: o bispo em f6 pode ser tomado, mas levou um cavalo.
        assertFalse(HANGS_PIECE in playLast("d2d4 d7d5 c2c4 e7e6 b1c3 g8f6 c1g5 f8e7 g5f6", MoveQuality.MISTAKE))
        // Pretas: 3.d4 exd4 4.Nxd4 Nxd4 5.Qxd4: o cavalo em d4 pode ser tomado, mas levou um cavalo.
        assertFalse(HANGS_PIECE in playLast("e2e4 e7e5 g1f3 b8c6 d2d4 e5d4 f3d4 c6d4", MoveQuality.MISTAKE))
    }

    @Test fun hangingAfterCapturingLittleIsStillHangsPiece() {
        // 2.dxe5 Bb4+ 3.c3 Bxc3+: o bispo levou um peão e fica de graça.
        assertTrue(HANGS_PIECE in playLast("d2d4 e7e5 d4e5 f8b4 c2c3 b4c3", MoveQuality.MISTAKE))
    }

    @Test fun hangsPiece() {
        hit(HANGS_PIECE, afterE4D5, "d1g4", listOf("g4"), listOf(PieceType.QUEEN), quality = MoveQuality.BLUNDER)
        hit(HANGS_PIECE, "r1bqkbnr/pppp1ppp/2n5/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 2 3", "f3d4", listOf("d4"), listOf(PieceType.KNIGHT), quality = MoveQuality.MISTAKE)
        no(HANGS_PIECE, afterE4D5, "d1g4", MoveQuality.GOOD) // só com o motor confirmando
        no(HANGS_PIECE, start, "g1f3", MoveQuality.INACCURACY)
    }

    @Test fun missedHanging() {
        val missed1 = InsightBuilder.build(queenOnG4, "a7a6", quality = MoveQuality.BLUNDER, bestUci = "c8g4").missed
        assertTrue(missed1.any { it.concept == MISSED_HANGING })
        val missed2 = InsightBuilder.build(looseKnight, "a2a3", quality = MoveQuality.MISTAKE, bestUci = "c3e4").missed
        assertTrue(missed2.any { it.concept == MISSED_HANGING && it.squares == listOf("c3", "e4") })
        assertTrue(InsightBuilder.build(queenOnG4, "c8g4", quality = MoveQuality.BEST, bestUci = "c8g4").missed.isEmpty())
    }

    @Test fun fork() {
        hit(FORK, "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "b5c7", listOf("c7", "a8", "e8"), listOf(PieceType.KNIGHT, PieceType.ROOK, PieceType.KING))
        hit(FORK, "4k3/8/3n1b2/8/3PP3/8/8/4K3 w - - 0 1", "e4e5", listOf("e5", "d6", "f6"), listOf(PieceType.PAWN, PieceType.KNIGHT, PieceType.BISHOP))
        no(FORK, "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "b5d6")
        no(FORK, "4k3/8/3n1b2/8/4P3/8/8/4K3 w - - 0 1", "e4e5") // o peão que garfa cai de graça
    }

    @Test fun pin() {
        hit(PIN, "4k3/8/2n5/8/8/8/8/4KB2 w - - 0 1", "f1b5", listOf("b5", "c6", "e8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.KING), detail = "absoluta")
        hit(PIN, "3qk3/8/5n2/8/8/8/8/2B1K3 w - - 0 1", "c1g5", listOf("g5", "f6", "d8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.QUEEN), detail = "relativa")
        hit(PIN, "4k3/4q3/8/8/8/8/8/R4K2 w - - 0 1", "a1e1", listOf("e1", "e7", "e8"), listOf(PieceType.ROOK, PieceType.QUEEN, PieceType.KING), detail = "absoluta")
        no(PIN, "4k3/8/2n5/8/8/8/8/4KB2 w - - 0 1", "f1d3")
    }

    @Test fun pinIsNotFlaggedForOpeningAlignments() {
        // Bc4 mira f7 (peão defendido pelo rei, cavalo atrás): Bxg8 Txg8 não ganha nada.
        no(PIN, afterE4E5, "f1c4")
        no(PIN, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", "f1c4")
        no(PIN, "rnbqkb1r/pppp1ppp/5n2/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 4 3", "f1c4")
        // Dh5 com e4/e5: o f7 está cravado ao rei, mas o rei o defende e nada é ganho;
        // e o h7 diante da torre h8 é defendido por ela, então também não vale apontar.
        no(PIN, afterE4E5, "d1h5")
        no(PIN, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", "d1h5")
    }

    @Test fun pinStillFlaggedWhenPinnedPieceIsUnderRealPressure() {
        // Cravada absoluta com a peça da frente solta.
        hit(PIN, "4k3/8/2n5/8/8/8/8/4KB2 w - - 0 1", "f1b5", listOf("b5", "c6", "e8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.KING), detail = "absoluta")
        // Cravada absoluta atacada duas vezes (Bb5 e Nd4) e defendida uma (peão b7).
        hit(PIN, "4k3/1p6/2n5/8/3N4/8/8/4KB2 w - - 0 1", "f1b5", listOf("b5", "c6", "e8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.KING), detail = "absoluta")
        // Cravada relativa: se o cavalo sair, Bxd8 ganha a dama.
        hit(PIN, "3qk3/8/5n2/8/8/8/8/2B1K3 w - - 0 1", "c1g5", listOf("g5", "f6", "d8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.QUEEN), detail = "relativa")
        // Cravada relativa de peão solto: o peão g6 cai e, se sair, Bxh7+ ganha a torre.
        hit(PIN, "6k1/7r/6p1/8/8/8/8/4K2B w - - 0 1", "h1e4", listOf("e4", "g6", "h7"), listOf(PieceType.BISHOP, PieceType.PAWN, PieceType.ROOK), detail = "relativa")
        // Torre crava dama defendida só pelo rei: a dama vale mais que a torre.
        hit(PIN, "4k3/4q3/8/8/8/8/8/R4K2 w - - 0 1", "a1e1", listOf("e1", "e7", "e8"), listOf(PieceType.ROOK, PieceType.QUEEN, PieceType.KING), detail = "absoluta")
    }

    @Test fun classicAbsolutePinWithoutGainIsRecognised() {
        // Nimzo-Índia: 1.d4 Cf6 2.c4 e6 3.Cc3 Bb4, Cc3 cravado no Re1 (defendido pelo peão b2).
        hit(PIN, "rnbqkb1r/pppp1ppp/4pn2/8/2PP4/2N5/PP2PPPP/R1BQKBNR b KQkq - 3 3", "f8b4",
            listOf("b4", "c3", "e1"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.KING), detail = PIN_RECOGNITION)
        // Espanhola com d7 vazio: 4.Bb5, Cc6 cravado no Re8 (defendido pelo peão b7).
        hit(PIN, "r1bqkbnr/ppp2ppp/2np4/4p3/3PP3/5N2/PPP2PPP/RNBQKB1R w KQkq - 1 4", "f1b5",
            listOf("b5", "c6", "e8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.KING), detail = PIN_RECOGNITION)
    }

    @Test fun absolutePinOfAPawnWithoutGainIsNotFlagged() {
        // Bb5 contra o peão d7 diante do rei e8 (c6 vazio): peão cravado defendido, nada a ensinar.
        no(PIN, "rnbqkbnr/pppp1ppp/8/4p3/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 2", "f1b5")
        no(PIN, "rnbqkb1r/pppp1ppp/5n2/4p3/4P3/5N2/PPPP1PPP/RNBQKB1R w KQkq - 4 3", "f1c4")
    }

    @Test fun pinIsNotFlaggedWhenTakingTheBackPieceGainsNothing() {
        // Torre crava o cavalo d7 contra a torre d8, mas Txd8 Rxd8 (ou Kxd8) é troca igual: saldo 0.
        no(PIN, "3rk3/3n4/8/8/8/8/8/R5K1 w - - 0 1", "a1d1")
        // Dama crava o cavalo d7 contra uma torre defendida: Dxd8 perderia a dama.
        no(PIN, "3rk3/3n4/8/8/8/8/8/Q5K1 w - - 0 1", "a1d1")
    }

    @Test fun pinIsFlaggedInClassicOpeningPositions() {
        // Gambito da Dama Recusado: Bg5 crava o Cf6 contra a dama d8 (peão já em e6).
        hit(PIN, "rnbqkb1r/ppp2ppp/4pn2/3p4/2PP4/2N5/PP2PPPP/R1BQKBNR w KQkq - 2 4", "c1g5", listOf("g5", "f6", "d8"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.QUEEN), detail = "relativa")
        // Filidor: ...Bg4 crava o Cf3 contra a dama d1 (e2 vazio).
        hit(PIN, "rnbqkbnr/ppp2ppp/3p4/4p3/3PP3/5N2/PPP2PPP/RNBQKB1R b KQkq d3 0 3", "c8g4", listOf("g4", "f3", "d1"), listOf(PieceType.BISHOP, PieceType.KNIGHT, PieceType.QUEEN), detail = "relativa")
        // Najdorf: Bg5 com o peão ainda em e7 não crava nada.
        no(PIN, "rnbqkb1r/1p2pppp/p2p1n2/8/3NP3/2N5/PPP2PPP/R1BQKB1R w KQkq - 0 6", "c1g5")
    }

    @Test fun skewer() {
        hit(SKEWER, "4q3/8/8/4k3/8/8/8/R6K w - - 0 1", "a1e1", listOf("e1", "e5", "e8"), listOf(PieceType.ROOK, PieceType.KING, PieceType.QUEEN))
        hit(SKEWER, "r6k/8/8/3q4/8/8/4B1P1/1K6 w - - 0 1", "e2f3", listOf("f3", "d5", "a8"), listOf(PieceType.BISHOP, PieceType.QUEEN, PieceType.ROOK))
        no(SKEWER, "r6k/8/8/3q4/8/8/4B3/1K6 w - - 0 1", "e2f3") // a dama toma o bispo
        no(SKEWER, "4q3/8/8/4k3/8/8/8/R6K w - - 0 1", "a1a2")
    }

    @Test fun discoveredAttack() {
        hit(DISCOVERED_ATTACK, "4k3/6q1/8/8/3N4/8/1B6/4K3 w - - 0 1", "d4b5", listOf("b2", "g7"), listOf(PieceType.BISHOP, PieceType.QUEEN))
        hit(DISCOVERED_ATTACK, "4k3/8/8/8/8/3p4/4P3/4R1K1 w - - 0 1", "e2d3", listOf("e1", "e8"), listOf(PieceType.ROOK, PieceType.KING))
        no(DISCOVERED_ATTACK, "4k3/6q1/8/8/3N4/8/1B6/4K3 w - - 0 1", "e1d1")
    }

    @Test fun checkAndMate() {
        hit(CHECK, "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a8", listOf("a8"), listOf(PieceType.ROOK))
        hit(CHECK, "r3k3/8/8/1N6/8/8/8/4K3 w - - 0 1", "b5c7", listOf("c7"), listOf(PieceType.KNIGHT))
        no(CHECK, "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a2")
        hit(CHECKMATE, "rnbqkbnr/pppp1ppp/8/4p3/6P1/5P2/PPPPP2P/RNBQKBNR b KQkq - 0 2", "d8h4", listOf("h4"), listOf(PieceType.QUEEN))
        hit(CHECKMATE, "rnbqkbnr/ppppp2p/5p2/6p1/4P3/8/PPPP1PPP/RNBQKBNR w KQkq - 0 3", "d1h5", listOf("h5"), listOf(PieceType.QUEEN))
        no(CHECKMATE, "4k3/8/8/8/8/8/8/R3K3 w - - 0 1", "a1a8")
    }

    @Test fun mateThreat() {
        hit(MATE_THREAT, "r1bqkbnr/pppp1ppp/2n5/4p3/2B1P3/8/PPPP1PPP/RNBQK1NR w KQkq - 2 3", "d1h5", listOf("h5", "f7"), listOf(PieceType.QUEEN))
        hit(MATE_THREAT, "6k1/5ppp/8/B7/8/8/5PPP/R5K1 w - - 0 1", "a5d2", listOf("a1", "a8"), listOf(PieceType.ROOK))
        no(MATE_THREAT, start, "e2e4")
    }

    @Test fun doubledPawn() {
        hit(DOUBLED_PAWN_CREATED, "r1bqkbnr/pppp1ppp/2B5/4p3/4P3/5N2/PPPP1PPP/RNBQK2R b KQkq - 0 4", "d7c6", listOf("c6", "c7"), listOf(PieceType.PAWN))
        hit(DOUBLED_PAWN_CREATED, "4k3/8/8/8/3p4/4P3/3P4/4K3 w - - 0 1", "e3d4", listOf("d2", "d4"), listOf(PieceType.PAWN))
        no(DOUBLED_PAWN_CREATED, start, "e2e4")
    }

    @Test fun passedPawnPush() {
        hit(PASSED_PAWN_PUSH, "4k3/8/8/3P4/8/8/8/4K3 w - - 0 20", "d5d6", listOf("d6"), listOf(PieceType.PAWN))
        hit(PASSED_PAWN_PUSH, "4k3/8/8/8/2p5/8/8/4K3 b - - 0 20", "c4c3", listOf("c3"), listOf(PieceType.PAWN))
        no(PASSED_PAWN_PUSH, "4k3/4p3/8/3P4/8/8/8/4K3 w - - 0 20", "d5d6")
    }

    @Test fun kingActivation() {
        hit(KING_ACTIVATION, "8/8/8/8/8/8/8/K6k w - - 0 30", "a1b2", listOf("b2"), listOf(PieceType.KING))
        hit(KING_ACTIVATION, "8/8/8/8/8/8/6k1/K7 b - - 0 30", "g2f3", listOf("f3"), listOf(PieceType.KING))
        no(KING_ACTIVATION, "8/8/8/8/8/8/8/K6k w - - 0 30", "a1a2")
    }

    @Test fun rookOpenFile() {
        hit(ROOK_OPEN_FILE, "4k3/pp4pp/8/8/8/8/PP4PP/R3K3 w - - 0 20", "a1d1", listOf("d1"), listOf(PieceType.ROOK), detail = "coluna d")
        hit(ROOK_OPEN_FILE, "r3k3/pp4pp/8/8/8/8/PP4PP/4K3 b - - 0 20", "a8c8", listOf("c8"), listOf(PieceType.ROOK), detail = "coluna c")
        no(ROOK_OPEN_FILE, "4k3/pp4pp/8/8/8/8/PP4PP/R3K3 w - - 0 20", "a1b1")
    }

    @Test fun tradesWhenAhead() {
        hit(TRADES_WHEN_AHEAD, "8/8/4k3/3n4/8/2N5/8/R3K3 w - - 0 1", "c3d5", listOf("d5"), listOf(PieceType.KNIGHT, PieceType.KNIGHT))
        hit(TRADES_WHEN_AHEAD, "8/8/4k3/3b4/8/8/6B1/R3K3 w - - 0 1", "g2d5", listOf("d5"), listOf(PieceType.BISHOP, PieceType.BISHOP))
        no(TRADES_WHEN_AHEAD, "8/8/4k3/3n4/8/2N5/8/4K3 w - - 0 1", "c3d5")
    }

    @Test fun refutationOnlyForBadMovesAndConceptsAreSorted() {
        val insight = InsightBuilder.build(afterE4D5, "d1g4", quality = MoveQuality.BLUNDER, refutation = listOf("c8g4"))
        assertEquals(listOf("c8g4"), insight.refutation)
        assertEquals(HANGS_PIECE, insight.concepts.first().concept)
        assertEquals(insight.concepts.sortedByDescending { it.weight }, insight.concepts)
    }

    @Test fun conceptIdsAreUniqueAndStable() {
        assertEquals(Concept.entries.size, Concept.entries.map { it.id }.toSet().size)
        assertEquals(CAPTURES_HANGING, Concept.byId("captures_hanging"))
    }

    /**
     * Desempenho do InsightBuilder (#726; sem AC no livro de aceite, é guarda técnica). Antes media 20 ms de relógio e
     * falhava em runner carregado. Agora mede trabalho: quantos lances pseudo-legais o núcleo testou. O número é
     * determinístico (independe de CPU/carga) e cresce se um detector novo gerar lances demais ou repetir cálculo.
     * Tempo de relógio fica para benchmark fora do CI.
     */
    @Test fun insightIsFast() {
        val fen = "r1bqk2r/pppp1ppp/2n2n2/2b1p3/2B1P3/2NP1N2/PPP2PPP/R1BQK2R w KQkq - 4 5"
        InsightBuilder.build(fen, "c1g5") // aquece
        val before = EngineWork.legalityChecks
        InsightBuilder.build(fen, "c1g5", quality = MoveQuality.INACCURACY, bestUci = "e1g1")
        val work = EngineWork.legalityChecks - before
        assertTrue(work <= INSIGHT_LEGALITY_BUDGET, "InsightBuilder testou $work lances (orçamento $INSIGHT_LEGALITY_BUDGET)")
        assertNotNull(InsightBuilder.build(fen, "e1g1").concepts.firstOrNull { it.concept == CASTLES })
    }

    private companion object {
        const val INSIGHT_LEGALITY_BUDGET = 2_400L // medido: 2250 nesta posição
    }
}
