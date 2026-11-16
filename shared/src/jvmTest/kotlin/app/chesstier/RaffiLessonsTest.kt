package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.chess.replayMoves
import app.chesstier.journey.Roster
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.LessonLevel
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Floor 2 (Raffi, Elo 400–800): composition, titles, and that every puzzle stop can be filled from the shipped packs. */
class RaffiLessonsTest {
    private val trail = TutorLessons.RAFFI
    private val dir = "../composeApp/src/commonMain/composeResources/files/lessons/"
    private val floor = Roster.forFloor(2)!!
    private val band = floor.eloMin..floor.eloMax

    private fun load(name: String) = requireNotNull(LessonPack.parse(File(dir + name).readText())) { "$name invalid" }
    private val positions get() = load("floor-02.tsv").positions + load("floor-02-built.tsv").positions
    private val puzzleStops get() = trail.lessons.filter { it.kind is LessonFormat.Puzzles }

    @Test fun floorTwoIsRaffiOnThePraiaWithFifteenStops() {
        assertEquals(2, floor.floor)
        assertEquals("raffi", trail.tutorId)
        assertEquals("Praia dos Mil Passos", trail.theme)
        assertEquals((1..15).toList(), trail.lessons.map { it.number })
    }

    @Test fun compositionIsEightPuzzlesFourShortGamesThreeFullGames() {
        assertEquals(8, puzzleStops.size)
        assertEquals(listOf(9, 10, 11, 12), trail.lessons.filter { it.kind is LessonFormat.ShortGame }.map { it.number })
        assertEquals(listOf(13, 14, 15), trail.lessons.filter { it.kind is LessonFormat.FullGame }.map { it.number })
    }

    @Test fun titlesAndThemesFollowTheFloorTwoCurriculum() {
        assertEquals(
            listOf(
                "O garfo do cavalo", "A cravada", "O espeto", "O ponto fraco f7", "Mate em 2", "Mate da escadinha", "Captura en passant",
                "Mate do corredor em 2", "Mate com torre e rei", "O peão corre: regra do quadrado", "Ataque duplo com a dama",
                "Com vantagem, troque peças", "Abertura Italiana", "Não caia no mate do pastor", "Jogo do peão da dama",
            ),
            trail.lessons.map { it.name },
        )
        assertEquals(
            listOf("FORK", "PIN", "SKEWER", "WEAK_F7", "MATE_IN_TWO", "LADDER_MATE", "EN_PASSANT", "BACK_RANK_MATE_IN_TWO"),
            puzzleStops.map { (it.kind as LessonFormat.Puzzles).theme.name },
        )
        assertTrue(trail.lessons.all { it.level in LessonLevel.entries })
    }

    @Test fun everyPuzzleStopIsFilledWithPositionsInsideTheEloBand() {
        for (stop in puzzleStops) {
            val k = stop.kind as LessonFormat.Puzzles
            val picked = positions.filter { it.rating in band && it.themes.any(k.theme.lichess::contains) }
            assertTrue(k.theme.lichess.isNotEmpty(), "${stop.name} has no Lichess theme")
            assertTrue(picked.size >= k.positions, "${stop.name}: ${picked.size} positions for ${k.positions}")
        }
    }

    @Test fun builtLadderMatesReallyMateAndEnPassantRowsReallyCapture() {
        val built = load("floor-02-built.tsv").positions
        assertTrue(built.count { "ladderMate" in it.themes } >= 6 && built.count { "enPassant" in it.themes } >= 5)
        for (p in built.filter { "ladderMate" in it.themes }) {
            assertTrue(requireNotNull(replayMoves(p.solution, p.fen)) { p.id }.game.isCheckmate(), "${p.id} is not mate")
        }
        for (p in built.filter { "enPassant" in it.themes }) {
            val g = ChessGame.fromFen(p.fen)
            val move = g.legalMoves().first { it.uci() == p.solution.first() }
            assertNotNull(move)
            assertEquals(p.fen.split(' ')[3], p.solution.first().substring(2, 4), "${p.id}: not an en passant target")
        }
    }

    @Test fun gameStopsStartFromLegalPositions() {
        trail.lessons.map { it.kind }.filterIsInstance<LessonFormat.ShortGame>().forEach { assertNotNull(runCatching { ChessGame.fromFen(it.startFen) }.getOrNull(), it.startFen) }
        val rook = ChessGame.fromFen((trail.lessons[8].kind as LessonFormat.ShortGame).startFen)
        assertEquals(3, rook.placement.count { it.isLetter() })
        assertTrue(rook.hasMatingMaterial(true) && !rook.isStalemate())
    }
}
