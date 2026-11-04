package app.chesstier

import app.chesstier.analysis.OpeningBook
import app.chesstier.chess.ChessGame
import app.chesstier.chess.Move
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun String.uci(): List<String> = split(' ')

class OpeningBookTest {
    @Test
    fun everyBookLineAndNamedSequenceIsLegal() {
        val sequences = OpeningBook.lines + OpeningBook.names.map { it.first }
        for (seq in sequences) {
            val game = ChessGame.fromFen(ChessGame.STARTING_FEN)
            for (uci in seq) {
                val move = Move.fromUci(uci)
                assertTrue(move != null && game.applyMove(move), "lance ilegal no livro: $uci em $seq")
            }
        }
    }

    @Test
    fun straightLinesStillAreBook() {
        assertTrue(OpeningBook.isBook("e2e4 e7e5 g1f3".uci()))
        assertFalse(OpeningBook.isBook("e2e4 e7e5 d1h5".uci()))
        assertFalse(OpeningBook.isBook(emptyList()))
    }

    @Test
    fun transpositionIsRecognisedByPosition() {
        // 1.Cf3 Cc6 2.e4 e5 3.Bb5 chega à mesma posição da Espanhola (1.e4 e5 2.Cf3 Cc6 3.Bb5).
        assertTrue(OpeningBook.isBook("g1f3 b8c6 e2e4 e7e5 f1b5".uci()))
        // 1.c4 e6 2.d4 Cf6 3.Cf3 d5 transpõe para a linha d4 Cf6 c4 e6 Cf3 d5.
        assertTrue(OpeningBook.isBook("c2c4 e7e6 d2d4 g8f6 g1f3 d7d5".uci()))
    }

    @Test
    fun transpositionStillLeavesTheBookWhenTheMoveIsOff() {
        assertFalse(OpeningBook.isBook("g1f3 b8c6 e2e4 e7e5 d1h5".uci()))
    }

    @Test
    fun samePlacementAtAnotherPlyIsNotBook() {
        // Cavalos que vão e voltam: mesma posição da Espanhola, mas 4 meios-lances depois (perdeu tempo).
        assertFalse(OpeningBook.isBook("g1f3 g8f6 f3g1 f6g8 e2e4 e7e5 g1f3 b8c6 f1b5".uci()))
    }

    @Test
    fun illegalOrGarbageMovesAreNotBookAndDoNotThrow() {
        assertFalse(OpeningBook.isBook(listOf("e2e5")))
        assertFalse(OpeningBook.isBook(listOf("lixo")))
        assertNull(OpeningBook.name(listOf("e2e5")))
        assertNull(OpeningBook.mostSpecificName(listOf("lixo")))
    }

    @Test
    fun nameIsFoundThroughTransposition() {
        assertEquals("Espanhola", OpeningBook.name("g1f3 b8c6 e2e4 e7e5 f1b5".uci()))
        assertEquals("Índia do Rei", OpeningBook.name("c2c4 g7g6 d2d4 g8f6".uci()))
        // Passando pela Réti no 1º lance, a posição (e4 e5 Cf3 Cc6) é da Aberta.
        assertEquals("Aberta", OpeningBook.name("g1f3 b8c6 e2e4 e7e5".uci()))
    }

    @Test
    fun mostSpecificNameGrowsAsTheLineGetsSpecific() {
        val open = OpeningBook.mostSpecificName("e2e4 e7e5".uci())
        assertEquals("Aberta", open?.name)
        assertEquals(2, open?.plies)
        val spanish = OpeningBook.mostSpecificName("e2e4 e7e5 g1f3 b8c6 f1b5".uci())
        assertEquals("Espanhola", spanish?.name)
        assertEquals(5, spanish?.plies)
        assertEquals("Italiana", OpeningBook.mostSpecificName("e2e4 e7e5 g1f3 b8c6 f1c4".uci())?.name)
    }

    @Test
    fun nameSurvivesLeavingTheBook() {
        // 3.a3 não é teoria, mas o caminho ainda se chama Aberta (nome mais específico conhecido no caminho).
        assertEquals("Aberta", OpeningBook.name("e2e4 e7e5 g1f3 b8c6 a2a3".uci()))
        assertNull(OpeningBook.name("a2a3 a7a6".uci()))
    }

    @Test
    fun onlyTheFamilyNameAbertaIsGeneric() {
        assertTrue(requireNotNull(OpeningBook.mostSpecificName("e2e4 e7e5".uci())).isGeneric)
        // Sair do livro com um lance qualquer não promove a Aberta a um nome específico.
        assertTrue(requireNotNull(OpeningBook.mostSpecificName("e2e4 e7e5 g1f3 b8c6 a2a3".uci())).isGeneric)
        for (line in listOf("e2e4 e7e5 g1f3 b8c6 f1c4", "e2e4 c7c5", "e2e4 e7e6", "d2d4 d7d5 c2c4", "c2c4", "g1f3")) {
            assertFalse(requireNotNull(OpeningBook.mostSpecificName(line.uci())).isGeneric, line)
        }
    }
}
