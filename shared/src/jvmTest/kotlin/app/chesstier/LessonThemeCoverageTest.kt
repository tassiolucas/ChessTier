package app.chesstier

import app.chesstier.chess.ChessGame
import app.chesstier.lessons.LessonFormat
import app.chesstier.lessons.TutorLessons
import app.chesstier.puzzle.LessonPack
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Issue #289: every puzzle lesson draws the Lichess theme its title promises, and the shipped pack holds enough of it. */
class LessonThemeCoverageTest {
    private fun pack(floor: Int) = requireNotNull(
        LessonPack.parse(File("../composeApp/src/commonMain/composeResources/files/lessons/floor-%02d.tsv".format(floor)).readText()),
    )

    private val puzzleStops = TutorLessons.all.withIndex().flatMap { (i, t) ->
        t.lessons.mapNotNull { l -> (l.kind as? LessonFormat.Puzzles)?.takeIf { it.theme.lichess.isNotEmpty() }?.let { Triple(i + 1, l, it) } }
    }

    /** floor to stop number -> the exact curriculum theme(s) of the title. */
    private val titleThemes = mapOf(
        (6 to 1) to setOf("sacrifice"), (6 to 8) to setOf("mateIn4"),
        (7 to 3) to setOf("desperado"), (7 to 4) to setOf("answerCheck"), (4 to 3) to setOf("overloadedPiece"), (8 to 5) to setOf("rookPawnSeventh"), (4 to 5) to setOf("opposition"), (4 to 6) to setOf("keySquares"), (5 to 6) to setOf("distantOpposition"), (7 to 6) to setOf("pawnEndgame"), (7 to 8) to setOf("long"),
        (3 to 7) to setOf("exposedKing"),
        (9 to 7) to setOf("rookEndgame"),
        (10 to 7) to setOf("pawnEndgame"),
        (11 to 4) to setOf("defensiveMove"), (11 to 7) to setOf("defensiveMove"),
        (12 to 2) to setOf("mateIn5"), (12 to 4) to setOf("defensiveMove"), (12 to 5) to setOf("underPromotion"),
    )

    @Test fun titlesUseTheThemeOfTheTitle() {
        for ((key, expected) in titleThemes) {
            val (floor, _, puzzles) = puzzleStops.first { it.first == key.first && it.second.number == key.second }
            assertEquals(expected, puzzles.theme.lichess, "floor $floor stop ${key.second}")
        }
    }

    @Test fun everyPuzzleStopHasEnoughPositionsOfItsThemeInThePack() {
        for ((floor, stops) in puzzleStops.groupBy { it.first }) {
            val built = File("../composeApp/src/commonMain/composeResources/files/lessons/floor-%02d-built.tsv".format(floor))
            val positions = pack(floor).positions + (if (built.exists()) LessonPack.parse(built.readText())?.positions.orEmpty() else emptyList())
            for ((themes, same) in stops.groupBy { it.third.theme.lichess }) {
                val have = positions.count { p -> p.themes.any { it in themes } }
                val need = same.sumOf { it.third.positions }
                assertTrue(have >= need, "floor $floor stops ${same.map { it.second.number }} $themes: pack has $have of $need")
            }
        }
    }

    @Test fun shortGamesNeverStartInCheck() {
        for (t in TutorLessons.all) for (l in t.lessons.filter { it.kind is LessonFormat.ShortGame }) {
            val fen = (l.kind as LessonFormat.ShortGame).startFen
            assertTrue(!ChessGame.fromFen(fen).inCheck(), "${t.tutorId} ${l.name} starts in check: $fen")
        }
    }

    @Test fun carolsMateInThreeIsAForcedMateInThreeAndNotInTwo() {
        val fen = (TutorLessons.CAROL.lessons.first { it.name == "Mate em 3" }.kind as LessonFormat.ShortGame).startFen
        fun mates(g: ChessGame, n: Int): Boolean = g.legalMoves().any { m ->
            val after = g.copy().also { it.applyMove(m) }
            after.isCheckmate() || (n > 1 && after.legalMoves().isNotEmpty() &&
                after.legalMoves().all { r -> mates(after.copy().also { it.applyMove(r) }, n - 1) })
        }
        assertTrue(mates(ChessGame.fromFen(fen), 3), "not a forced mate in 3: $fen")
        assertTrue(!mates(ChessGame.fromFen(fen), 2), "mate in 2 or less: $fen")
    }
}
