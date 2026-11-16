package app.chesstier.academy.middlegame

import app.chesstier.chess.ChessGame
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Content QA of the pawn-structure lessons (#306, slice 2): every lesson comes from a real game that is replayed move by move,
 * and every mechanical claim of the texts (isolated pawn, open file, outpost, majority, chain) is checked on the board.
 */
class MiddlegameStructuresTest {
    private val newIds = mapOf(
        "struct-iqp" to 'w', "struct-hanging" to 'b', "struct-carlsbad" to 'w', "struct-french-chain" to 'b', "struct-maroczy" to 'w',
        "struct-d5-hole" to 'w', "struct-kings-indian" to 'b', "struct-hedgehog" to 'w', "struct-benoni" to 'w', "struct-stonewall" to 'w',
    )

    private fun lesson(id: String) = assertNotNull(MiddlegameCatalog.lessons.firstOrNull { it.id == id }, "lesson $id is missing")
    private fun board(id: String) = Board(lesson(id).fen)
    private fun pawns(b: Board, white: Boolean, vararg sq: String) = sq.forEach { assertEquals(if (white) 'P' else 'p', b.at(it), "pawn on $it") }
    private fun noPawnOnFiles(b: Board, white: Boolean, vararg files: Char) =
        files.forEach { f -> assertTrue(b.squaresOf(if (white) 'P' else 'p').none { it[0] == f }, "no ${if (white) "white" else "black"} pawn on $f") }

    @Test
    fun tenPawnStructureLessonsExistEachWithItsTopicAndTheRightSideToMove() {
        assertEquals(16, MiddlegameCatalog.lessons.size)
        newIds.forEach { (id, side) ->
            val l = lesson(id)
            assertEquals(MiddlegameSection.PawnStructures, l.section, id)
            assertNotNull(l.topic, "$id has a topic")
            assertEquals(side.toString(), l.fen.split(" ")[1], "$id side to move")
        }
        assertEquals(newIds.size, MiddlegameCatalog.lessons.mapNotNull { it.topic }.toSet().size, "one lesson per structure")
    }

    @Test
    fun everyPawnStructureLessonIsAPositionOfARealGameReplayedMoveByMove() {
        MiddlegameCatalog.bySection(MiddlegameSection.PawnStructures).forEach { l ->
            val s = assertNotNull(l.source, "${l.id}: a source game is required")
            assertTrue(s.white.isNotBlank() && s.black.isNotBlank() && s.event.isNotBlank() && s.year in 1850..2025, "${l.id}: source filled in")
            val moves = s.uci.trim().split(" ")
            assertEquals(s.ply, moves.size, "${l.id}: ply matches the number of moves")
            val game = ChessGame.fromFen("rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1")
            moves.forEachIndexed { i, m -> assertTrue(game.applyMove(assertNotNull(game.parseMove(m), "${l.id}: ply ${i + 1} $m")), "${l.id}: ply ${i + 1} $m is legal") }
            assertEquals(ChessGame.fromFen(l.fen).positionKey(), game.positionKey(), "${l.id}: the game reaches the lesson position")
        }
    }

    @Test
    fun iqpOwnerHasAnIsolatedD4PawnAndD5IsFreeAndWatchedByBishopAndKnight() {
        val b = board("struct-iqp")
        pawns(b, true, "d4"); noPawnOnFiles(b, true, 'c', 'e')
        assertTrue(b.squaresOf('p').none { it[0] == 'd' }, "Black has no d pawn: d4 is an isolated queen pawn")
        pawns(b, false, "c7", "e6"); assertEquals(' ', b.at("d5"))
        val g = ChessGame.fromFen(lesson("struct-iqp").fen)
        assertTrue(g.legalMoves().any { it.uci() == "d4d5" }, "d4-d5 is legal"); assertTrue(g.legalMoves().any { it.uci() == "c3d5" }, "Nc3-d5 is legal")
    }

    @Test
    fun hangingPawnsAreOnC4AndD4WithNoNeighboursAndBlackHasNoCOrDPawn() {
        val b = board("struct-hanging")
        pawns(b, true, "c4", "d4"); noPawnOnFiles(b, true, 'b', 'e')
        noPawnOnFiles(b, false, 'c', 'd')
        assertEquals('k', b.at("e8")); assertEquals('r', b.at("a8")); assertEquals('r', b.at("h8"))
    }

    @Test
    fun carlsbadHasTwoPawnsAgainstThreeOnTheQueensideAndB4B5IsFree() {
        val b = board("struct-carlsbad")
        pawns(b, true, "a2", "b2", "d4", "e3"); pawns(b, false, "a7", "b7", "c6", "d5")
        noPawnOnFiles(b, true, 'c'); noPawnOnFiles(b, false, 'e')
        assertEquals(2, b.squaresOf('P').count { it[0] in 'a'..'c' }); assertEquals(3, b.squaresOf('p').count { it[0] in 'a'..'c' })
        listOf("b3", "b4", "b5").forEach { assertEquals(' ', b.at(it), "$it empty for the minority attack") }
    }

    @Test
    fun frenchChainRunsE5D4AgainstE6D5AndBlackCanStillHitTheBaseWithC5() {
        val b = board("struct-french-chain")
        pawns(b, true, "e5", "d4", "e3"); pawns(b, false, "e6", "d5", "c6")
        assertEquals(' ', b.at("c5"), "c5 is free for ...c5 against the base d4")
        assertEquals(' ', b.at("f6"), "f6 is free for ...f6 against the head e5"); pawns(b, false, "f7")
    }

    @Test
    fun maroczyBindIsC4AndE4WithoutADPawnAgainstBlacksD6AndD5IsFree() {
        val b = board("struct-maroczy")
        pawns(b, true, "c4", "e4"); noPawnOnFiles(b, true, 'd'); pawns(b, false, "d6", "g6")
        assertEquals(' ', b.at("d5")); assertEquals('N', b.at("d4"))
        assertEquals(' ', b.at("b5"), "b5 is the other break the bind stops")
    }

    @Test
    fun d5HoleHasNoBlackPawnThatCanEverAttackItAndWhiteKnightCanGoThere() {
        val b = board("struct-d5-hole")
        assertEquals(' ', b.at("d5")); pawns(b, false, "d6", "e5"); noPawnOnFiles(b, false, 'c'); pawns(b, true, "e4"); noPawnOnFiles(b, true, 'd')
        assertTrue(b.squaresOf('p').none { it[0] == 'c' || it == "e6" }, "no black pawn on the c file or on e6: nothing can attack d5")
        assertEquals('N', b.at("c3"))
        val g = ChessGame.fromFen(lesson("struct-d5-hole").fen)
        assertTrue(g.legalMoves().any { it.uci() == "c3d5" }, "Nc3-d5 is legal")
    }

    @Test
    fun kingsIndianClosedCentreIsC4D5E4AgainstD6E5AndF5IsReadyForBlack() {
        val b = board("struct-kings-indian")
        pawns(b, true, "c4", "d5", "e4"); pawns(b, false, "d6", "e5", "g6", "f7")
        assertEquals(' ', b.at("f5"), "f5 free for the kingside pawn storm"); assertEquals('n', b.at("f6"))
        assertEquals(' ', b.at("c5"), "White's c5 lever is not played yet")
    }

    @Test
    fun hedgehogBlackPawnsSitOnTheSixthRankAndWhiteHasC4E4WithoutADPawn() {
        val b = board("struct-hedgehog")
        pawns(b, false, "a6", "b6", "d6", "e6"); pawns(b, true, "c4", "e4"); noPawnOnFiles(b, true, 'd')
        assertEquals(' ', b.at("d5")); assertEquals(' ', b.at("b5"))
    }

    @Test
    fun benoniWhiteHasC4D5E4AgainstC5D6WithoutBlackEPawnAndE5IsFree() {
        val b = board("struct-benoni")
        pawns(b, true, "c4", "d5", "e4"); pawns(b, false, "c5", "d6", "g6"); noPawnOnFiles(b, false, 'e')
        assertEquals(' ', b.at("e5"), "e5 free for the e4-e5 break")
        assertEquals(3, b.squaresOf('P').count { it[0] in 'c'..'e' }, "White has 3 central pawns"); assertEquals(2, b.squaresOf('p').count { it[0] in 'c'..'e' }, "Black has 2")
    }

    @Test
    fun stonewallBlackHasC6D5E6F5AndE5IsAnOutpostForWhite() {
        val b = board("struct-stonewall")
        pawns(b, false, "c6", "d5", "e6", "f5"); pawns(b, true, "c4", "d4"); assertEquals(' ', b.at("e5"))
        assertTrue(b.squaresOf('p').none { it == "d6" || it == "f6" }, "no black pawn can control e5")
        assertTrue(ChessGame.fromFen(lesson("struct-stonewall").fen).legalMoves().any { it.uci() == "f3e5" }, "Nf3-e5 is legal")
    }
}
